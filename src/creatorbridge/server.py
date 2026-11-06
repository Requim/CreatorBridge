"""MCP transport adapters. Domain services never depend on this module."""

import hmac
from contextlib import asynccontextmanager
from typing import Annotated, Any

from mcp.server.fastmcp import FastMCP
from mcp.server.fastmcp.exceptions import ToolError
from mcp.server.transport_security import TransportSecuritySettings
from mcp.types import CallToolResult, TextContent, ToolAnnotations
from pydantic import Field, ValidationError

from .config import Settings
from .errors import DomainError
from .identity import principal_scope
from .interaction_tools import register_interaction_tools
from .models import MediaKind, Platform, PublishInput
from .protocol import protect_http, safe_stdio_server
from .service import Application

Identifier = Annotated[str, Field(min_length=1, max_length=200)]
Cookie = Annotated[str, Field(min_length=1, max_length=65536)]


def error_result(code: str, message: str, uncertain: bool = False):
    return CallToolResult(
        isError=True,
        content=[TextContent(type="text", text=message)],
        structuredContent={"error": {"code": code, "message": message, "uncertain": uncertain}},
    )


class SafeFastMCP(FastMCP):
    async def run_stdio_async(self):
        async with safe_stdio_server() as (read_stream, write_stream):
            await self._mcp_server.run(
                read_stream, write_stream, self._mcp_server.create_initialization_options()
            )

    async def call_tool(self, name, arguments):
        try:
            try:
                request = self.get_context().request_context.request
            except ValueError:
                request = None
            if request is not None:
                # Authentication at header receipt is insufficient: body upload may
                # be delayed until after the key is revoked or password is changed.
                principal = self.http_authenticator.authenticate(request.scope)
            elif getattr(self, "http_managed", False):
                raise DomainError("unauthorized", "请求缺少用户身份")
            else:
                principal = (
                    self.application.store.get_user_principal(self.stdio_user_id)
                    if self.stdio_user_id
                    else self.application.identity.legacy_operator()
                )
            with principal_scope(principal):
                return await super().call_tool(name, arguments)
        except DomainError as error:
            return error_result(error.code, error.message, error.uncertain)
        except ToolError as error:
            cause = error.__cause__
            if isinstance(cause, DomainError):
                return error_result(cause.code, cause.message, cause.uncertain)
            if isinstance(cause, ValidationError):
                # Pydantic's default message includes input values, possibly credentials.
                return error_result("invalid_parameters", "参数不符合工具模型，请检查工具 schema")
            if cause is None:
                return error_result("unknown_tool", "工具不存在")
            return error_result("internal_error", "工具执行异常，请检查服务状态")


