"""Management HTTP adapter; business decisions stay in Application/IdentityService."""

import base64
import hmac
import io
import time
from collections import defaultdict, deque
from pathlib import Path
from typing import Annotated, Literal
from urllib.parse import urlsplit

import qrcode
from fastapi import Depends, FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import FileResponse, JSONResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, ConfigDict, Field, SecretStr

from .errors import DomainError
from .identity import principal_scope
from .interaction_web import register_interaction_routes
from .models import MaterialInput, Platform, PublishInput

COOKIE = "creatorbridge_session"
STATIC = Path(__file__).parent / "static"


class Input(BaseModel):
    model_config = ConfigDict(extra="forbid")


class LoginInput(Input):
    username: Annotated[str, Field(min_length=1, max_length=64)]
    password: SecretStr = Field(min_length=1, max_length=1024)


class UserInput(LoginInput):
    role: Literal["user", "admin"] = "user"


class ActiveInput(Input):
    active: bool = Field(strict=True)


class KeyInput(Input):
    name: Annotated[str, Field(min_length=1, max_length=100)]


class PasswordInput(Input):
    current_password: SecretStr = Field(min_length=1, max_length=1024)
    new_password: SecretStr = Field(min_length=12, max_length=1024)


class PlatformInput(Input):
    platform: Platform


class BindInput(PlatformInput):
    cookie: SecretStr = Field(min_length=1, max_length=65536)


class CodeInput(Input):
    code: Annotated[str, Field(pattern=r"^\d{6}$")]


def public_error(error: DomainError):
    if error.code in {"unauthorized", "user_inactive", "session_expired"}:
        status = 401
    elif error.code in {"forbidden", "csrf_failed"}:
        status = 403
    elif error.code == "not_found":
        status = 404
    elif error.code in {
        "username_taken",
        "username_exists",
        "idempotency_conflict",
        "already_initialized",
        "already_bootstrapped",
    }:
        status = 409
    elif error.code == "rate_limited":
        status = 429
    else:
        status = 400
    return JSONResponse({"error": {"code": error.code, "message": error.message}}, status_code=status)


def same_origin(request: Request):
    origins = request.headers.getlist("origin")
    if not origins:
        if request.headers.get("sec-fetch-site") == "cross-site":
            raise DomainError("csrf_failed", "请从本站页面提交操作")
        return
    if len(origins) != 1:
        raise DomainError("csrf_failed", "来源验证失败")
    origin, target = urlsplit(origins[0]), urlsplit(str(request.base_url))
    if origin.scheme != target.scheme or origin.netloc != target.netloc or origin.path not in {"", "/"}:
        raise DomainError("csrf_failed", "请从本站页面提交操作")


def qr_image(result):
    """Turn official QR contents into a local image; never fetch a remote QR URL."""
    value = result.get("qrcode")
    if not isinstance(value, str) or not value:
        return result
    if result.get("qrcode_format") == "url":
        if len(value) > 4096:
            raise DomainError("invalid_qrcode", "平台二维码内容过长")
        buffer = io.BytesIO()
        qrcode.make(value).save(buffer, format="PNG")
        image = "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode()
    elif value.startswith("data:image/"):
        image = value
    else:
        image = "data:image/png;base64," + value
    return {**result, "qrcode_image": image}


