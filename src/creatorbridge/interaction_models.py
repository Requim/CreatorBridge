"""Inputs shared by the interaction HTTP and MCP adapters."""

from typing import Annotated

from pydantic import BaseModel, ConfigDict, Field, StringConstraints, field_validator

Identifier = Annotated[str, StringConstraints(min_length=1, max_length=256, pattern=r"^\S+$")]
Text = Annotated[str, Field(min_length=1, max_length=1000)]


class Page(BaseModel):
    model_config = ConfigDict(extra="forbid")
    account_id: Identifier
    cursor: Annotated[str, Field(max_length=4096)] = ""
    count: Annotated[int, Field(ge=1, le=100)] = 20


class CommentPage(Page):
    content_id: Identifier
    xsec_token: Annotated[str, Field(max_length=4096)] = ""


class CommentRepliesPage(CommentPage):
    comment_id: Identifier


class MessagePage(Page):
    conversation_id: Identifier


class Reply(BaseModel):
    model_config = ConfigDict(extra="forbid")
    account_id: Identifier
    text: Text
    idempotency_key: Annotated[str, Field(min_length=1, max_length=200)]

    @field_validator("text", "idempotency_key")
    @classmethod
    def nonblank(cls, value):
        if not value.strip():
            raise ValueError("内容和幂等键不能为空白")
        return value


class CommentReply(Reply):
    content_id: Identifier
    comment_id: Identifier


class MessageReply(Reply):
    conversation_id: Identifier