def create_server(settings: Settings, application: Application | None = None) -> FastMCP:
    @asynccontextmanager
    async def lifespan(server):
        if getattr(server, "http_managed", False):
            yield {"application": server.application}
            return
        app = application or Application.build(settings)
        try:
            await app.start()
            server.application = app
            yield {"application": app}
        finally:
            await app.aclose()

    server = SafeFastMCP(
        "CreatorBridge",
        instructions="统一管理抖音和小红书创作者账号、素材及发布任务。发布会产生真实外部副作用；unknown 结果应人工核对，不能更换幂等键盲目重试。两平台支持扫码，小红书额外 App 扫码验证由用户完成。",
        host=settings.host,
        port=settings.port,
        lifespan=lifespan,
        json_response=True,
        stateless_http=True,
        transport_security=TransportSecuritySettings(
            allowed_hosts=settings.allowed_hosts,
            allowed_origins=settings.allowed_origins,
        ),
    )
    server.application_factory = lambda: application or Application.build(settings)
    server.stdio_user_id = settings.stdio_user_id

    def app() -> Application:
        return server.application

    read = ToolAnnotations(readOnlyHint=True, destructiveHint=False, idempotentHint=True, openWorldHint=False)
    query = ToolAnnotations(readOnlyHint=True, destructiveHint=False, idempotentHint=True, openWorldHint=True)
    write = ToolAnnotations(
        readOnlyHint=False, destructiveHint=False, idempotentHint=True, openWorldHint=True
    )
    side_effect = ToolAnnotations(
        readOnlyHint=False, destructiveHint=True, idempotentHint=False, openWorldHint=True
    )

    @server.tool(annotations=read)
    def platform_capabilities() -> dict[str, Any]:
        """查看平台实际支持的能力与限制；不访问外部平台。"""
        return {
            "platforms": {
                "douyin": {
                    "cookie_bind": True,
                    "qr_login": True,
                    "sms_mfa": True,
                    "image_publish": True,
                    "video_publish": True,
                    "video_cover_required": True,
                    "comments_read": True,
                    "comments_reply": True,
                    "messages_read": True,
                    "messages_reply": True,
                    "messages_existing_single_chat_only": True,
                    "messages_security_credentials_required": True,
                },
                "xhs": {
                    "cookie_bind": True,
                    "qr_login": True,
                    "qr_secondary_verification": True,
                    "sms_mfa": False,
                    "image_publish": True,
                    "video_publish": True,
                    "account_schema_live_verified": True,
                    "comments_read": True,
                    "comments_reply": True,
                    "messages_read": True,
                    "messages_reply": True,
                    "messages_existing_single_chat_only": True,
                    "platform_verification_may_be_required": True,
                },
            }
        }

    @server.tool(annotations=write)
    async def bind_account(platform: Platform, cookie: Cookie) -> dict[str, Any]:
        """使用有效 Cookie 查询真实账号并加密保存。响应不会包含 Cookie。"""
        return await app().bind_account(platform, cookie)

    @server.tool(annotations=read)
    def list_accounts() -> dict[str, Any]:
        """列出当前用户已绑定账号及登录状态，不返回凭证。"""
        return {"accounts": app().list_accounts()}

    @server.tool(annotations=write)
    async def refresh_account(account_id: Identifier) -> dict[str, Any]:
        """重新查询平台账号；失效的账号会标记为需要登录。"""
        return await app().refresh_account(account_id)

    @server.tool(annotations=side_effect)
    async def login_start(platform: Platform = "douyin") -> dict[str, Any]:
        """创建平台扫码登录会话；小红书返回二维码 URL，抖音返回图像数据。"""
        return await app().login_start(platform)

    @server.tool(annotations=write)
    async def login_poll(login_id: Identifier) -> dict[str, Any]:
        """轮询平台登录；仅在确认登录且账号查询成功后保存账号。"""
        return await app().login_poll(login_id)

    @server.tool(annotations=side_effect)
    async def login_send_code(login_id: Identifier) -> dict[str, Any]:
        """向登录会话绑定手机号发送短信验证码；需要用户明确要求发码。"""
        return await app().login_send_code(login_id)

    @server.tool(annotations=side_effect)
    async def login_verify_code(
        login_id: Identifier, code: Annotated[str, Field(pattern=r"^\d{6}$")]
    ) -> dict[str, Any]:
        """验证用户提供的六位短信码并续登原二维码；验证码不持久化。"""
        return await app().login_verify_code(login_id, code)

    @server.tool(
        annotations=ToolAnnotations(
            readOnlyHint=False, destructiveHint=False, idempotentHint=False, openWorldHint=False
        )
    )
    def register_material(
        name: Annotated[str, Field(min_length=1, max_length=200)], url: str, kind: MediaKind
    ) -> dict[str, Any]:
        """登记平台可下载的 HTTP(S) 素材 URL；不通过 MCP 传输大文件。"""
        return app().register_material(name, url, kind)

    @server.tool(annotations=read)
    def list_materials() -> dict[str, Any]:
        """列出已登记素材。素材只在发布时由平台服务下载。"""
        return {"materials": app().list_materials()}

    @server.tool(annotations=query)
    async def search_topics(
        account_id: Identifier, keyword: Annotated[str, Field(min_length=1, max_length=200)]
    ) -> dict[str, Any]:
        """使用指定账号检索平台话题。"""
        return await app().search_topics(account_id, keyword)

    @server.tool(
        annotations=ToolAnnotations(
            readOnlyHint=False, destructiveHint=True, idempotentHint=True, openWorldHint=True
        )
    )
    def publish_content(request: PublishInput) -> dict[str, Any]:
        """创建并执行真实发布任务。必须已获用户发布授权。相同幂等键与参数复用原任务；结果 unknown 时先在平台核对。"""
        return app().publish_content(request)

    @server.tool(annotations=read)
    def get_task(task_id: Identifier) -> dict[str, Any]:
        """查询批次及各账号发布结果；unknown 绝不自动重试。"""
        return app().get_task(task_id)

    register_interaction_tools(server, app)
    return server


