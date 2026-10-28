import asyncio
import importlib.util
import json
import sqlite3

import pytest
from cryptography.fernet import Fernet

from creatorbridge.errors import DomainError
from creatorbridge.storage import Store


def setup_users(tmp_path):
    assert importlib.util.find_spec("creatorbridge.identity"), "Owner-scoped storage is required"
    from creatorbridge.identity import IdentityService, principal_scope

    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = IdentityService(store)
    admin = auth.bootstrap("admin", "admin-password-123")
    with principal_scope(admin):
        auth.create_user("alice", "alice-password-123")
    return store, auth, admin, auth.authenticate_password("alice", "alice-password-123")


async def test_accounts_materials_logins_tasks_and_context_are_isolated(tmp_path):
    store, auth, admin, alice = setup_users(tmp_path)
    from creatorbridge.identity import current_principal, principal_scope

    async def create(principal, cookie):
        with principal_scope(principal):
            account = store.save_account("xhs", "same-external-id", cookie, {"cookie": cookie})
            material = store.save_material(cookie, "https://media.example/image.jpg", "image")
            login = store.create_login("xhs", {"cookie": cookie})
            await asyncio.sleep(0)
            assert current_principal() == principal
            task = store.create_task(
                {"account_ids": [account["id"]], "material_ids": [material["id"]]}, "same-key"
            )
            return account, material, login, task

    own, foreign = await asyncio.gather(create(admin, "admin-cookie"), create(alice, "alice-cookie"))
    assert own[0]["id"] != foreign[0]["id"]
    assert own[3]["id"] != foreign[3]["id"]
    with principal_scope(admin):
        assert [a["id"] for a in store.list_accounts()] == [own[0]["id"]]
        assert [m["id"] for m in store.list_materials()] == [own[1]["id"]]
        assert [t["id"] for t in store.list_tasks()] == [own[3]["id"]]
        operations = [
            lambda: store.get_account(foreign[0]["id"]),
            lambda: store.account_credentials(foreign[0]["id"]),
            lambda: store.set_account_status(foreign[0]["id"], "needs_login"),
            lambda: store.get_materials([foreign[1]["id"]]),
            lambda: store.get_login(foreign[2]["id"]),
            lambda: store.login_state(foreign[2]["id"]),
            lambda: store.update_login(foreign[2]["id"], "confirmed", {}),
            lambda: store.get_task(foreign[3]["id"]),
            lambda: store.finish_job(foreign[3]["jobs"][0]["id"], "succeeded"),
            lambda: store.create_task({"account_ids": [foreign[0]["id"]]}, "foreign-account"),
            lambda: store.create_task(
                {"account_ids": [own[0]["id"]], "material_ids": [foreign[1]["id"]]}, "foreign-material"
            ),
        ]
        for operation in operations:
            with pytest.raises(DomainError) as error:
                operation()
            assert error.value.code == "not_found"
        claimed = store.claim_job()
        assert claimed["user_id"] == admin.user_id
        assert store.claim_job() is None
    store.close()


