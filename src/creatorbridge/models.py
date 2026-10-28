from typing import Annotated, Literal

from pydantic import AnyHttpUrl, BaseModel, ConfigDict, Field, field_validator

Platform = Literal["douyin", "xhs"]
MediaKind = Literal["image", "video"]
NonEmpty = Annotated[str, Field(min_length=1, max_length=4096)]


class MaterialInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    name: Annotated[str, Field(min_length=1, max_length=200)]
    url: AnyHttpUrl
    kind: MediaKind

    @field_validator("url")
    @classmethod
    def no_inline_credentials(cls, value):
        if value.username or value.password:
            raise ValueError("素材地址不能包含用户名或密码")
        return value


class PublishInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    account_ids: Annotated[list[NonEmpty], Field(min_length=1, max_length=100)]
    kind: MediaKind
    material_ids: Annotated[list[NonEmpty], Field(min_length=1, max_length=30)]
    title: Annotated[str, Field(min_length=1, max_length=100)]
    description: Annotated[str, Field(min_length=1, max_length=5000)]
    idempotency_key: Annotated[str, Field(min_length=1, max_length=200)]
    cover_material_id: str | None = None

    @field_validator("title", "description", "idempotency_key")
    @classmethod
    def not_blank(cls, value):
        if not value.strip():
            raise ValueError("参数不能为空白")
        return value

    @field_validator("account_ids", "material_ids")
    @classmethod
    def no_duplicates(cls, value):
        if len(set(value)) != len(value):
            raise ValueError("不能重复指定同一账号或素材")
        return value
