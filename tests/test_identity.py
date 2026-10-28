import importlib.util
import sqlite3

import pytest
from cryptography.fernet import Fernet

from creatorbridge.errors import DomainError
from creatorbridge.storage import Store


def identity_module():
    assert importlib.util.find_spec("creatorbridge.identity"), "Explicit identity context is required"
    from creatorbridge import identity

    return identity


def test_missing_identity_fails_closed(tmp_path):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    with identity.principal_scope(None), pytest.raises(DomainError) as error:
        store.list_accounts()
    assert error.value.code == "unauthorized"
    store.close()


def test_password_sessions_keys_revocation_and_reopen(tmp_path):
    identity = identity_module()
    path, key = tmp_path / "state.sqlite3", Fernet.generate_key().decode()
    store = Store(path, key)
    auth = identity.IdentityService(store)
    admin = auth.bootstrap("administrator", "admin-password-123")
    assert auth.authenticate_password("administrator", "admin-password-123") == admin
    with pytest.raises(DomainError):
        auth.authenticate_password("administrator", "wrong-password-123")
    with identity.principal_scope(admin):
        user = auth.create_user("alice", "alice-password-123")
    alice = auth.authenticate_password("alice", "alice-password-123")
    assert alice.user_id == user["id"]
    with identity.principal_scope(alice):
        api_key = auth.create_key("My editor")
        assert "token" not in str(auth.list_keys())
        session = auth.create_session(alice)
    assert auth.authenticate_api_key(api_key["token"]) == alice
    assert auth.authenticate_session(session["token"]) == (alice, session["csrf_token"])
    store.close()
    store = Store(path, key)
    auth = identity.IdentityService(store)
    assert auth.authenticate_api_key(api_key["token"]) == alice
    with sqlite3.connect(path) as db:
        saved = str(db.execute("SELECT * FROM users").fetchall())
        saved += str(db.execute("SELECT * FROM api_keys").fetchall())
        saved += str(db.execute("SELECT * FROM sessions").fetchall())
    for secret in ("admin-password-123", "alice-password-123", api_key["token"], session["token"]):
        assert secret not in saved
    with identity.principal_scope(alice):
        auth.revoke_key(api_key["id"])
        auth.revoke_session(session["token"])
    for authenticate, token in (
        (auth.authenticate_api_key, api_key["token"]),
        (auth.authenticate_session, session["token"]),
    ):
        with pytest.raises(DomainError):
            authenticate(token)
    store.close()


def test_admin_authority_is_checked_against_database_and_disabled_users_lose_access(tmp_path):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = identity.IdentityService(store)
    admin = auth.bootstrap("admin", "admin-password-123")
    with identity.principal_scope(admin):
        user = auth.create_user("alice", "alice-password-123")
    alice = auth.authenticate_password("alice", "alice-password-123")
    with identity.principal_scope(alice):
        session = auth.create_session(alice)
        api_key = auth.create_key("test")
        with pytest.raises(DomainError) as error:
            auth.create_user("intruder", "intruder-password-123")
        assert error.value.code == "forbidden"
    with identity.principal_scope(identity.Principal(alice.user_id, alice.username, "admin")):
        with pytest.raises(DomainError):
            auth.list_users()
    with identity.principal_scope(admin):
        auth.set_user_active(user["id"], False)
        with pytest.raises(DomainError):
            auth.set_user_active(admin.user_id, False)
    for authenticate, token in (
        (auth.authenticate_api_key, api_key["token"]),
        (auth.authenticate_session, session["token"]),
    ):
        with pytest.raises(DomainError):
            authenticate(token)
    with identity.principal_scope(alice):
        with pytest.raises(DomainError):
            store.list_materials()
    store.close()


def test_change_password_revokes_credentials_and_session_expiry_is_enforced(tmp_path):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = identity.IdentityService(store)
    admin = auth.bootstrap("admin", "admin-password-123")
    with identity.principal_scope(admin):
        old_key = auth.create_key("old")
        old_session = auth.create_session(admin)
        auth.change_password("admin-password-123", "changed-password-123")
        expiring = auth.create_session(admin)
    for authenticate, token in (
        (auth.authenticate_api_key, old_key["token"]),
        (auth.authenticate_session, old_session["token"]),
    ):
        with pytest.raises(DomainError):
            authenticate(token)
    with pytest.raises(DomainError):
        auth.authenticate_password("admin", "admin-password-123")
    assert auth.authenticate_password("admin", "changed-password-123") == admin
    with store._transaction() as db:
        db.execute("UPDATE sessions SET expires_at='2000-01-01T00:00:00+00:00'")
    with pytest.raises(DomainError):
        auth.authenticate_session(expiring["token"])
    with pytest.raises(DomainError):
        auth.bootstrap("other", "other-password-123")
    store.close()


def test_bootstrap_permanently_disables_legacy_operator_authentication(tmp_path):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = identity.IdentityService(store)
    assert auth.legacy_operator() == identity.local_principal()
    auth.bootstrap("admin", "admin-password-123")
    with pytest.raises(DomainError) as error:
        auth.legacy_operator()
    assert error.value.code == "unauthorized"
    store.close()


def test_personal_keys_cannot_be_read_or_revoked_by_other_users_even_admin(tmp_path):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = identity.IdentityService(store)
    admin = auth.bootstrap("admin", "admin-password-123")
    with identity.principal_scope(admin):
        auth.create_user("alice", "alice-password-123")
        admin_key = auth.create_key("admin editor")
    alice = auth.authenticate_password("alice", "alice-password-123")
    with identity.principal_scope(alice):
        assert auth.list_keys() == []
        alice_key = auth.create_key("alice editor")
        with pytest.raises(DomainError) as error:
            auth.revoke_key(admin_key["id"])
        assert error.value.code == "not_found"
    with identity.principal_scope(admin):
        assert [key["id"] for key in auth.list_keys()] == [admin_key["id"]]
        with pytest.raises(DomainError) as error:
            auth.revoke_key(alice_key["id"])
        assert error.value.code == "not_found"
    assert auth.authenticate_api_key(admin_key["token"]) == admin
    assert auth.authenticate_api_key(alice_key["token"]) == alice
    store.close()


@pytest.mark.parametrize(
    "username,password",
    [
        ("bad user", "valid-password-123"),
        ("user", "short"),
        ("user", "x" * 1025),
    ],
)
def test_invalid_credentials_cannot_initialize_administrator(tmp_path, username, password):
    identity = identity_module()
    store = Store(tmp_path / "state.sqlite3", Fernet.generate_key().decode())
    auth = identity.IdentityService(store)
    with pytest.raises(DomainError):
        auth.bootstrap(username, password)
    assert auth.legacy_operator() == identity.local_principal()
    store.close()
