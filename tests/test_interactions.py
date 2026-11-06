"""Observable interaction contracts; only the remote platform HTTP is replaced."""

import asyncio
import json

import httpx
import pytest

from creatorbridge.errors import DomainError
from creatorbridge.identity import principal_scope
from creatorbridge.platforms import CreatorClients
from creatorbridge.service import Application
from creatorbridge.storage import Store


class InteractionHTTP:
    def __init__(self):
        self.calls = []
        self.mode = "success"
        self.entered = asyncio.Event()
        self.release = asyncio.Event()

    async def __call__(self, request):
        body = json.loads(request.content)
        self.calls.append((request.url.path, body))
        path = request.url.path
        if path.endswith("im_security"):
            data = {
                "identity_security_token": '{"token":"PRIVATE-token"}',
                "identity_security_device_id": "PRIVATE-device",
            }
        elif path.endswith("conversations"):
            data = (
                {
                    "status_code": 0,
                    "body": {
                        "get_conversation_list_body": {
                            "list": [
                                {
                                    "conversation_id": "chat-1",
                                    "conversation_short_id": "9007199254740993",
                                    "conversation_type": 1,
                                    "ticket": "PRIVATE-ticket",
                                    "first_page_participants": {
                                        "participants": [{"user_id": "other", "alias": "Reader"}]
                                    },
                                }
                            ],
                            "has_more": True,
                            "next_cursor": "9007199254740995",
                        }
                    },
                }
                if "/douyin/" in path
                else {
                    "code": 0,
                    "success": True,
                    "data": {
                        "chats": [
                            {
                                "chat_user_id": "chat-1",
                                "user_id": "profile-not-recipient",
                                "max_store_id": "98",
                                "info": {"nickname": "Reader"},
                                "last_msg_content": "hi",
                            }
                        ]
                    },
                }
            )
        elif path.endswith("messages") and not path.endswith("reply_message"):
            data = (
                {
                    "status_code": 0,
                    "body": {
                        "messages_in_conversation_body": {
                            "messages": [
                                {
                                    "server_message_id": "9007199254740993",
                                    "sender": "other",
                                    "message_type": 7,
                                    "content": '{"text":"hello","aweType":774}',
                                    "create_time": "123",
                                }
                            ],
                            "has_more": False,
                            "next_cursor": "0",
                        }
                    },
                }
                if "/douyin/" in path
                else {
                    "code": 0,
                    "success": True,
                    "data": {
                        "out_message_list": [
                            {
                                "id": "9007199254740993",
                                "store_id": "98",
                                "sender_id": "other",
                                "receiver_id": "me",
                                "content": '{"contentType":1,"content":"hello"}',
                                "group_chat": False,
                                "created_at": 123,
                            }
                        ]
                    },
                }
            )
        elif path.endswith("reply_message"):
            if self.mode == "timeout":
                raise httpx.ReadTimeout("PRIVATE", request=request)
            data = (
                {
                    "status_code": 0,
                    "body": {"send_message_body": {"server_message_id": "9007199254740997", "status": 0}},
                }
                if "/douyin/" in path
                else {
                    "code": 0,
                    "success": True,
                    "data": {
                        "message_id": "9007199254740997",
                        "store_id": "99",
                        "client_message_id": body["client_message_id"],
                        "native": {"chat_ack": "PRIVATE-ack"},
                    },
                }
            )
            if self.mode == "malformed":
                data = {"status_code": 0, "code": 0, "success": True}
            if self.mode == "rejected":
                data = (
                    {"status_code": 0, "body": {"send_message_body": {"status": 7}}}
                    if "/douyin/" in path
                    else {"code": 7, "success": False}
                )
        elif path.endswith("reply_comment") or path.endswith("comment_user"):
            self.entered.set()
            if self.mode == "wait":
                await self.release.wait()
            if self.mode == "timeout":
                raise httpx.ReadTimeout("PRIVATE cookie=secret", request=request)
            if self.mode == "rejected":
                data = {"status_code": 7} if "/douyin/" in path else {"code": -1, "success": False}
            elif self.mode == "malformed":
                data = {"unexpected": "PRIVATE upstream detail"}
            else:
                data = (
                    {"status_code": 0, "comment_info": {"comment_id": "sent-dy"}}
                    if "/douyin/" in path
                    else {"code": 0, "success": True, "data": {"comment": {"id": "sent-xhs"}}}
                )
        elif path.endswith("comments_aweme_list"):
            data = {
                "status_code": 0,
                "item_info_list": [{"item_id": "work-1", "title": "My work", "comment_count": 3}],
                "cursor": 50,
                "has_more": 1,
            }
        elif path.endswith("note_list"):
            data = {
                "code": 0,
                "success": True,
                "data": {
                    "notes": [
                        {
                            "id": "work-1",
                            "display_title": "My work",
                            "comments_count": 3,
                            "xsec_token": "note-context",
                        }
                    ],
                    "page": 0,
                },
            }
        elif path.endswith("comment_replies"):
            data = (
                {"status_code": 0, "comment_info_list": [], "cursor": 0, "has_more": 0}
                if "/douyin/" in path
                else {"code": 0, "success": True, "data": {"comments": [], "cursor": "", "has_more": False}}
            )
        elif path.endswith("comments_list"):
            data = {
                "status_code": 0,
                "comment_info_list": [
                    {
                        "comment_id": "9007199254740993",
                        "text": "hello",
                        "user_info": {"user_id": "reader-1", "screen_name": "Reader"},
                        "create_time": 123,
                        "reply_count": 2,
                    }
                ],
                "cursor": 17,
                "has_more": 1,
            }
        elif path.endswith("comment_list"):
            data = {
                "code": 0,
                "success": True,
                "data": {
                    "comments": [
                        {
                            "id": "comment-xhs",
                            "note_id": "work-1",
                            "content": "hello",
                            "user_info": {"user_id": "reader-1", "nickname": "Reader"},
                            "create_time": 123000,
                            "sub_comment_count": "2",
                        }
                    ],
                    "cursor": "next-xhs",
                    "has_more": True,
                },
            }
        else:
            return httpx.Response(404)
        if self.mode == "bad_list" and not path.endswith(("reply_comment", "comment_user")):
            data = {"status_code": 0, "comment_info_list": "broken", "has_more": False}
        if self.mode == "rejected_list":
            data = {"status_code": 8, "comment_info_list": [], "has_more": False}
        return httpx.Response(200, json={"code": 200, "msg": "success", "data": data})


