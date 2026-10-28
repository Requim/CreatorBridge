"""Validate untrusted protocol input before SDK diagnostics can see credentials."""

import json
import sys
from contextlib import asynccontextmanager
from io import TextIOWrapper

import anyio
import mcp.types as types
from mcp.server.transport_security import (
    DEFAULT_MAX_REQUEST_BODY_SIZE,
    RequestBodyLimitMiddleware,
    TransportSecurityMiddleware,
)
from mcp.shared.message import SessionMessage
from pydantic import ValidationError
from starlette.requests import Request
from starlette.responses import JSONResponse, Response


def protocol_error(code, message, request_id=None):
    return {"jsonrpc": "2.0", "id": request_id, "error": {"code": code, "message": message}}


def validate_message(raw):
    """Return (message, safe error); never stringify a parser/validation exception.

    Validate both layers using the same serialization as SDK BaseSession. This
    service does not solicit client responses (sampling/elicitation/roots), so
    unsolicited results/errors must not reach the SDK's unknown-response logger.
    Invalid notifications are dropped without a JSON-RPC response.
    """
    try:
        value = json.loads(raw)
    except (ValueError, UnicodeError):
        return None, protocol_error(types.PARSE_ERROR, "Parse error")
    try:
        message = types.JSONRPCMessage.model_validate(value)
    except ValidationError:
        return None, protocol_error(types.INVALID_REQUEST, "Invalid request")
    root = message.root
    if isinstance(root, types.JSONRPCRequest | types.JSONRPCNotification):
        model = types.ClientRequest if isinstance(root, types.JSONRPCRequest) else types.ClientNotification
        try:
            model.model_validate(root.model_dump(by_alias=True, mode="json", exclude_none=True))
        except ValidationError:
            if isinstance(root, types.JSONRPCNotification):
                return None, None
            return None, protocol_error(types.INVALID_PARAMS, "Invalid request parameters", root.id)
        return message, None
    return None, protocol_error(types.INVALID_REQUEST, "Unsolicited client response")


def safe_notification(message):
    """Forward only notification data this service consumes, without diagnostics-only extras."""
    root = message.root
    if root.method == "notifications/initialized":
        return types.JSONRPCMessage(types.JSONRPCNotification(jsonrpc="2.0", method=root.method))
    if root.method == "notifications/cancelled":
        return types.JSONRPCMessage(
            types.JSONRPCNotification(
                jsonrpc="2.0", method=root.method, params={"requestId": root.params["requestId"]}
            )
        )
    # No roots, client-progress or task-status consumers are registered. Passing
    # their arbitrary params to lowlevel's DEBUG message logger exposes secrets.
    return None


class StdioHandshake:
    """Keep lifecycle-invalid messages out of SDK runtime validation/logging."""

    def __init__(self):
        self.phase = "new"
        self.initialize_id = None

    def accept(self, message):
        root = message.root
        if isinstance(root, types.JSONRPCRequest):
            if root.method == "ping":
                return types.JSONRPCMessage(
                    types.JSONRPCRequest(jsonrpc="2.0", id=root.id, method="ping")
                ), None
            if root.method == "initialize" and self.phase == "new":
                self.phase, self.initialize_id = "initializing", root.id
                return message, None
            if root.method == "initialize":
                return None, protocol_error(types.INVALID_REQUEST, "Initialization already started", root.id)
            if self.phase == "ready":
                return message, None
            return None, protocol_error(types.INVALID_REQUEST, "Server not initialized", root.id)
        if root.method == "notifications/initialized":
            if self.phase != "awaiting_initialized":
                return None, None
            self.phase = "ready"
            return safe_notification(message), None
        return (safe_notification(message), None) if self.phase == "ready" else (None, None)

    def response(self, message):
        root = message.root
        if self.phase != "initializing" or root.id != self.initialize_id:
            return
        if isinstance(root, types.JSONRPCResponse):
            try:
                types.InitializeResult.model_validate(root.result)
            except ValidationError:
                # A concurrent ping may use the same ID; it is not an init reply.
                return
            self.phase = "awaiting_initialized"
        elif isinstance(root, types.JSONRPCError):
            self.phase, self.initialize_id = "new", None


class ProtocolHTTP:
    def __init__(self, app, security_settings):
        self.app = app
        self.security = TransportSecurityMiddleware(security_settings)

    async def __call__(self, scope, receive, send):
        if scope["type"] != "http" or scope["method"] != "POST":
            return await self.app(scope, receive, send)
        request = Request(scope, receive)
        rejected = await self.security.validate_request(request, is_post=True)
        if rejected is not None:
            return await rejected(scope, receive, send)
        message, error = validate_message(await request.body())
        if message is not None and isinstance(message.root, types.JSONRPCNotification):
            # Each stateless HTTP request owns an already-initialized SDK session;
            # a shared stdio-style handshake would incorrectly couple clients.
            message = safe_notification(message)
        if message is None:
            response = JSONResponse(error, status_code=400) if error else Response(status_code=202)
            return await response(scope, receive, send)

        # Replay only the validated envelope. The concrete model was checked with
        # exactly the SDK's dump options, before it can log a ValidationError.
        body = message.model_dump_json(by_alias=True, exclude_none=True).encode()
        delivered = False

        async def replay():
            nonlocal delivered
            if not delivered:
                delivered = True
                return {"type": "http.request", "body": body, "more_body": False}
            return await receive()

        await self.app(scope, replay, send)


def protect_http(app, security_settings):
    # Keep the official body-size limit outside our reader as well as SDK's.
    return RequestBodyLimitMiddleware(ProtocolHTTP(app, security_settings), DEFAULT_MAX_REQUEST_BODY_SIZE)


@asynccontextmanager
async def safe_stdio_server(stdin=None, stdout=None):
    """Controlled framing; only valid SessionMessages enter the official server."""
    if stdin is None:
        stdin = anyio.wrap_file(TextIOWrapper(sys.stdin.buffer, encoding="utf-8", errors="replace"))
    if stdout is None:
        stdout = anyio.wrap_file(TextIOWrapper(sys.stdout.buffer, encoding="utf-8"))
    incoming, read_stream = anyio.create_memory_object_stream(0)
    write_stream, outgoing = anyio.create_memory_object_stream(0)
    handshake = StdioHandshake()

    async def read_stdin():
        try:
            async with incoming:
                async for line in stdin:
                    message, error = validate_message(line)
                    if message is not None:
                        message, error = handshake.accept(message)
                    if error is not None:
                        await write_stream.send(error)
                    elif message is not None:
                        await incoming.send(SessionMessage(message))
        except (anyio.ClosedResourceError, anyio.BrokenResourceError):
            pass

    async def write_stdout():
        try:
            async with outgoing:
                async for item in outgoing:
                    if not isinstance(item, dict) and isinstance(
                        item.message.root, types.JSONRPCResponse | types.JSONRPCError
                    ):
                        # Observe only trusted SDK output, before committing the
                        # reply to stdout; a following initialized notification
                        # can now be admitted without racing SDK initialization.
                        handshake.response(item.message)
                    output = (
                        json.dumps(item, separators=(",", ":"))
                        if isinstance(item, dict)
                        else item.message.model_dump_json(by_alias=True, exclude_none=True)
                    )
                    await stdout.write(output + "\n")
                    await stdout.flush()
        except (anyio.ClosedResourceError, anyio.BrokenResourceError):
            pass

    async with anyio.create_task_group() as group:
        group.start_soon(read_stdin)
        group.start_soon(write_stdout)
        yield read_stream, write_stream
