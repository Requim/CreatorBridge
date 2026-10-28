"""Explicit request identity and password, session and personal API-key lifecycle."""

import hashlib
import hmac
import re
import secrets
import sqlite3
from contextlib import contextmanager
from contextvars import ContextVar
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone

from .errors import DomainError
from .storage import identifier, timestamp


@dataclass(frozen=True)
class Principal:
    user_id: str
    username: str
    role: str


_principal = ContextVar("creatorbridge_principal", default=None)


@contextmanager
def principal_scope(principal):
    if principal is not None and not isinstance(principal, Principal):
        raise TypeError("principal must be a Principal")
    token = _principal.set(principal)
    try:
        yield principal
    finally:
        _principal.reset(token)


def current_principal():
    principal = _principal.get()
    if principal is None:
        raise DomainError("unauthorized", "请先认证身份")
    return principal


def local_principal():
    """Legacy local operator identity; callers must explicitly enter its scope."""
    return Principal("local", "local", "admin")


def _username(value):
    if not isinstance(value, str) or re.fullmatch(r"[A-Za-z0-9_.-]{1,64}", value) is None:
        raise DomainError("invalid_username", "用户名须为 1 至 64 位字母、数字或 ._- 字符")
    return value


def _password(value):
    if not isinstance(value, str) or not 12 <= len(value) <= 1024 or len(value.encode()) > 4096:
        raise DomainError("invalid_password", "密码须为 12 至 1024 字符")
    return value.encode()


def _hash_password(value):
    password, salt = _password(value), secrets.token_bytes(16)
    digest = hashlib.scrypt(password, salt=salt, n=16384, r=8, p=1, dklen=32)
    return "scrypt$16384$8$1$" + salt.hex() + "$" + digest.hex()


def _verify_password(value, stored):
    if not isinstance(value, str) or len(value) > 1024 or len(value.encode()) > 4096:
        return False
    # Unknown usernames and unset passwords perform the same bounded work.
    salt, expected, valid = b"\0" * 16, b"\0" * 32, False
    if stored:
        try:
            algorithm, n, r, p, salt_hex, digest_hex = stored.split("$")
            if (algorithm, n, r, p) == ("scrypt", "16384", "8", "1"):
                salt, expected = bytes.fromhex(salt_hex), bytes.fromhex(digest_hex)
                valid = len(salt) == 16 and len(expected) == 32
        except (ValueError, TypeError):
            pass
    digest = hashlib.scrypt(value.encode(), salt=salt, n=16384, r=8, p=1, dklen=32)
    return valid and hmac.compare_digest(expected, digest)


def _digest_token(token):
    if not isinstance(token, str) or not 20 <= len(token) <= 512:
        raise DomainError("unauthorized", "身份认证失败")
    return hashlib.sha256(token.encode()).hexdigest()


def _public_user(row):
    return {
        "id": row["id"],
        "username": row["username"],
        "role": row["role"],
        "active": bool(row["active"]),
        "created_at": row["created_at"],
    }