@pytest.fixture
def interactions(settings):
    remote = InteractionHTTP()
    http = httpx.AsyncClient(transport=httpx.MockTransport(remote))
    app = Application(
        settings,
        Store(settings.database, settings.secret_key.get_secret_value()),
        CreatorClients(settings, http=http),
    )
    yield app, remote
    app.store.close()


@pytest.mark.parametrize(
    "platform,comment_id,next_cursor",
    [("douyin", "9007199254740993", "17"), ("xhs", "comment-xhs", "next-xhs")],
)
async def test_comments_use_saved_cookie_and_keep_ids_and_pagination(
    interactions, platform, comment_id, next_cursor
):
    from creatorbridge.interaction_models import CommentPage

    app, remote = interactions
    account = app.store.save_account(platform, "me", "Me", {"cookie": "PRIVATE-cookie"})
    result = await app.interactions.list_comments(CommentPage(account_id=account["id"], content_id="work-1"))
    assert result["items"][0]["id"] == comment_id
    assert result["items"][0]["text"] == "hello"
    assert result["items"][0]["reply_count"] == 2
    assert result["items"][0]["author"] == {"id": "reader-1", "nickname": "Reader"}
    assert result["next_cursor"] == next_cursor and result["has_more"] is True
    assert remote.calls[0][1]["cookie"] == "PRIVATE-cookie"
    assert "PRIVATE" not in json.dumps(result)


