"""Management routes sharing the MCP interaction use cases and authentication."""

from typing import Annotated

from fastapi import Query

from .interaction_models import (
    CommentPage,
    CommentRepliesPage,
    CommentReply,
    Identifier,
    MessagePage,
    MessageReply,
    Page,
)

Cursor = Annotated[str, Query(max_length=4096)]
Count = Annotated[int, Query(ge=1, le=100)]


def register_interaction_routes(web, application, auth):
    @web.get("/api/interactions/content")
    async def content(account_id: Identifier, cursor: Cursor = "", count: Count = 20, principal=auth):
        return await application().interactions.list_content(
            Page(account_id=account_id, cursor=cursor, count=count)
        )

    @web.get("/api/interactions/comments")
    async def comments(
        account_id: Identifier,
        content_id: Identifier,
        cursor: Cursor = "",
        count: Count = 20,
        xsec_token: Cursor = "",
        principal=auth,
    ):
        return await application().interactions.list_comments(
            CommentPage(
                account_id=account_id,
                content_id=content_id,
                cursor=cursor,
                count=count,
                xsec_token=xsec_token,
            )
        )

    @web.get("/api/interactions/comment-replies")
    async def replies(
        account_id: Identifier,
        content_id: Identifier,
        comment_id: Identifier,
        cursor: Cursor = "",
        count: Count = 20,
        xsec_token: Cursor = "",
        principal=auth,
    ):
        return await application().interactions.list_comment_replies(
            CommentRepliesPage(
                account_id=account_id,
                content_id=content_id,
                comment_id=comment_id,
                cursor=cursor,
                count=count,
                xsec_token=xsec_token,
            )
        )

    @web.post("/api/interactions/reply-comment")
    async def reply_comment(request: CommentReply, principal=auth):
        return await application().interactions.reply_comment(request)

    @web.get("/api/interactions/replies/{reply_id}")
    async def reply(reply_id: Identifier, principal=auth):
        return await application().interactions.get_reply(reply_id)

    @web.get("/api/interactions/conversations")
    async def conversations(account_id: Identifier, cursor: Cursor = "", count: Count = 20, principal=auth):
        return await application().interactions.list_conversations(
            Page(account_id=account_id, cursor=cursor, count=count)
        )

    @web.get("/api/interactions/messages")
    async def messages(
        account_id: Identifier,
        conversation_id: Identifier,
        cursor: Cursor = "",
        count: Count = 20,
        principal=auth,
    ):
        return await application().interactions.list_messages(
            MessagePage(account_id=account_id, conversation_id=conversation_id, cursor=cursor, count=count)
        )

    @web.post("/api/interactions/reply-message")
    async def reply_message(request: MessageReply, principal=auth):
        return await application().interactions.reply_message(request)