class IdentityService:
    def __init__(self, store):
        self.store = store

    def principal_for_user(self, user_id):
        return self.store.get_user_principal(user_id)

    def legacy_operator(self):
        """The old installation token is valid only before password bootstrap."""
        with self.store._lock:
            row = self.store._db.execute("SELECT password_hash,active FROM users WHERE id='local'").fetchone()
            if row is None or row["password_hash"] is not None or not row["active"]:
                raise DomainError("unauthorized", "旧安装令牌已停用，请使用个人 API Key")
            return self.principal_for_user("local")

    def _effective(self):
        return self.store.effective_principal()

    def _admin(self):
        principal = self._effective()
        if principal.role != "admin":
            raise DomainError("forbidden", "需要管理员权限")
        return principal

    def bootstrap(self, username, password):
        """Set the reserved local administrator's initial password exactly once."""
        username, password_hash = _username(username), _hash_password(password)
        try:
            with self.store._transaction() as db:
                local = db.execute("SELECT password_hash FROM users WHERE id='local'").fetchone()
                if local is None or local["password_hash"] is not None:
                    raise DomainError("already_bootstrapped", "管理员已初始化")
                db.execute(
                    "UPDATE users SET username=?,password_hash=?,updated_at=? WHERE id='local'",
                    (username, password_hash, timestamp()),
                )
        except sqlite3.IntegrityError:
            raise DomainError("username_exists", "用户名已存在") from None
        return self.principal_for_user("local")

    def authenticate_password(self, username, password):
        if not isinstance(username, str) or len(username) > 64:
            raise DomainError("unauthorized", "用户名或密码错误")
        with self.store._lock:
            row = self.store._db.execute(
                "SELECT id,password_hash FROM users WHERE username=?", (username,)
            ).fetchone()
        if not _verify_password(password, row["password_hash"] if row else None) or row is None:
            raise DomainError("unauthorized", "用户名或密码错误")
        return self.principal_for_user(row["id"])

    def authenticate_api_key(self, token):
        digest = _digest_token(token)
        with self.store._lock:
            row = self.store._db.execute(
                "SELECT user_id FROM api_keys WHERE token_digest=? AND revoked_at IS NULL", (digest,)
            ).fetchone()
        if row is None:
            raise DomainError("unauthorized", "身份认证失败")
        return self.principal_for_user(row["user_id"])

    def create_session(self, principal):
        effective = self.principal_for_user(principal.user_id)
        if effective != principal:
            raise DomainError("unauthorized", "身份已变更，请重新认证")
        token, csrf_token = secrets.token_urlsafe(32), secrets.token_urlsafe(32)
        expires_at = (datetime.now(timezone.utc) + timedelta(hours=12)).isoformat()
        with self.store._transaction() as db:
            db.execute(
                "INSERT INTO sessions(token_digest,user_id,csrf_token,created_at,expires_at) VALUES(?,?,?,?,?)",
                (_digest_token(token), principal.user_id, csrf_token, timestamp(), expires_at),
            )
        return {"token": token, "csrf_token": csrf_token, "expires_at": expires_at}

    def authenticate_session(self, token):
        digest = _digest_token(token)
        with self.store._lock:
            row = self.store._db.execute(
                "SELECT user_id,csrf_token,expires_at FROM sessions WHERE token_digest=?", (digest,)
            ).fetchone()
        if row is None or row["expires_at"] <= timestamp():
            raise DomainError("unauthorized", "会话已过期，请重新登录")
        return self.principal_for_user(row["user_id"]), row["csrf_token"]

    def revoke_session(self, token):
        user_id, digest = self._effective().user_id, _digest_token(token)
        with self.store._transaction() as db:
            db.execute("DELETE FROM sessions WHERE user_id=? AND token_digest=?", (user_id, digest))

    def current_user(self):
        principal = self._effective()
        with self.store._lock:
            row = self.store._db.execute(
                "SELECT id,username,role,active,created_at FROM users WHERE id=?", (principal.user_id,)
            ).fetchone()
        return _public_user(row)

    def list_users(self):
        self._admin()
        with self.store._lock:
            return [
                _public_user(row)
                for row in self.store._db.execute(
                    "SELECT id,username,role,active,created_at FROM users ORDER BY created_at,id"
                )
            ]

    def create_user(self, username, password, role="user"):
        self._admin()
        username, password_hash = _username(username), _hash_password(password)
        if role not in {"user", "admin"}:
            raise DomainError("invalid_role", "用户角色无效")
        user_id, now = identifier("user"), timestamp()
        try:
            with self.store._transaction() as db:
                db.execute(
                    "INSERT INTO users(id,username,role,active,password_hash,created_at,updated_at) VALUES(?,?,?,1,?,?,?)",
                    (user_id, username, role, password_hash, now, now),
                )
        except sqlite3.IntegrityError:
            raise DomainError("username_exists", "用户名已存在") from None
        return {"id": user_id, "username": username, "role": role, "active": True, "created_at": now}

    def set_user_active(self, user_id, active):
        principal = self._admin()
        if type(active) is not bool:
            raise DomainError("invalid_user_state", "用户状态无效")
        with self.store._transaction() as db:
            row = db.execute(
                "SELECT id,username,role,active,created_at FROM users WHERE id=?", (user_id,)
            ).fetchone()
            if row is None:
                raise DomainError("not_found", "用户不存在")
            if not active:
                if user_id == principal.user_id:
                    raise DomainError("cannot_disable_self", "不能停用当前管理员")
                if row["role"] == "admin" and row["active"]:
                    count = db.execute(
                        "SELECT COUNT(*) FROM users WHERE role='admin' AND active=1"
                    ).fetchone()[0]
                    if count <= 1:
                        raise DomainError("last_admin", "必须保留至少一个有效管理员")
                db.execute("DELETE FROM sessions WHERE user_id=?", (user_id,))
                db.execute(
                    "UPDATE api_keys SET revoked_at=? WHERE user_id=? AND revoked_at IS NULL",
                    (timestamp(), user_id),
                )
            db.execute(
                "UPDATE users SET active=?,updated_at=? WHERE id=?", (int(active), timestamp(), user_id)
            )
        result = _public_user(row)
        result["active"] = active
        return result

    def change_password(self, current_password, new_password):
        principal = self._effective()
        with self.store._lock:
            old_hash = self.store._db.execute(
                "SELECT password_hash FROM users WHERE id=?", (principal.user_id,)
            ).fetchone()[0]
        if not _verify_password(current_password, old_hash):
            raise DomainError("unauthorized", "当前密码错误")
        new_hash = _hash_password(new_password)
        with self.store._transaction() as db:
            changed = db.execute(
                "UPDATE users SET password_hash=?,updated_at=? WHERE id=? AND password_hash=?",
                (new_hash, timestamp(), principal.user_id, old_hash),
            ).rowcount
            if not changed:
                raise DomainError("unauthorized", "密码已变更，请重新认证")
            db.execute("DELETE FROM sessions WHERE user_id=?", (principal.user_id,))
            db.execute(
                "UPDATE api_keys SET revoked_at=? WHERE user_id=? AND revoked_at IS NULL",
                (timestamp(), principal.user_id),
            )
        return {"changed": True}

    def list_keys(self):
        user_id = self._effective().user_id
        with self.store._lock:
            return [
                dict(row)
                for row in self.store._db.execute(
                    "SELECT id,name,created_at,revoked_at FROM api_keys WHERE user_id=? ORDER BY created_at,id",
                    (user_id,),
                )
            ]

    def create_key(self, name):
        user_id = self._effective().user_id
        if not isinstance(name, str) or not name.strip() or len(name) > 100:
            raise DomainError("invalid_key_name", "密钥名称须为 1 至 100 字符")
        key_id, token, now = identifier("key"), "cb_" + secrets.token_urlsafe(32), timestamp()
        with self.store._transaction() as db:
            db.execute(
                "INSERT INTO api_keys(id,user_id,name,token_digest,created_at,revoked_at) VALUES(?,?,?,?,?,NULL)",
                (key_id, user_id, name.strip(), _digest_token(token), now),
            )
        return {"id": key_id, "name": name.strip(), "created_at": now, "revoked_at": None, "token": token}

    def revoke_key(self, key_id):
        user_id = self._effective().user_id
        with self.store._transaction() as db:
            changed = db.execute(
                "UPDATE api_keys SET revoked_at=COALESCE(revoked_at,?) WHERE user_id=? AND id=?",
                (timestamp(), user_id, key_id),
            ).rowcount
            if not changed:
                raise DomainError("not_found", "密钥不存在")
        return {"revoked": True}