@pytest.mark.parametrize("mode", ["bad_list", "rejected_list"])
async def test_damaged_or_rejected_lists_do_not_become_empty_success(interactions, mode):
    from creatorbridge.interaction_models import CommentPage

    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
    remote.mode = mode
    with pytest.raises(DomainError):
        await app.interactions.list_comments(CommentPage(account_id=account["id"], content_id="work-1"))


def reply_input(account_id, key="reply-1", text="Thanks!"):
    from creatorbridge.interaction_models import CommentReply

    return CommentReply(
        account_id=account_id, content_id="work-1", comment_id="comment-1", text=text, idempotency_key=key
    )


@pytest.mark.parametrize(
    "platform,path", [("douyin", "/api/douyin/reply_comment"), ("xhs", "/api/xhs/comment_user")]
)
async def test_reply_is_persisted_and_duplicate_key_never_sends_again(interactions, platform, path):
    app, remote = interactions
    account = app.store.save_account(platform, "me", "Me", {"cookie": "PRIVATE-cookie"})
    request = reply_input(account["id"])
    first = await app.interactions.reply_comment(request)
    again = await app.interactions.reply_comment(request)
    assert first["status"] == "succeeded" and again == first
    assert len(remote.calls) == 1 and remote.calls[0][0] == path
    expected = {"cookie": "PRIVATE-cookie", "comment_id": "comment-1"}
    expected.update(
        {"item_id": "work-1", "text": "Thanks!"}
        if platform == "douyin"
        else {"note_id": "work-1", "content": "Thanks!"}
    )
    assert remote.calls[0][1] == expected
    assert "PRIVATE" not in json.dumps(first)
    with pytest.raises(DomainError) as error:
        await app.interactions.reply_comment(reply_input(account["id"], text="Changed"))
    assert error.value.code == "idempotency_conflict" and len(remote.calls) == 1


@pytest.mark.parametrize(
    "mode,status", [("timeout", "unknown"), ("malformed", "unknown"), ("rejected", "failed")]
)
async def test_failed_or_unknown_reply_is_truthful_and_never_automatically_retried(
    interactions, mode, status
):
    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "PRIVATE-cookie"})
    remote.mode = mode
    first = await app.interactions.reply_comment(reply_input(account["id"]))
    assert first["status"] == status
    assert "PRIVATE" not in json.dumps(first)
    assert (await app.interactions.reply_comment(reply_input(account["id"])))["id"] == first["id"]
    assert len(remote.calls) == 1


async def test_concurrent_identical_reply_has_only_one_sender(interactions):
    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
    remote.mode = "wait"
    first = asyncio.create_task(app.interactions.reply_comment(reply_input(account["id"])))
    await asyncio.wait_for(remote.entered.wait(), 1)
    try:
        second = await app.interactions.reply_comment(reply_input(account["id"]))
        assert second["status"] == "sending"
    finally:
        remote.release.set()
    assert (await first)["status"] == "succeeded" and len(remote.calls) == 1


async def test_cancelled_send_persists_unknown(interactions):
    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
    remote.mode = "wait"
    task = asyncio.create_task(app.interactions.reply_comment(reply_input(account["id"])))
    await asyncio.wait_for(remote.entered.wait(), 1)
    task.cancel()
    with pytest.raises(asyncio.CancelledError):
        await task
    assert (await app.interactions.reply_comment(reply_input(account["id"])))["status"] == "unknown"
    assert len(remote.calls) == 1


async def test_foreign_accounts_and_reply_records_are_inaccessible(interactions):
    from creatorbridge.interaction_models import CommentPage

    app, remote = interactions
    admin = app.identity.bootstrap("admin", "AdminPassword-1234")
    with principal_scope(admin):
        app.identity.create_user("alice", "AlicePassword-1234")
        account = app.store.save_account("douyin", "me", "Me", {"cookie": "admin-cookie"})
        reply = await app.interactions.reply_comment(reply_input(account["id"]))
    alice = app.identity.authenticate_password("alice", "AlicePassword-1234")
    with principal_scope(alice):
        for action in [
            lambda: app.interactions.list_comments(CommentPage(account_id=account["id"], content_id="w")),
            lambda: app.interactions.reply_comment(reply_input(account["id"])),
        ]:
            with pytest.raises(DomainError) as error:
                await action()
            assert error.value.code == "not_found"
        with pytest.raises(DomainError) as error:
            await app.interactions.get_reply(reply["id"])
        assert error.value.code == "not_found"
    assert len(remote.calls) == 1


