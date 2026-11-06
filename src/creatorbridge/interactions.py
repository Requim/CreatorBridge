"""User-scoped comment and direct-message use cases shared by HTTP and MCP."""

import asyncio
from datetime import datetime
from uuid import NAMESPACE_URL, uuid5

from .errors import DomainError
from .interaction_models import CommentPage, CommentRepliesPage, CommentReply, MessagePage, MessageReply, Page
from .interaction_platforms import (
    comment_sent,
    comments,
    confirmed_xhs_message,
    content,
    conversations,
    messages,
    message_sent,
)
from .interaction_storage import InteractionStore


class InteractionService:
    def __init__(self, store, clients):
        self.store, self.clients = store, clients
        self.records = InteractionStore(store)

    def _account(self, account_id):
        account = self.store.get_account(account_id)
        if account["status"] != "active":
            raise DomainError("account_needs_login", "账号需要重新登录")
        return account, self.store.account_credentials(account_id)

    async def list_comments(self, request: CommentPage):
        return await self._comments(request)

    async def list_content(self, request: Page):
        account, credentials = self._account(request.account_id)
        platform = account["platform"]
        body = {"cookie": credentials["cookie"]}
        if platform == "douyin":
            body["cursor"] = request.cursor
        else:
            if not request.cursor.isdecimal() and request.cursor != "":
                raise DomainError("invalid_cursor", "小红书作品游标必须为非负页码")
            if len(request.cursor) > 8:
                raise DomainError("invalid_cursor", "作品页码超出范围")
            body.update({"page": int(request.cursor or "0"), "tab": 0})
        response = await self.clients.request(platform, "interaction_content", body)
        return {
            "account_id": request.account_id,
            "platform": platform,
            **content(platform, response, request.cursor),
        }

    async def list_comment_replies(self, request: CommentRepliesPage):
        return await self._comments(request, request.comment_id)

    async def _comments(self, request, parent_id=None):
        account, credentials = self._account(request.account_id)
        platform = account["platform"]
        body = {
            "cookie": credentials["cookie"],
            "cursor": request.cursor or "0" if platform == "douyin" else request.cursor,
            "count": request.count,
            "item_id" if platform == "douyin" else "note_id": request.content_id,
        }
        if platform == "xhs" and request.xsec_token:
            body["xsec_token"] = request.xsec_token
        if parent_id:
            body["comment_id"] = parent_id
        response = await self.clients.request(
            platform, "interaction_replies" if parent_id else "interaction_comments", body
        )
        result = comments(platform, response, request.content_id, parent_id)
        return {"account_id": request.account_id, "platform": platform, **result}

    async def reply_comment(self, request: CommentReply):
        account, credentials = self._account(request.account_id)
        payload = request.model_dump(exclude={"idempotency_key"})
        record, claimed = self.records.claim("comment", payload, request.idempotency_key)
        if not claimed:
            return record
        platform = account["platform"]
        body = {"cookie": credentials["cookie"], "comment_id": request.comment_id}
        body.update(
            {"item_id": request.content_id, "text": request.text}
            if platform == "douyin"
            else {"note_id": request.content_id, "content": request.text}
        )
        return await self._send(record["id"], platform, "interaction_reply_comment", body, comment_sent)

    async def list_conversations(self, request: Page):
        account, credentials = self._account(request.account_id)
        platform = account["platform"]
        response = await self.clients.request(
            platform,
            "interaction_conversations",
            {
                "cookie": credentials["cookie"],
                "cursor": request.cursor or ("0" if platform == "douyin" else ""),
                "count": request.count,
            },
        )
        result, contexts = conversations(platform, response, account["external_id"], request.cursor)
        self.records.remember_conversations(request.account_id, contexts)
        return {"account_id": request.account_id, "platform": platform, **result}

    async def list_messages(self, request: MessagePage):
        account, credentials = self._account(request.account_id)
        platform = account["platform"]
        context = self.records.conversation(request.account_id, request.conversation_id)
        body = {"cookie": credentials["cookie"], "count": request.count}
        if platform == "douyin":
            body.update(
                {k: context[k] for k in ("conversation_id", "conversation_short_id", "conversation_type")}
            )
            body["cursor"] = request.cursor or "0"
        else:
            body.update({"peer_id": context["peer_id"], "cursor": request.cursor or context["max_store_id"]})
        response = await self.clients.request(platform, "interaction_messages", body)
        return {"account_id": request.account_id, "platform": platform, **messages(platform, response)}

    async def reply_message(self, request: MessageReply):
        account, credentials = self._account(request.account_id)
        context = self.records.conversation(request.account_id, request.conversation_id)
        platform = account["platform"]
        if platform == "douyin" and len(request.text.encode("utf-16-le")) > 1000:
            raise DomainError("invalid_text", "抖音私信最多500个UTF-16字符")
        if platform == "xhs" and len(request.text.encode("utf-16-le")) > 2000:
            raise DomainError("invalid_text", "小红书私信最多1000个UTF-16字符")
        payload = request.model_dump(exclude={"idempotency_key"})
        record, claimed = self.records.claim("message", payload, request.idempotency_key)
        if not claimed:
            return record
        body = {"cookie": credentials["cookie"], "client_message_id": str(uuid5(NAMESPACE_URL, record["id"]))}
        if platform == "douyin":
            security = credentials.get("security_sdk", {})
            required = ("ec_privateKey", "ticket", "ts_sign")
            if not all(security.get(k) for k in required):
                return self.records.finish(
                    record["id"],
                    "failed",
                    error={
                        "code": "security_context_required",
                        "message": "抖音账号缺少安全凭证，请重新扫码登录",
                    },
                )
            # This preparatory read cannot send a message; a failed token lookup is safe to report failed.
            try:
                token = await self.clients.request(
                    platform,
                    "interaction_security",
                    {"cookie": credentials["cookie"], **{k: security[k] for k in required}},
                )
                if not all(
                    isinstance(token.get(k), str) and token[k]
                    for k in ("identity_security_token", "identity_security_device_id")
                ):
                    raise DomainError("invalid_security_context", "抖音未返回有效安全凭证，请重新登录")
            except asyncio.CancelledError:
                self.records.finish(
                    record["id"],
                    "failed",
                    error={"code": "interrupted", "message": "安全凭证获取中断，尚未发送私信"},
                )
                raise
            except DomainError as error:
                return self.records.finish(
                    record["id"], "failed", error={"code": error.code, "message": error.message}
                )
            body.update({**context, **token, "text": request.text})
        else:
            body.update(
                {"peer_id": context["peer_id"], "sender_id": account["external_id"], "content": request.text}
            )
        result = await self._send(record["id"], platform, "interaction_reply_message", body, message_sent)
        return (
            await self.get_reply(record["id"])
            if result["status"] == "unknown" and platform == "xhs"
            else result
        )

    async def _send(self, reply_id, platform, operation, body, normalize):
        try:
            response = await self.clients.request(platform, operation, body)
            result = normalize(platform, response)
        except asyncio.CancelledError:
            self.records.finish(
                reply_id,
                "unknown",
                error={"code": "interrupted", "message": "发送中断，结果未知，请核对平台"},
            )
            raise
        except DomainError as error:
            return self.records.finish(
                reply_id,
                "unknown" if error.uncertain else "failed",
                error={"code": error.code, "message": error.message},
            )
        except Exception:
            return self.records.finish(
                reply_id, "unknown", error={"code": "internal_error", "message": "发送结果未知，请核对平台"}
            )
        return self.records.finish(reply_id, "succeeded", result=result)

    async def get_reply(self, reply_id):
        record = self.records.get(reply_id)
        if record["status"] != "unknown" or record["kind"] != "message":
            return record
        try:
            payload = self.records.reply_payload(reply_id)
            account, credentials = self._account(record["account_id"])
            if account["platform"] != "xhs":
                return record
            # Refresh max_store_id before history: the cached pre-send cursor excludes the new message.
            page = await self.list_conversations(Page(account_id=record["account_id"], count=100))
            if not any(item["id"] == payload["conversation_id"] for item in page["items"]):
                return record
            context = self.records.conversation(record["account_id"], payload["conversation_id"])
            response = await self.clients.request(
                "xhs",
                "interaction_messages",
                {
                    "cookie": credentials["cookie"],
                    "peer_id": context["peer_id"],
                    "cursor": context["max_store_id"],
                    "count": 100,
                },
            )
            result = confirmed_xhs_message(
                response,
                str(uuid5(NAMESPACE_URL, reply_id)),
                account["external_id"],
                context["peer_id"],
                payload["text"],
                datetime.fromisoformat(record["created_at"]).timestamp() * 1000,
            )
            if result:
                return self.records.confirm_unknown(reply_id, result)
        except (DomainError, KeyError, TypeError, ValueError):
            # Read failures and missing evidence preserve uncertainty. Never resend.
            pass
        return self.records.get(reply_id)