def create_management_app(server):
    web = FastAPI(title="CreatorBridge", docs_url=None, redoc_url=None, openapi_url=None)
    # Bounded login attempt memory; only network peer address, never untrusted forwarding headers.
    attempts = defaultdict(deque)

    def application():
        return server.application

    @web.exception_handler(DomainError)
    async def domain_error(request, error):
        return public_error(error)

    @web.exception_handler(RequestValidationError)
    async def validation_error(request, error):
        return JSONResponse(
            {"error": {"code": "invalid_parameters", "message": "请检查输入内容"}}, status_code=422
        )

    @web.exception_handler(Exception)
    async def internal_error(request, error):
        return JSONResponse(
            {"error": {"code": "internal_error", "message": "操作失败，请检查服务状态"}}, status_code=500
        )

    async def authenticated(request: Request):
        token = request.cookies.get(COOKIE, "")
        if not token:
            raise DomainError("unauthorized", "请先登录")
        principal, csrf = application().identity.authenticate_session(token)
        if request.method not in {"GET", "HEAD", "OPTIONS"}:
            same_origin(request)
            supplied = request.headers.getlist("x-csrf-token")
            if len(supplied) != 1 or not hmac.compare_digest(supplied[0].encode(), csrf.encode()):
                raise DomainError("csrf_failed", "页面会话验证失败，请刷新后重试")
        request.state.csrf = csrf
        with principal_scope(principal):
            yield principal

    auth = Depends(authenticated)
    register_interaction_routes(web, application, auth)

    @web.get("/")
    async def home():
        return FileResponse(STATIC / "index.html")

    @web.post("/api/auth/login")
    async def login(body: LoginInput, request: Request):
        same_origin(request)
        peer = request.client.host if request.client else "unknown"
        now = time.monotonic()
        recent = attempts[peer]
        while recent and recent[0] < now - 60:
            recent.popleft()
        if len(recent) >= 10:
            raise DomainError("rate_limited", "登录尝试过多，请稍后重试")
        recent.append(now)
        if len(attempts) > 4096:
            for key in list(attempts):
                if not attempts[key] or attempts[key][-1] < now - 60:
                    del attempts[key]
            while len(attempts) > 4096:
                del attempts[next(iter(attempts))]
        principal = application().identity.authenticate_password(
            body.username, body.password.get_secret_value()
        )
        session = application().identity.create_session(principal)
        with principal_scope(principal):
            user = application().identity.current_user()
        response = JSONResponse({"user": user, "csrf_token": session["csrf_token"]})
        response.set_cookie(
            COOKIE,
            session["token"],
            max_age=43200,
            httponly=True,
            secure=request.url.scheme == "https",
            samesite="strict",
            path="/",
        )
        return response

    @web.get("/api/auth/me")
    async def me(request: Request, principal=auth):
        return {"user": application().identity.current_user(), "csrf_token": request.state.csrf}

    @web.post("/api/auth/logout")
    async def logout(request: Request, principal=auth):
        application().identity.revoke_session(request.cookies[COOKIE])
        response = JSONResponse({"ok": True})
        response.delete_cookie(COOKIE, path="/")
        return response

    @web.post("/api/auth/password")
    async def change_password(body: PasswordInput, principal=auth):
        application().identity.change_password(
            body.current_password.get_secret_value(), body.new_password.get_secret_value()
        )
        response = JSONResponse({"ok": True})
        response.delete_cookie(COOKIE, path="/")
        return response

    @web.get("/api/accounts")
    async def accounts(principal=auth):
        return {"accounts": application().list_accounts()}

    @web.post("/api/accounts/bind")
    async def bind(body: BindInput, principal=auth):
        return await application().bind_account(body.platform, body.cookie.get_secret_value())

    @web.post("/api/accounts/{account_id}/refresh")
    async def refresh(account_id: str, principal=auth):
        return await application().refresh_account(account_id)

    @web.post("/api/logins")
    async def login_start(body: PlatformInput, principal=auth):
        return qr_image(await application().login_start(body.platform))

    @web.post("/api/logins/{login_id}/poll")
    async def login_poll(login_id: str, principal=auth):
        return qr_image(await application().login_poll(login_id))

    @web.post("/api/logins/{login_id}/send-code")
    async def send_code(login_id: str, principal=auth):
        return qr_image(await application().login_send_code(login_id))

    @web.post("/api/logins/{login_id}/verify-code")
    async def verify_code(login_id: str, body: CodeInput, principal=auth):
        return qr_image(await application().login_verify_code(login_id, body.code))

    @web.get("/api/materials")
    async def materials(principal=auth):
        return {"materials": application().list_materials()}

    @web.post("/api/materials")
    async def material(body: MaterialInput, principal=auth):
        return application().register_material(body.name, str(body.url), body.kind)

    @web.get("/api/tasks")
    async def tasks(principal=auth):
        return {"tasks": application().list_tasks()}

    @web.post("/api/tasks")
    async def publish(body: PublishInput, principal=auth):
        return application().publish_content(body)

    @web.get("/api/tasks/{task_id}")
    async def task(task_id: str, principal=auth):
        return application().get_task(task_id)

    @web.get("/api/keys")
    async def keys(principal=auth):
        return {"keys": application().identity.list_keys()}

    @web.post("/api/keys")
    async def key(body: KeyInput, principal=auth):
        return application().identity.create_key(body.name)

    @web.delete("/api/keys/{key_id}")
    async def revoke_key(key_id: str, principal=auth):
        application().identity.revoke_key(key_id)
        return {"ok": True}

    @web.get("/api/users")
    async def users(principal=auth):
        return {"users": application().identity.list_users()}

    @web.post("/api/users")
    async def create_user(body: UserInput, principal=auth):
        return application().identity.create_user(body.username, body.password.get_secret_value(), body.role)

    @web.patch("/api/users/{user_id}")
    async def active(user_id: str, body: ActiveInput, principal=auth):
        return application().identity.set_user_active(user_id, body.active)

    web.mount("/static", StaticFiles(directory=STATIC, check_dir=False), name="static")
    return web


class WebSecurity:
    """Same-host management pages, bounded bodies and safe default response headers."""

    def __init__(self, app):
        self.app = app

    async def __call__(self, scope, receive, send):
        if scope["type"] != "http":
            return await self.app(scope, receive, send)

        async def secured(message):
            if message["type"] == "http.response.start":
                headers = list(message.get("headers", []))
                headers.extend(
                    [
                        (b"cache-control", b"no-store"),
                        (b"x-content-type-options", b"nosniff"),
                        (b"referrer-policy", b"no-referrer"),
                        (
                            b"content-security-policy",
                            b"default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: https: http:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'",
                        ),
                    ]
                )
                message = {**message, "headers": headers}
            await send(message)

        await self.app(scope, receive, secured)