async def test_needs_login_account_does_not_send(interactions):
    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
    app.store.set_account_status(account["id"], "needs_login")
    with pytest.raises(DomainError) as error:
        await app.interactions.reply_comment(reply_input(account["id"]))
    assert error.value.code == "account_needs_login" and not remote.calls


@pytest.mark.parametrize(
    "field,value", [("text", "   "), ("comment_id", " "), ("idempotency_key", "\n"), ("text", "x" * 1001)]
)
def test_reply_validates_before_platform_side_effects(field, value):
    from creatorbridge.interaction_models import CommentReply
    from pydantic import ValidationError

    values = {
        "account_id": "a",
        "content_id": "n",
        "comment_id": "c",
        "text": "hello",
        "idempotency_key": "k",
    }
    with pytest.raises(ValidationError):
        CommentReply(**{**values, field: value})


@pytest.mark.parametrize("platform", ["douyin", "xhs"])
async def test_content_discovery_preserves_required_comment_context(interactions, platform):
    from creatorbridge.interaction_models import Page

    app, remote = interactions
    account = app.store.save_account(platform, "me", "Me", {"cookie": "secret"})
    result = await app.interactions.list_content(Page(account_id=account["id"]))
    assert result["items"][0]["id"] == "work-1"
    assert result["items"][0]["title"] == "My work" and result["items"][0]["comment_count"] == 3
    assert result["has_more"] is (True if platform == "douyin" else None)
    assert result["next_cursor"] == ("50" if platform == "douyin" else "1")
    if platform == "xhs":
        assert result["items"][0]["xsec_token"] == "note-context"


async def test_recovery_does_not_resend_unfinished_reply_and_payload_is_encrypted(interactions):
    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
    payload = reply_input(account["id"], text="PRIVATE text").model_dump(exclude={"idempotency_key"})
    record, claimed = app.interactions.records.claim("comment", payload, "reply-1")
    assert claimed
    row = app.store._db.execute("SELECT payload FROM replies WHERE id=?", (record["id"],)).fetchone()
    assert "PRIVATE text" not in row["payload"]
    app.interactions.records.recover()
    reply = await app.interactions.reply_comment(reply_input(account["id"], text="PRIVATE text"))
    assert reply["status"] == "unknown" and not remote.calls