def make_legacy(path, key):
    cipher = Fernet(key.encode())
    encrypted = cipher.encrypt(b'{"cookie":"legacy-secret"}').decode()
    with sqlite3.connect(path) as db:
        db.executescript("""
            CREATE TABLE accounts (id TEXT PRIMARY KEY, platform TEXT NOT NULL, external_id TEXT NOT NULL,
                nickname TEXT NOT NULL, credentials TEXT NOT NULL, status TEXT NOT NULL,
                created_at TEXT NOT NULL,updated_at TEXT NOT NULL,UNIQUE(platform,external_id));
            CREATE TABLE materials(id TEXT PRIMARY KEY,name TEXT,url TEXT,kind TEXT,created_at TEXT);
            CREATE TABLE logins(id TEXT PRIMARY KEY,platform TEXT,status TEXT,payload TEXT,created_at TEXT,updated_at TEXT);
            CREATE TABLE tasks(id TEXT PRIMARY KEY,idempotency_key TEXT UNIQUE,request_hash TEXT,payload TEXT,created_at TEXT);
            CREATE TABLE jobs(id TEXT PRIMARY KEY,task_id TEXT REFERENCES tasks(id),account_id TEXT REFERENCES accounts(id),
                status TEXT,result TEXT,error TEXT,created_at TEXT,updated_at TEXT,UNIQUE(task_id,account_id));
        """)
        db.execute(
            "INSERT INTO accounts VALUES('account_old','xhs','same','Old',?,'active','2026','2026')",
            (encrypted,),
        )
        db.execute(
            "INSERT INTO materials VALUES('material_old','Old','https://media.example/image.jpg','image','2026')"
        )
        db.execute("INSERT INTO logins VALUES('login_old','xhs','pending',?,'2026','2026')", (encrypted,))
        db.execute(
            "INSERT INTO tasks VALUES('task_old','same-key','hash',?,'2026')",
            (json.dumps({"account_ids": ["account_old"]}),),
        )
        db.execute(
            "INSERT INTO jobs VALUES('job_old','task_old','account_old','queued',NULL,NULL,'2026','2026')"
        )
    return encrypted


def test_legacy_migration_preserves_ids_ciphertext_ownership_and_reopen(tmp_path):
    assert importlib.util.find_spec("creatorbridge.identity"), (
        "Legacy migration needs reserved local identity"
    )
    from creatorbridge.identity import IdentityService, local_principal, principal_scope

    path, key = tmp_path / "legacy.sqlite3", Fernet.generate_key().decode()
    encrypted = make_legacy(path, key)
    for _ in range(2):
        store = Store(path, key)
        with principal_scope(local_principal()):
            assert store.account_credentials("account_old") == {"cookie": "legacy-secret"}
            assert store.login_state("login_old") == {"cookie": "legacy-secret"}
            assert store.get_materials(["material_old"])[0]["name"] == "Old"
            assert store.get_task("task_old")["jobs"][0]["id"] == "job_old"
        with sqlite3.connect(path) as db:
            assert db.execute("SELECT credentials,user_id FROM accounts").fetchone() == (encrypted, "local")
            assert db.execute("PRAGMA foreign_key_check").fetchall() == []
            assert db.execute("SELECT password_hash FROM users WHERE id='local'").fetchone() == (None,)
        with pytest.raises(DomainError):
            IdentityService(store).authenticate_password("local", "anything-password")
        store.close()


async def test_worker_restores_job_owner_and_refuses_disabled_owner(settings, tmp_path):
    store, auth, admin, alice = setup_users(tmp_path)
    from creatorbridge.identity import current_principal, principal_scope
    from creatorbridge.worker import PublishWorker

    class Clients:
        def __init__(self):
            self.owners = []

        async def publish(self, platform, credentials, payload, materials, cover):
            self.owners.append((current_principal().user_id, credentials["cookie"]))
            return {"note_id": "published"}

    tasks = []
    for principal in (admin, alice):
        with principal_scope(principal):
            account = store.save_account("xhs", "same", "Name", {"cookie": principal.username})
            material = store.save_material("Image", "https://media.example/a.jpg", "image")
            tasks.append(
                store.create_task(
                    {"account_ids": [account["id"]], "material_ids": [material["id"]]}, "request"
                )
            )
    with principal_scope(admin):
        auth.set_user_active(alice.user_id, False)
    clients = Clients()
    worker = PublishWorker(settings, store, clients)
    worker.start()
    try:
        for _ in range(100):
            with principal_scope(admin):
                if store.get_task(tasks[0]["id"])["status"] == "succeeded":
                    break
            await asyncio.sleep(0.01)
        with principal_scope(admin):
            assert store.get_task(tasks[0]["id"])["status"] == "succeeded"
            auth.set_user_active(alice.user_id, True)
        with principal_scope(alice):
            assert store.get_task(tasks[1]["id"])["status"] == "failed"
        assert clients.owners == [(admin.user_id, "admin")]
    finally:
        await worker.aclose()
        store.close()


