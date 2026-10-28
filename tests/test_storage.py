import sqlite3

import pytest
from cryptography.fernet import Fernet


def make_store(tmp_path):
    from creatorbridge.storage import Store

    return Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())


def test_account_secrets_are_encrypted_and_public_results_do_not_contain_them(tmp_path):
    store = make_store(tmp_path)
    account = store.save_account("douyin", "user-1", "Creator", {"cookie": "private-cookie"})
    assert "cookie" not in str(account)
    assert "private-cookie" not in str(store.list_accounts())
    assert store.account_credentials(account["id"]) == {"cookie": "private-cookie"}
    assert b"private-cookie" not in store.path.read_bytes()
    again = store.save_account("douyin", "user-1", "New name", {"cookie": "renewed"})
    assert again["id"] == account["id"]
    assert len(store.list_accounts()) == 1
    store.close()


def test_task_idempotency_conflicts_and_recovery_distinguish_queued_from_running(tmp_path):
    from creatorbridge.errors import DomainError
    from creatorbridge.storage import Store

    key = Fernet.generate_key().decode()
    store = Store(tmp_path / "state.sqlite3", key)
    account = store.save_account("xhs", "x-1", "X", {"cookie": "fake"})
    payload = {"account_ids": [account["id"]], "title": "Title", "description": "words with spaces"}
    task = store.create_task(payload, "request-1")
    assert store.create_task(dict(payload), "request-1")["id"] == task["id"]
    with pytest.raises(DomainError, match="幂等"):
        store.create_task({**payload, "title": "Changed"}, "request-1")
    job = store.claim_job()
    assert job["task_id"] == task["id"]
    queued = store.create_task(payload, "request-2")
    store.close()
    reopened = Store(tmp_path / "state.sqlite3", key)
    reopened.recover_jobs()
    assert reopened.get_task(task["id"])["status"] == "unknown"
    assert reopened.get_task(queued["id"])["status"] == "queued"
    assert reopened.claim_job()["task_id"] == queued["id"]
    reopened.close()


def test_sessions_encrypt_context_and_unknown_ids_are_explicit(tmp_path):
    from creatorbridge.errors import DomainError

    store = make_store(tmp_path)
    session = store.create_login("douyin", {"cookie": "secret-login-cookie", "token": "secret-token"})
    assert "secret" not in str(session)
    assert store.login_state(session["id"])["token"] == "secret-token"
    assert b"secret-token" not in store.path.read_bytes()
    with pytest.raises(DomainError, match="不存在"):
        store.get_account("missing")
    with pytest.raises(DomainError, match="不存在"):
        store.get_task("missing")
    store.close()


def test_material_order_and_no_missing_or_duplicate_account_jobs(tmp_path):
    from creatorbridge.errors import DomainError

    store = make_store(tmp_path)
    one = store.save_material("first", "https://media.example/a.jpg", "image")
    two = store.save_material("second", "https://media.example/b.jpg", "image")
    assert [r["id"] for r in store.get_materials([two["id"], one["id"]])] == [two["id"], one["id"]]
    with pytest.raises(DomainError, match="不存在"):
        store.get_materials([one["id"], "missing"])
    assert sqlite3.connect(store.path).execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    store.close()