async def test_real_mcp_discovers_and_calls_comment_tools_without_credentials(interactions, settings):
    from creatorbridge.server import create_http_app, create_server
    from mcp import ClientSession
    from mcp.client.streamable_http import streamable_http_client
    from test_mcp import running_http

    app, remote = interactions
    account = app.store.save_account("douyin", "me", "Me", {"cookie": "PRIVATE-cookie"})
    xhs_account = app.store.save_account("xhs", "me", "Me", {"cookie": "PRIVATE-cookie"})
    async with running_http(create_http_app(create_server(settings, app), settings)) as url:
        async with httpx.AsyncClient(
            headers={"Authorization": "Bearer test-mcp-token"}, trust_env=False
        ) as client:
            async with streamable_http_client(url, http_client=client) as (read, write, _):
                async with ClientSession(read, write) as session:
                    await session.initialize()
                    tools = {t.name: t for t in (await session.list_tools()).tools}
                    assert {
                        "list_content",
                        "list_comments",
                        "list_comment_replies",
                        "reply_comment",
                        "get_reply",
                        "list_conversations",
                        "list_messages",
                        "reply_message",
                    } <= tools.keys()
                    assert tools["list_comments"].annotations.readOnlyHint
                    assert not tools["reply_comment"].annotations.readOnlyHint
                    capabilities = await session.call_tool("platform_capabilities", {})
                    for platform in ("douyin", "xhs"):
                        flags = capabilities.structuredContent["platforms"][platform]
                        assert flags["comments_read"] and flags["comments_reply"]
                        assert flags["messages_read"] and flags["messages_reply"]
                    read_result = await session.call_tool(
                        "list_comments", {"account_id": account["id"], "content_id": "work-1"}
                    )
                    assert (
                        not read_result.isError
                        and read_result.structuredContent["items"][0]["text"] == "hello"
                    )
                    result = await session.call_tool(
                        "reply_comment", {"request": reply_input(account["id"]).model_dump()}
                    )
                    assert not result.isError and result.structuredContent["status"] == "succeeded"
                    assert "PRIVATE-cookie" not in result.model_dump_json()
                    conversations = await session.call_tool(
                        "list_conversations", {"account_id": xhs_account["id"]}
                    )
                    assert (
                        not conversations.isError
                        and conversations.structuredContent["items"][0]["id"] == "chat-1"
                    )
                    history = await session.call_tool(
                        "list_messages", {"account_id": xhs_account["id"], "conversation_id": "chat-1"}
                    )
                    assert not history.isError and history.structuredContent["items"][0]["text"] == "hello"
                    sent = await session.call_tool(
                        "reply_message",
                        {
                            "request": {
                                "account_id": xhs_account["id"],
                                "conversation_id": "chat-1",
                                "text": "Thanks",
                                "idempotency_key": "mcp-dm",
                            }
                        },
                    )
                    assert not sent.isError and sent.structuredContent["status"] == "succeeded"
                    receipt = await session.call_tool("get_reply", {"reply_id": sent.structuredContent["id"]})
                    assert not receipt.isError and receipt.structuredContent == sent.structuredContent
                    assert tools["get_reply"].annotations.readOnlyHint
                    assert tools["get_reply"].annotations.openWorldHint


async def test_management_comments_share_service_and_replies_require_csrf(interactions, settings):
    from creatorbridge.server import create_http_app, create_server
    from test_mcp import running_http

    app, remote = interactions
    admin = app.identity.bootstrap("admin", "AdminPassword-1234")
    with principal_scope(admin):
        account = app.store.save_account("douyin", "me", "Me", {"cookie": "secret"})
        xhs_account = app.store.save_account("xhs", "me", "Me", {"cookie": "secret"})
    async with running_http(create_http_app(create_server(settings, app), settings)) as url:
        async with httpx.AsyncClient(base_url=url.removesuffix("/mcp"), trust_env=False) as client:
            assert (
                await client.get(
                    "/api/interactions/comments", params={"account_id": account["id"], "content_id": "work-1"}
                )
            ).status_code == 401
            login = await client.post(
                "/api/auth/login", json={"username": "admin", "password": "AdminPassword-1234"}
            )
            result = await client.get(
                "/api/interactions/comments", params={"account_id": account["id"], "content_id": "work-1"}
            )
            assert result.status_code == 200 and result.json()["items"][0]["text"] == "hello"
            assert (
                await client.post(
                    "/api/interactions/reply-comment", json=reply_input(account["id"]).model_dump()
                )
            ).status_code == 403
            result = await client.post(
                "/api/interactions/reply-comment",
                json=reply_input(account["id"]).model_dump(),
                headers={"X-CSRF-Token": login.json()["csrf_token"]},
            )
            assert result.status_code == 200 and result.json()["status"] == "succeeded"
            conversations = await client.get(
                "/api/interactions/conversations", params={"account_id": xhs_account["id"]}
            )
            assert conversations.status_code == 200 and conversations.json()["items"][0]["id"] == "chat-1"
            history = await client.get(
                "/api/interactions/messages",
                params={"account_id": xhs_account["id"], "conversation_id": "chat-1"},
            )
            assert history.status_code == 200 and history.json()["items"][0]["text"] == "hello"
            payload = {
                "account_id": xhs_account["id"],
                "conversation_id": "chat-1",
                "text": "Thanks",
                "idempotency_key": "http-dm",
            }
            assert (await client.post("/api/interactions/reply-message", json=payload)).status_code == 403
            sent = await client.post(
                "/api/interactions/reply-message",
                json=payload,
                headers={"X-CSRF-Token": login.json()["csrf_token"]},
            )
            assert sent.status_code == 200 and sent.json()["status"] == "succeeded"
            receipt = await client.get(f"/api/interactions/replies/{sent.json()['id']}")
            assert receipt.status_code == 200 and receipt.json() == sent.json()


