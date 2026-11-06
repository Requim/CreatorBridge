"""Durable owner-scoped repository. Platform secrets enter encrypted columns only."""

import hashlib
import json
import sqlite3
import threading
import uuid
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path

from cryptography.fernet import Fernet, InvalidToken

from .errors import DomainError


def timestamp():
    return datetime.now(timezone.utc).isoformat()


def encode(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":"))


def identifier(prefix):
    return prefix + "_" + uuid.uuid4().hex


IDENTITY_SCHEMA = (
    """CREATE TABLE IF NOT EXISTS users (
        id TEXT PRIMARY KEY, username TEXT NOT NULL COLLATE NOCASE UNIQUE,
        role TEXT NOT NULL CHECK(role IN ('admin','user')), active INTEGER NOT NULL CHECK(active IN (0,1)),
        password_hash TEXT, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)""",
    """CREATE TABLE IF NOT EXISTS api_keys (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), name TEXT NOT NULL,
        token_digest TEXT NOT NULL UNIQUE, created_at TEXT NOT NULL, revoked_at TEXT)""",
    """CREATE TABLE IF NOT EXISTS sessions (
        token_digest TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id),
        csrf_token TEXT NOT NULL, created_at TEXT NOT NULL, expires_at TEXT NOT NULL)""",
)
BUSINESS_SCHEMA = (
    """CREATE TABLE IF NOT EXISTS accounts (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), platform TEXT NOT NULL,
        external_id TEXT NOT NULL, nickname TEXT NOT NULL, avatar_url TEXT, credentials TEXT NOT NULL, status TEXT NOT NULL,
        created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
        UNIQUE(user_id,platform,external_id), UNIQUE(user_id,id))""",
    """CREATE TABLE IF NOT EXISTS materials (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), name TEXT NOT NULL,
        url TEXT NOT NULL, kind TEXT NOT NULL, created_at TEXT NOT NULL)""",
    """CREATE TABLE IF NOT EXISTS logins (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), platform TEXT NOT NULL,
        status TEXT NOT NULL, payload TEXT NOT NULL, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)""",
    """CREATE TABLE IF NOT EXISTS tasks (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), idempotency_key TEXT NOT NULL,
        request_hash TEXT NOT NULL, payload TEXT NOT NULL, created_at TEXT NOT NULL,
        UNIQUE(user_id,idempotency_key), UNIQUE(user_id,id))""",
    """CREATE TABLE IF NOT EXISTS jobs (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id), task_id TEXT NOT NULL,
        account_id TEXT NOT NULL, status TEXT NOT NULL, result TEXT, error TEXT,
        created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
        FOREIGN KEY(user_id,task_id) REFERENCES tasks(user_id,id),
        FOREIGN KEY(user_id,account_id) REFERENCES accounts(user_id,id),
        UNIQUE(user_id,task_id,account_id))""",
    "CREATE INDEX IF NOT EXISTS jobs_status ON jobs(status,created_at)",
    "CREATE INDEX IF NOT EXISTS accounts_owner ON accounts(user_id,created_at)",
    "CREATE INDEX IF NOT EXISTS materials_owner ON materials(user_id,created_at)",
    "CREATE INDEX IF NOT EXISTS tasks_owner ON tasks(user_id,created_at)",
)
ACCOUNT_FIELDS = "id,platform,external_id,nickname,avatar_url,status,created_at,updated_at"
MATERIAL_FIELDS = "id,name,url,kind,created_at"
LOGIN_FIELDS = "id,platform,status,created_at,updated_at"