class BearerAuth:
    """Authenticate each MCP request, with no browser-session or shared-user fallback."""

    def __init__(self, app, server, token: str):
        self.app, self.server = app, server
        self.expected = f"Bearer {token}".encode() if token else None
        server.http_authenticator = self

    def authenticate(self, scope):
        values = [v for k, v in scope.get("headers", []) if k.lower() == b"authorization"]
        if len(values) != 1 or not values[0].startswith(b"Bearer ") or len(values[0]) > 512:
            raise DomainError("unauthorized", "请提供有效 MCP API Key")
        try:
            return self.server.application.identity.authenticate_api_key(values[0][7:].decode("ascii"))
        except UnicodeDecodeError:
            raise DomainError("unauthorized", "请提供有效 MCP API Key") from None
        except DomainError:
            if not self.expected or not hmac.compare_digest(values[0], self.expected):
                raise
            return self.server.application.identity.legacy_operator()

    async def __call__(self, scope, receive, send):
        if scope["type"] == "http":
            try:
                principal = self.authenticate(scope)
            except DomainError:
                await send(
                    {
                        "type": "http.response.start",
                        "status": 401,
                        "headers": [
                            (b"content-type", b"application/json"),
                            (b"www-authenticate", b'Bearer realm="creatorbridge"'),
                        ],
                    }
                )
                await send({"type": "http.response.body", "body": b'{"error":"unauthorized"}'})
                return
            scope.setdefault("state", {})["principal"] = principal
        await self.app(scope, receive, send)


def create_http_app(server: FastMCP, settings: Settings):
    token = (
        settings.http_token.get_secret_value()
        if hasattr(settings.http_token, "get_secret_value")
        else settings.http_token
    )
    server.http_managed = True
    http_app = server.streamable_http_app()
    original_lifespan = http_app.router.lifespan_context

    @asynccontextmanager
    async def lifespan(asgi_app):
        application = server.application_factory()
        server.application = application
        try:
            await application.start()
            async with original_lifespan(asgi_app) as state:
                yield state
        finally:
            await application.aclose()

    http_app.router.lifespan_context = lifespan
    from mcp.server.transport_security import RequestBodyLimitMiddleware, TransportSecurityMiddleware
    from starlette.requests import Request

    from .web import WebSecurity, create_management_app

    mcp = BearerAuth(protect_http(http_app, server.settings.transport_security), server, token)
    web = RequestBodyLimitMiddleware(create_management_app(server), 1024 * 1024)
    security = TransportSecurityMiddleware(server.settings.transport_security)

    async def combined(scope, receive, send):
        if scope["type"] != "http":
            return await http_app(scope, receive, send)
        if scope["path"] == "/mcp" or scope["path"].startswith("/mcp/"):
            return await mcp(scope, receive, send)
        rejected = await security.validate_request(Request(scope, receive), is_post=False)
        if rejected is not None:
            return await rejected(scope, receive, send)
        return await web(scope, receive, send)

    return WebSecurity(combined)