@pytest.mark.parametrize("platform", ["douyin", "xhs"])
async def test_dm_observed_context_history_and_idempotent_send(interactions, platform):
    from creatorbridge.interaction_models import MessagePage, MessageReply, Page
    from uuid import UUID

    app, remote = interactions
    credentials = {
        "cookie": "PRIVATE-cookie",
        "security_sdk": {
            "ec_privateKey": "PRIVATE-key",
            "ticket": "PRIVATE-sdk-ticket",
            "ts_sign": "PRIVATE-ts",
        },
    }
    account = app.store.save_account(platform, "me", "Me", credentials)
    args = {"account_id": account["id"], "conversation_id": "chat-1"}
    # Arbitrary recipient IDs cannot be sent to or read before observing a conversation.
    for action in [
        lambda: app.interactions.list_messages(MessagePage(**args)),
        lambda: app.interactions.reply_message(MessageReply(**args, text="Thanks", idempotency_key="dm-1")),
    ]:
        with pytest.raises(DomainError):
            await action()
    assert not remote.calls
    conversations = await app.interactions.list_conversations(Page(account_id=account["id"]))
    assert conversations["items"][0]["id"] == "chat-1"
    assert "PRIVATE" not in json.dumps(conversations)
    assert conversations["has_more"] is (True if platform == "douyin" else None)
    result = await app.interactions.list_messages(MessagePage(**args))
    assert result["items"][0]["id"] == "9007199254740993" and result["items"][0]["text"] == "hello"
    history_body = remote.calls[-1][1]
    assert history_body["conversation_short_id" if platform == "douyin" else "peer_id"] == (
        "9007199254740993" if platform == "douyin" else "chat-1"
    )
    if platform == "xhs":
        assert history_body["cursor"] == "98"
        assert result["has_more"] is None and result["next_cursor"] == "97"
    request = MessageReply(**args, text="Thanks", idempotency_key="dm-1")
    sent = await app.interactions.reply_message(request)
    assert sent["status"] == "succeeded" and sent["result"]["message_id"] == "9007199254740997"
    assert "PRIVATE" not in json.dumps(sent)
    send_body = remote.calls[-1][1]
    assert send_body["text" if platform == "douyin" else "content"] == "Thanks"
    assert UUID(send_body["client_message_id"])
    if platform == "xhs":
        assert send_body["sender_id"] == "me" and send_body["peer_id"] == "chat-1"
    else:
        assert send_body["identity_security_device_id"] == "PRIVATE-device"
        assert remote.calls[-2][0].endswith("im_security")
    count = len(remote.calls)
    assert await app.interactions.reply_message(request) == sent
    assert len(remote.calls) == count


@pytest.mark.parametrize(
    "envelope,text,kind",
    [
        ({"contentType": 1, "content": "normal"}, "normal", "text"),
        ({"contentType": 1, "content": "123"}, "123", "text"),
        ({"contentType": 1, "content": "true"}, "true", "text"),
        ({"content_type": 1, "content": '{"text":"nested"}'}, "nested", "text"),
        ({"contentType": 2, "content": '{"private_image_url":"opaque"}'}, "", "2"),
    ],
)
def test_xhs_history_text_follows_verified_envelope(envelope, text, kind):
    from creatorbridge.interaction_platforms import message_text

    actual_text, actual_kind = message_text(json.dumps(envelope), "xhs")
    assert actual_text == text and actual_kind == kind


