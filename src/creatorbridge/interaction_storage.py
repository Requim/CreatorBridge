"""Encrypted interaction state using the application's existing SQLite transaction."""

import hashlib
import json

from .errors import DomainError
from .storage import encode, identifier, timestamp

SCHEMA = (
    """CREATE TABLE IF NOT EXISTS replies (
        id TEXT PRIMARY KEY, user_id TEXT NOT NULL, account_id TEXT NOT NULL,
        kind TEXT NOT NULL, idempotency_key TEXT NOT NULL, request_hash TEXT NOT NULL,
        payload TEXT NOT NULL, status TEXT NOT NULL, result TEXT, error TEXT,
        created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
        UNIQUE(user_id,idempotency_key),
        FOREIGN KEY(user_id,account_id) REFERENCES accounts(user_id,id))""",
    """CREATE TABLE IF NOT EXISTS conversation_contexts (
        user_id TEXT NOT NULL, account_id TEXT NOT NULL, conversation_id TEXT NOT NULL,
        payload TEXT NOT NULL, updated_at TEXT NOT NULL,
        PRIMARY KEY(user_id,account_id,conversation_id),
        FOREIGN KEY(user_id,account_id) REFERENCES accounts(user_id,id))""",
)


class InteractionStore:
    def __init__(self, store):
        self.store = store
        with store._transaction() as db:
            for statement in SCHEMA:
                db.execute(statement)

    @staticmethod
    def _public(row):
        result = {key: row[key] for key in ("id", "account_id", "kind", "status", "created_at", "updated_at")}
        result["result"] = json.loads(row["result"]) if row["result"] else None
        result["error"] = json.loads(row["error"]) if row["error"] else None
        return result

    def claim(self, kind, payload, key):
        user_id = self.store._user_id()
        self.store.get_account(payload["account_id"])
        digest = hashlib.sha256(encode({"kind": kind, **payload}).encode()).hexdigest()
        now, reply_id = timestamp(), identifier("reply")
        with self.store._transaction() as db:
            existing = db.execute(
                "SELECT * FROM replies WHERE user_id=? AND idempotency_key=?", (user_id, key)
            ).fetchone()
            if existing:
                if existing["request_hash"] != digest:
                    raise DomainError("idempotency_conflict", "此幂等键已绑定其他回复内容或目标")
                return self._public(existing), False
            db.execute(
                """INSERT INTO replies(id,user_id,account_id,kind,idempotency_key,request_hash,payload,
                    status,created_at,updated_at) VALUES(?,?,?,?,?,?,?,'sending',?,?)""",
                (
                    reply_id,
                    user_id,
                    payload["account_id"],
                    kind,
                    key,
                    digest,
                    self.store._encrypt(payload),
                    now,
                    now,
                ),
            )
        return self.get(reply_id), True

    def get(self, reply_id):
        row = self.store._one(
            "SELECT * FROM replies WHERE user_id=? AND id=?", (self.store._user_id(), reply_id), "回复记录"
        )
        return self._public(row)

    def reply_payload(self, reply_id):
        row = self.store._one(
            "SELECT payload FROM replies WHERE user_id=? AND id=?",
            (self.store._user_id(), reply_id),
            "回复记录",
        )
        return self.store._decrypt(row["payload"])

    def confirm_unknown(self, reply_id, result):
        # Compare-and-set: a reader must never overwrite a concurrent terminal result.
        with self.store._transaction() as db:
            db.execute(
                """UPDATE replies SET status='succeeded',result=?,error=NULL,updated_at=?
                   WHERE id=? AND user_id=? AND status='unknown'""",
                (encode(result), timestamp(), reply_id, self.store._user_id()),
            )
        return self.get(reply_id)

    def finish(self, reply_id, status, *, result=None, error=None):
        if status not in {"succeeded", "failed", "unknown"}:
            raise ValueError("invalid reply state")
        user_id = self.store._user_id()
        with self.store._transaction() as db:
            db.execute(
                """UPDATE replies SET status=?,result=?,error=?,updated_at=?
                   WHERE id=? AND user_id=? AND status='sending'""",
                (
                    status,
                    encode(result) if result is not None else None,
                    encode(error) if error is not None else None,
                    timestamp(),
                    reply_id,
                    user_id,
                ),
            )
        return self.get(reply_id)

    def recover(self):
        # Called only when the application's exclusive process lease has been acquired.
        with self.store._transaction() as db:
            db.execute(
                """UPDATE replies SET status='unknown',error=?,updated_at=? WHERE status='sending'""",
                (
                    encode({"code": "interrupted", "message": "发送中断，外部结果未知，请核对平台后再操作"}),
                    timestamp(),
                ),
            )

    def remember_conversations(self, account_id, contexts):
        user_id = self.store._user_id()
        self.store.get_account(account_id)
        with self.store._transaction() as db:
            for conversation_id, context in contexts:
                db.execute(
                    """INSERT INTO conversation_contexts VALUES(?,?,?,?,?)
                       ON CONFLICT(user_id,account_id,conversation_id) DO UPDATE SET
                       payload=excluded.payload,updated_at=excluded.updated_at""",
                    (user_id, account_id, conversation_id, self.store._encrypt(context), timestamp()),
                )

    def conversation(self, account_id, conversation_id):
        row = self.store._one(
            """SELECT payload FROM conversation_contexts
               WHERE user_id=? AND account_id=? AND conversation_id=?""",
            (self.store._user_id(), account_id, conversation_id),
            "已读取的私信会话",
        )
        return self.store._decrypt(row["payload"])