class Store:
    def __init__(self, path: Path, key: str):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self._cipher = Fernet(key.encode())
        self._lock = threading.RLock()
        self._db = sqlite3.connect(self.path, timeout=10, check_same_thread=False)
        self._db.row_factory = sqlite3.Row
        self._db.execute("PRAGMA foreign_keys=ON")
        self._db.execute("PRAGMA journal_mode=WAL")
        try:
            self._initialize()
        except sqlite3.DatabaseError:
            self._db.close()
            raise DomainError("migration_failed", "数据库初始化或迁移失败，原数据已保留") from None
        except BaseException:
            self._db.close()
            raise

    def _initialize(self):
        # DDL/copy share one transaction; executescript would implicitly commit.
        with self._transaction() as db:
            for statement in IDENTITY_SCHEMA:
                db.execute(statement)
            now = timestamp()
            db.execute(
                """INSERT OR IGNORE INTO users(id,username,role,active,password_hash,created_at,updated_at)
                VALUES('local','local','admin',1,NULL,?,?)""",
                (now, now),
            )
            columns = {row["name"] for row in db.execute("PRAGMA table_info(accounts)")}
            legacy = bool(columns and "user_id" not in columns)
            tables = ("accounts", "materials", "logins", "tasks", "jobs")
            if legacy:
                for table in tables:
                    db.execute(f"ALTER TABLE {table} RENAME TO {table}_legacy")
                db.execute("DROP INDEX IF EXISTS jobs_status")
            for statement in BUSINESS_SCHEMA:
                db.execute(statement)
            if "avatar_url" not in {row["name"] for row in db.execute("PRAGMA table_info(accounts)")}:
                db.execute("ALTER TABLE accounts ADD COLUMN avatar_url TEXT")
            if legacy:
                for table in tables:
                    fields = [r["name"] for r in db.execute(f"PRAGMA table_info({table}_legacy)")]
                    names = ",".join(fields)
                    db.execute(
                        f"INSERT INTO {table}(user_id,{names}) SELECT 'local',{names} FROM {table}_legacy"
                    )
                for table in reversed(tables):
                    db.execute(f"DROP TABLE {table}_legacy")
            if db.execute("PRAGMA foreign_key_check").fetchone() is not None:
                raise DomainError("migration_failed", "数据归属迁移校验失败，原数据已保留")
            db.execute("PRAGMA user_version=3")

    @contextmanager
    def _transaction(self):
        with self._lock:
            self._db.execute("BEGIN IMMEDIATE")
            try:
                yield self._db
                self._db.commit()
            except BaseException:
                self._db.rollback()
                raise

    def get_user_principal(self, user_id):
        """Resolve an effective active identity, including for trusted schedulers."""
        from .identity import Principal

        with self._lock:
            row = self._db.execute(
                "SELECT id,username,role,active FROM users WHERE id=?", (user_id,)
            ).fetchone()
        if row is None:
            raise DomainError("unauthorized", "身份认证失败")
        if not row["active"]:
            raise DomainError("user_inactive", "用户已停用")
        return Principal(row["id"], row["username"], row["role"])

    def effective_principal(self):
        from .identity import current_principal

        supplied = current_principal()
        effective = self.get_user_principal(supplied.user_id)
        if supplied != effective:
            raise DomainError("unauthorized", "身份已变更，请重新认证")
        return effective

    def _user_id(self):
        return self.effective_principal().user_id

    def _encrypt(self, payload):
        return self._cipher.encrypt(encode(payload).encode()).decode()

    def _decrypt(self, payload):
        try:
            return json.loads(self._cipher.decrypt(payload.encode()))
        except InvalidToken:
            raise DomainError("invalid_secret_key", "无法解密已保存的凭证，请使用原 FUX_SECRET_KEY") from None

    def _one(self, query, values, description):
        with self._lock:
            row = self._db.execute(query, values).fetchone()
        if row is None:
            raise DomainError("not_found", f"{description}不存在")
        return dict(row)

    def save_account(self, platform, external_id, nickname, credentials, *, avatar_url=None):
        user_id, now = self._user_id(), timestamp()
        with self._transaction() as db:
            row = db.execute(
                """INSERT INTO accounts
                (id,user_id,platform,external_id,nickname,avatar_url,credentials,status,created_at,updated_at)
                VALUES(?,?,?,?,?,?,?,'active',?,?) ON CONFLICT(user_id,platform,external_id) DO UPDATE SET
                nickname=excluded.nickname,avatar_url=excluded.avatar_url,credentials=excluded.credentials,
                status='active',updated_at=excluded.updated_at RETURNING id""",
                (
                    identifier("account"),
                    user_id,
                    platform,
                    external_id,
                    nickname,
                    avatar_url,
                    self._encrypt(credentials),
                    now,
                    now,
                ),
            ).fetchone()
        return self.get_account(row["id"])

    def get_account(self, account_id):
        return self._one(
            f"SELECT {ACCOUNT_FIELDS} FROM accounts WHERE user_id=? AND id=?",
            (self._user_id(), account_id),
            "账号",
        )

    def account_credentials(self, account_id):
        row = self._one(
            "SELECT credentials FROM accounts WHERE user_id=? AND id=?", (self._user_id(), account_id), "账号"
        )
        return self._decrypt(row["credentials"])

    def list_accounts(self):
        user_id = self._user_id()
        with self._lock:
            return [
                dict(r)
                for r in self._db.execute(
                    f"SELECT {ACCOUNT_FIELDS} FROM accounts WHERE user_id=? ORDER BY created_at,id",
                    (user_id,),
                )
            ]

    def set_account_status(self, account_id, status):
        user_id = self._user_id()
        with self._transaction() as db:
            changed = db.execute(
                "UPDATE accounts SET status=?,updated_at=? WHERE user_id=? AND id=?",
                (status, timestamp(), user_id, account_id),
            ).rowcount
            if not changed:
                raise DomainError("not_found", "账号不存在")

    def save_material(self, name, url, kind):
        user_id = self._user_id()
        row = {
            "id": identifier("material"),
            "name": name,
            "url": url,
            "kind": kind,
            "created_at": timestamp(),
        }
        with self._transaction() as db:
            db.execute(
                "INSERT INTO materials(id,user_id,name,url,kind,created_at) VALUES(?,?,?,?,?,?)",
                (row["id"], user_id, name, url, kind, row["created_at"]),
            )
        return row

    def list_materials(self):
        user_id = self._user_id()
        with self._lock:
            return [
                dict(row)
                for row in self._db.execute(
                    f"SELECT {MATERIAL_FIELDS} FROM materials WHERE user_id=? ORDER BY created_at,id",
                    (user_id,),
                )
            ]

    def get_materials(self, ids):
        user_id = self._user_id()
        return [
            self._one(
                f"SELECT {MATERIAL_FIELDS} FROM materials WHERE user_id=? AND id=?", (user_id, mid), "素材"
            )
            for mid in ids
        ]

    def create_login(self, platform, payload):
        user_id, login_id, now = self._user_id(), identifier("login"), timestamp()
        with self._transaction() as db:
            db.execute(
                "INSERT INTO logins(id,user_id,platform,status,payload,created_at,updated_at) VALUES(?,?,?,?,?,?,?)",
                (login_id, user_id, platform, "pending", self._encrypt(payload), now, now),
            )
        return self.get_login(login_id)

    def get_login(self, login_id):
        return self._one(
            f"SELECT {LOGIN_FIELDS} FROM logins WHERE user_id=? AND id=?",
            (self._user_id(), login_id),
            "登录会话",
        )

    def login_state(self, login_id):
        row = self._one(
            "SELECT payload FROM logins WHERE user_id=? AND id=?", (self._user_id(), login_id), "登录会话"
        )
        return self._decrypt(row["payload"])

    def update_login(self, login_id, status, payload):
        user_id = self._user_id()
        with self._transaction() as db:
            changed = db.execute(
                "UPDATE logins SET status=?,payload=?,updated_at=? WHERE user_id=? AND id=?",
                (status, self._encrypt(payload), timestamp(), user_id, login_id),
            ).rowcount
            if not changed:
                raise DomainError("not_found", "登录会话不存在")
        return self.get_login(login_id)

    def find_task(self, payload, idempotency_key):
        """Read a scoped previous request before mutable resource validation."""
        user_id = self._user_id()
        digest = hashlib.sha256(encode(payload).encode()).hexdigest()
        with self._lock:
            previous = self._db.execute(
                "SELECT id,request_hash FROM tasks WHERE user_id=? AND idempotency_key=?",
                (user_id, idempotency_key),
            ).fetchone()
        if previous is None:
            return None
        if previous["request_hash"] != digest:
            raise DomainError("idempotency_conflict", "幂等键已用于不同的发布请求")
        return self.get_task(previous["id"])

    def create_task(self, payload, idempotency_key):
        user_id, serialized = self._user_id(), encode(payload)
        digest = hashlib.sha256(serialized.encode()).hexdigest()
        with self._transaction() as db:
            previous = db.execute(
                "SELECT id,request_hash FROM tasks WHERE user_id=? AND idempotency_key=?",
                (user_id, idempotency_key),
            ).fetchone()
            if previous:
                if previous["request_hash"] != digest:
                    raise DomainError("idempotency_conflict", "幂等键已用于不同的发布请求")
                task_id = previous["id"]
            else:
                # Direct Store callers cannot bypass ownership checks.
                for account_id in dict.fromkeys(payload["account_ids"]):
                    row = db.execute(
                        "SELECT 1 FROM accounts WHERE user_id=? AND id=?", (user_id, account_id)
                    ).fetchone()
                    if row is None:
                        raise DomainError("not_found", "账号不存在")
                material_ids = list(payload.get("material_ids", []))
                if payload.get("cover_material_id"):
                    material_ids.append(payload["cover_material_id"])
                for material_id in material_ids:
                    row = db.execute(
                        "SELECT 1 FROM materials WHERE user_id=? AND id=?", (user_id, material_id)
                    ).fetchone()
                    if row is None:
                        raise DomainError("not_found", "素材不存在")
                task_id, now = identifier("task"), timestamp()
                db.execute(
                    "INSERT INTO tasks(id,user_id,idempotency_key,request_hash,payload,created_at) VALUES(?,?,?,?,?,?)",
                    (task_id, user_id, idempotency_key, digest, serialized, now),
                )
                for account_id in dict.fromkeys(payload["account_ids"]):
                    db.execute(
                        """INSERT INTO jobs(id,user_id,task_id,account_id,status,result,error,created_at,updated_at)
                        VALUES(?,?,?,?,'queued',NULL,NULL,?,?)""",
                        (identifier("job"), user_id, task_id, account_id, now, now),
                    )
        return self.get_task(task_id)

    def get_task(self, task_id):
        user_id = self._user_id()
        task = self._one(
            "SELECT id,created_at FROM tasks WHERE user_id=? AND id=?", (user_id, task_id), "任务"
        )
        with self._lock:
            jobs = [
                dict(row)
                for row in self._db.execute(
                    """SELECT id,account_id,status,result,error,updated_at FROM jobs
                WHERE user_id=? AND task_id=? ORDER BY created_at,id""",
                    (user_id, task_id),
                )
            ]
        for job in jobs:
            job["result"] = json.loads(job["result"]) if job["result"] else None
            job["error"] = json.loads(job["error"]) if job["error"] else None
        states = {job["status"] for job in jobs}
        if "running" in states:
            status = "running"
        elif "queued" in states:
            status = "queued"
        elif "unknown" in states:
            status = "unknown"
        elif states == {"succeeded"}:
            status = "succeeded"
        elif "succeeded" in states:
            status = "partial"
        else:
            status = "failed"
        return {**task, "status": status, "jobs": jobs}

    def list_tasks(self):
        user_id = self._user_id()
        with self._lock:
            ids = [
                r["id"]
                for r in self._db.execute(
                    "SELECT id FROM tasks WHERE user_id=? ORDER BY created_at DESC,id", (user_id,)
                )
            ]
        return [self.get_task(task_id) for task_id in ids]

    def recover_jobs(self):
        """Recover the current user's jobs; global recovery is internal to the worker."""
        self._recover_jobs(self._user_id())

    def _recover_jobs(self, user_id=None):
        with self._transaction() as db:
            query = "UPDATE jobs SET status='unknown',error=?,updated_at=? WHERE status='running'"
            values = [
                encode({"code": "interrupted", "message": "执行中断，外部结果未知，未自动重试"}),
                timestamp(),
            ]
            if user_id is not None:
                query += " AND user_id=?"
                values.append(user_id)
            db.execute(query, values)

    def claim_job(self):
        """Claim only the current user's job; transports never invoke the global scheduler."""
        return self._claim_job(self._user_id())

    def _claim_job(self, user_id=None):
        with self._transaction() as db:
            query = """SELECT jobs.*,tasks.payload FROM jobs JOIN tasks
                ON jobs.task_id=tasks.id AND jobs.user_id=tasks.user_id WHERE jobs.status='queued'"""
            values = []
            if user_id is not None:
                query += " AND jobs.user_id=?"
                values.append(user_id)
            row = db.execute(query + " ORDER BY jobs.created_at,jobs.id LIMIT 1", values).fetchone()
            if row is None:
                return None
            db.execute(
                "UPDATE jobs SET status='running',updated_at=? WHERE user_id=? AND id=?",
                (timestamp(), row["user_id"], row["id"]),
            )
            job = dict(row)
            job["status"], job["payload"] = "running", json.loads(job["payload"])
            return job

    def finish_job(self, job_id, status, *, result=None, error=None):
        self._finish_job(job_id, status, user_id=self._user_id(), result=result, error=error)

    def _finish_job(self, job_id, status, *, user_id, result=None, error=None):
        """Internal completion requires an explicit claimed owner, including disabled owners."""
        if status not in {"succeeded", "failed", "unknown"}:
            raise ValueError("Invalid terminal job status")
        with self._transaction() as db:
            changed = db.execute(
                "UPDATE jobs SET status=?,result=?,error=?,updated_at=? WHERE user_id=? AND id=?",
                (
                    status,
                    encode(result) if result is not None else None,
                    encode(error) if error is not None else None,
                    timestamp(),
                    user_id,
                    job_id,
                ),
            ).rowcount
            if not changed:
                raise DomainError("not_found", "任务不存在")

    def close(self):
        with self._lock:
            self._db.close()