def test_douyin_protobuf_default_false_pages_are_valid():
    from creatorbridge.interaction_platforms import conversations, messages

    result, contexts = conversations(
        "douyin", {"status_code": 0, "body": {"get_conversation_list_body": {}}}, "me", ""
    )
    assert result == {"items": [], "has_more": False, "next_cursor": None} and not contexts
    history = messages("douyin", {"status_code": 0, "body": {"messages_in_conversation_body": {}}})
    assert history == {"items": [], "has_more": False, "next_cursor": None}


async def test_dm_context_cannot_be_reused_by_another_account_or_user(interactions):
    from creatorbridge.interaction_models import MessagePage, MessageReply, Page

    app, remote = interactions
    admin = app.identity.bootstrap("admin", "AdminPassword-1234")
    with principal_scope(admin):
        app.identity.create_user("alice", "AlicePassword-1234")
        account = app.store.save_account("xhs", "me", "Me", {"cookie": "secret"})
        second = app.store.save_account("xhs", "me2", "Me2", {"cookie": "secret2"})
        await app.interactions.list_conversations(Page(account_id=account["id"]))
        with pytest.raises(DomainError):
            await app.interactions.list_messages(
                MessagePage(account_id=second["id"], conversation_id="chat-1")
            )
    alice = app.identity.authenticate_password("alice", "AlicePassword-1234")
    with principal_scope(alice):
        with pytest.raises(DomainError):
            await app.interactions.reply_message(
                MessageReply(
                    account_id=account["id"], conversation_id="chat-1", text="bad", idempotency_key="k"
                )
            )
    assert len(remote.calls) == 1
    row = app.store._db.execute("SELECT payload FROM conversation_contexts").fetchone()
    assert "chat-1" not in row["payload"] and "PRIVATE" not in row["payload"]


@pytest.mark.parametrize("platform", ["douyin", "xhs"])
@pytest.mark.parametrize(
    "mode,status", [("timeout", "unknown"), ("malformed", "unknown"), ("rejected", "failed")]
)
async def test_dm_receipt_failures_are_persisted_without_resend(interactions, platform, mode, status):
    from creatorbridge.interaction_models import MessageReply, Page

    app, remote = interactions
    account = app.store.save_account(
        platform,
        "me",
        "Me",
        {"cookie": "secret", "security_sdk": {"ec_privateKey": "key", "ticket": "ticket", "ts_sign": "ts"}},
    )
    await app.interactions.list_conversations(Page(account_id=account["id"]))
    remote.mode = mode
    request = MessageReply(
        account_id=account["id"], conversation_id="chat-1", text="Hello", idempotency_key="dm-fail"
    )
    sent = await app.interactions.reply_message(request)
    assert sent["status"] == status
    count = len(remote.calls)
    assert (await app.interactions.reply_message(request))["id"] == sent["id"]
    assert len(remote.calls) == count


@pytest.fixture
def uncertain_xhs_reply(interactions):
    from datetime import datetime
    from uuid import NAMESPACE_URL, uuid5

    app, _ = interactions
    account = app.store.save_account("xhs", "me", "Me", {"cookie": "PRIVATE-cookie"})
    payload = {"account_id": account["id"], "conversation_id": "chat-1", "text": "TEST"}
    record, _ = app.interactions.records.claim("message", payload, "uncertain-send")
    app.interactions.records.finish(record["id"], "unknown", error={"code": "platform_http_error"})
    row = {
        "uuid": str(uuid5(NAMESPACE_URL, record["id"])),
        "id": "native-message",
        "sender_id": "me",
        "receiver_id": "chat-1",
        "store_id": 99,
        "created_at": int(datetime.fromisoformat(record["created_at"]).timestamp() * 1000),
        "group_chat": False,
        "command": None,
        "content": json.dumps({"content_type": 1, "content": "TEST"}),
    }
    state = {"rows": [row], "fail_read": False, "calls": []}

    async def transport(request):
        state["calls"].append((request.url.path, json.loads(request.content)))
        assert request.url.path in ("/api/xhs/conversations", "/api/xhs/messages")
        if state["fail_read"]:
            return httpx.Response(502)
        if request.url.path.endswith("conversations"):
            data = {"chats": [{"chat_user_id": "chat-1", "max_store_id": 99, "info": {"nickname": "Reader"}}]}
        else:
            assert json.loads(request.content)["cursor"] == "99"
            data = {"out_message_list": state["rows"]}
        return httpx.Response(200, json={"code": 200, "data": {"code": 0, "success": True, "data": data}})

    app.clients.http = httpx.AsyncClient(transport=httpx.MockTransport(transport))
    return app, record, state