def test_application_build_takes_runtime_lease_before_legacy_migration(settings):
    from creatorbridge.runtime import RuntimeLease
    from creatorbridge.service import Application

    make_legacy(settings.database, settings.secret_key.get_secret_value())
    lease = RuntimeLease(settings.database)
    lease.acquire()
    try:
        with pytest.raises(DomainError) as error:
            Application.build(settings)
        assert error.value.code == "runtime_busy"
        with sqlite3.connect(settings.database) as db:
            assert "user_id" not in {row[1] for row in db.execute("PRAGMA table_info(accounts)")}
    finally:
        lease.release()


def test_failed_migration_rolls_back_schema_and_original_ciphertext(tmp_path):
    path, key = tmp_path / "broken-legacy.sqlite3", Fernet.generate_key().decode()
    encrypted = make_legacy(path, key)
    with sqlite3.connect(path) as db:
        # Simulate a corrupt legacy reference. Migration must not leave half-new tables.
        db.execute("UPDATE jobs SET account_id='missing-account'")
    with pytest.raises(DomainError) as error:
        Store(path, key)
    assert error.value.code == "migration_failed"
    with sqlite3.connect(path) as db:
        tables = {r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        assert tables == {"accounts", "materials", "logins", "tasks", "jobs"}
        assert "user_id" not in {r[1] for r in db.execute("PRAGMA table_info(accounts)")}
        assert db.execute("SELECT id,credentials FROM accounts").fetchone() == ("account_old", encrypted)
        assert db.execute("SELECT account_id FROM jobs").fetchone()[0] == "missing-account"


async def test_worker_concurrently_executes_active_owners_without_context_leak(settings, tmp_path):
    store, auth, admin, alice = setup_users(tmp_path)
    from creatorbridge.identity import current_principal, principal_scope
    from creatorbridge.worker import PublishWorker

    class Clients:
        async def publish(self, platform, credentials, payload, materials, cover):
            before = current_principal().username
            await asyncio.sleep(0.01)
            assert current_principal().username == before == credentials["cookie"]
            assert materials[0]["name"] == before
            return {"owner": before}

    tasks = []
    for principal in (admin, alice):
        with principal_scope(principal):
            account = store.save_account("xhs", "same", principal.username, {"cookie": principal.username})
            material = store.save_material(principal.username, "https://media.example/a.jpg", "image")
            tasks.append(
                store.create_task({"account_ids": [account["id"]], "material_ids": [material["id"]]}, "same")
            )
    worker = PublishWorker(settings, store, Clients())
    worker.start()
    try:
        for _ in range(100):
            results = []
            for principal, task in zip((admin, alice), tasks, strict=True):
                with principal_scope(principal):
                    results.append(store.get_task(task["id"]))
            if all(task["status"] == "succeeded" for task in results):
                break
            await asyncio.sleep(0.01)
        assert [task["status"] for task in results] == ["succeeded", "succeeded"]
        assert [task["jobs"][0]["result"] for task in results] == [{"owner": "admin"}, {"owner": "alice"}]
    finally:
        await worker.aclose()
        store.close()


async def test_application_rejects_missing_identity_before_any_platform_call(settings, creator_fixture):
    import httpx

    from creatorbridge.identity import principal_scope
    from creatorbridge.platforms import CreatorClients
    from creatorbridge.service import Application

    clients = CreatorClients(settings, http=httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture)))
    app = Application(settings, Store(settings.database, settings.secret_key.get_secret_value()), clients)
    try:
        with principal_scope(None):
            for operation in (app.bind_account("xhs", "cookie"), app.login_start("douyin")):
                with pytest.raises(DomainError) as error:
                    await operation
                assert error.value.code == "unauthorized"
        assert creator_fixture.calls == []
    finally:
        await app.aclose()