async def queried_reply(app, reply_id):
    import inspect

    value = app.interactions.get_reply(reply_id)
    return await value if inspect.isawaitable(value) else value


async def test_unknown_xhs_receipt_is_confirmed_by_exact_client_uuid_without_resend(uncertain_xhs_reply):
    app, record, state = uncertain_xhs_reply
    result = await queried_reply(app, record["id"])
    assert result["status"] == "succeeded"
    assert result["result"] == {
        "accepted": True,
        "message_id": "native-message",
        "confirmed_by": "message_history",
    }
    assert result["error"] is None and "PRIVATE" not in json.dumps(result)
    assert len(state["calls"]) == 2
    assert (await queried_reply(app, record["id"])) == result
    assert len(state["calls"]) == 2


@pytest.mark.parametrize(
    "change",
    ["uuid", "sender", "receiver", "text", "type", "group", "timestamp", "duplicate", "empty", "read_error"],
)
async def test_history_reconciliation_requires_unambiguous_matching_evidence(uncertain_xhs_reply, change):
    app, record, state = uncertain_xhs_reply
    row = state["rows"][0]
    if change in {"uuid", "sender", "receiver"}:
        row[{"uuid": "uuid", "sender": "sender_id", "receiver": "receiver_id"}[change]] = "other"
    elif change in {"text", "type"}:
        row["content"] = json.dumps(
            {"content_type": 3 if change == "type" else 1, "content": "OTHER" if change == "text" else "TEST"}
        )
    elif change == "group":
        row["group_chat"] = True
    elif change == "timestamp":
        row["created_at"] = 0
    elif change == "duplicate":
        state["rows"].append(dict(row))
    elif change == "empty":
        state["rows"] = []
    else:
        state["fail_read"] = True
    result = await queried_reply(app, record["id"])
    assert result["status"] == "unknown" and result["result"] is None
    assert result["error"]["code"] == "platform_http_error"


async def test_uncertain_send_response_uses_read_only_history_confirmation(uncertain_xhs_reply):
    from creatorbridge.interaction_models import MessageReply

    app, record, state = uncertain_xhs_reply
    # Seed the existing-conversation context, then exercise a new send attempt with lost HTTP response.
    app.interactions.records.remember_conversations(
        record["account_id"], [("chat-1", {"peer_id": "chat-1", "max_store_id": "98"})]
    )
    inner = app.clients.http

    async def transport(request):
        if request.url.path.endswith("reply_message"):
            state["calls"].append((request.url.path, json.loads(request.content)))
            state["rows"][0]["uuid"] = json.loads(request.content)["client_message_id"]
            return httpx.Response(502)
        return await inner.send(request)

    app.clients.http = httpx.AsyncClient(transport=httpx.MockTransport(transport))
    request = MessageReply(
        account_id=record["account_id"], conversation_id="chat-1", text="TEST", idempotency_key="new-attempt"
    )
    result = await app.interactions.reply_message(request)
    assert result["status"] == "succeeded" and result["result"]["confirmed_by"] == "message_history"
    assert await app.interactions.reply_message(request) == result
    assert [path for path, _ in state["calls"]].count("/api/xhs/reply_message") == 1
