import asyncio
import json
import os
import socket
import sys
import threading
from contextlib import asynccontextmanager

import httpx
import pytest
import uvicorn
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client
from mcp.client.streamable_http import streamable_http_client

from creatorbridge.platforms import CreatorClients
from creatorbridge.service import Application
from creatorbridge.storage import Store


@asynccontextmanager
async def running_http(app):
    sock = socket.socket()
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
    server = uvicorn.Server(uvicorn.Config(app, log_level="error", lifespan="on"))
    thread = threading.Thread(target=server.run, kwargs={"sockets": [sock]}, daemon=True)
    thread.start()
    try:
        for _ in range(300):
            if server.started:
                break
            if not thread.is_alive():
                pytest.fail("HTTP server stopped during startup")
            await asyncio.sleep(0.01)
        assert server.started
        yield f"http://127.0.0.1:{port}/mcp"
    finally:
        server.should_exit = True
        await asyncio.to_thread(thread.join, 5)
        sock.close()
        assert not thread.is_alive()


async def test_http_actual_protocol_auth_schema_and_workflow(settings, creator_fixture):
    from creatorbridge.server import create_http_app, create_server

    http = httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture))
    application = Application(
        settings,
        Store(settings.database, settings.secret_key.get_secret_value()),
        CreatorClients(settings, http=http),
    )
    async with running_http(create_http_app(create_server(settings, application), settings)) as url:
        async with httpx.AsyncClient(trust_env=False) as probe:
            assert (await probe.post(url, json={})).status_code == 401
            assert (
                await probe.post(url, json={}, headers={"Authorization": "Bearer wrong"})
            ).status_code == 401
            assert (
                await probe.post(
                    url, json={}, headers={"Authorization": "Bearer test-mcp-token", "Host": "evil.example"}
                )
            ).status_code == 421
            assert (
                await probe.post(
                    url,
                    json={},
                    headers={"Authorization": "Bearer test-mcp-token", "Origin": "https://evil.example"},
                )
            ).status_code == 403
        async with httpx.AsyncClient(
            headers={"Authorization": "Bearer test-mcp-token"}, trust_env=False
        ) as client:
            async with streamable_http_client(url, http_client=client) as (read, write, _):
                async with ClientSession(read, write) as session:
                    assert (await session.initialize()).serverInfo.name == "CreatorBridge"
                    tools = {t.name: t for t in (await session.list_tools()).tools}
                    assert len(tools) == 13
                    assert tools["publish_content"].annotations.destructiveHint is True
                    assert tools["list_accounts"].annotations.readOnlyHint is True
                    assert "request" in tools["publish_content"].inputSchema["properties"]
                    xhs_login = await session.call_tool("login_start", {"platform": "xhs"})
                    assert not xhs_login.isError
                    assert xhs_login.structuredContent["status"] == "pending"
                    invalid = await session.call_tool(
                        "bind_account", {"platform": "bad", "cookie": {"secret": "DO-NOT-ECHO"}}
                    )
                    assert invalid.isError and "DO-NOT-ECHO" not in invalid.model_dump_json()
                    login = (await session.call_tool("login_start", {})).structuredContent
                    creator_fixture.verification = True
                    polled = (
                        await session.call_tool("login_poll", {"login_id": login["login_id"]})
                    ).structuredContent
                    assert polled["status"] == "verification_required"
                    assert not (
                        await session.call_tool("login_send_code", {"login_id": login["login_id"]})
                    ).isError
                    confirmed = await session.call_tool(
                        "login_verify_code", {"login_id": login["login_id"], "code": "123456"}
                    )
                    assert confirmed.structuredContent["status"] == "confirmed"
                    assert "private-cookie" not in confirmed.model_dump_json()
                    bound = await session.call_tool(
                        "bind_account", {"platform": "xhs", "cookie": "PRIVATE-COOKIE"}
                    )
                    assert not bound.isError
                    account = bound.structuredContent
                    assert "PRIVATE-COOKIE" not in bound.model_dump_json()
                    material = (
                        await session.call_tool(
                            "register_material",
                            {"name": "Photo", "url": "https://media.example/photo.jpg", "kind": "image"},
                        )
                    ).structuredContent
                    payload = {
                        "account_ids": [account["id"]],
                        "kind": "image",
                        "material_ids": [material["id"]],
                        "title": "Test",
                        "description": "Keep spaces here",
                        "idempotency_key": "mcp-1",
                    }
                    first = (
                        await session.call_tool("publish_content", {"request": payload})
                    ).structuredContent
                    repeated = (
                        await session.call_tool("publish_content", {"request": payload})
                    ).structuredContent
                    assert first["id"] == repeated["id"]
                    for _ in range(100):
                        task = (
                            await session.call_tool("get_task", {"task_id": first["id"]})
                        ).structuredContent
                        if task["status"] == "succeeded":
                            break
                        await asyncio.sleep(0.01)
                    assert task["status"] == "succeeded"
                    assert task["jobs"][0]["result"] == {
                        "platform": "xhs",
                        "accepted": True,
                        "content_id": "xhs-note",
                    }
                    assert "PRIVATE-COOKIE" not in json.dumps(task)
    await http.aclose()
    assert application._closed


async def test_stdio_official_client_initialization_and_persistent_tools(settings):
    env = dict(
        os.environ,
        FUX_SECRET_KEY=settings.secret_key.get_secret_value(),
        FUX_DATABASE=str(settings.database),
        PYTHONPATH=os.path.abspath("src"),
    )
    params = StdioServerParameters(command=sys.executable, args=["-m", "creatorbridge", "stdio"], env=env)
    async with stdio_client(params) as (read, write):
        async with ClientSession(read, write) as session:
            await session.initialize()
            capabilities = await session.call_tool("platform_capabilities", {})
            assert not capabilities.isError
            assert capabilities.structuredContent["platforms"]["xhs"]["qr_login"] is True
            result = await session.call_tool("list_accounts", {})
            assert result.structuredContent == {"accounts": []}
            material = await session.call_tool(
                "register_material",
                {"name": "Video", "url": "https://media.example/video.mp4", "kind": "video"},
            )
            assert not material.isError


def test_http_accepts_personal_keys_without_global_token(settings):
    from creatorbridge.server import create_http_app, create_server

    settings.http_token = ""
    assert create_http_app(create_server(settings), settings) is not None


async def test_initialized_stdio_requires_explicit_operator_identity(settings):
    from creatorbridge.identity import IdentityService

    store = Store(settings.database, settings.secret_key.get_secret_value())
    IdentityService(store).bootstrap("admin", "AdminPassword-1234")
    store.close()
    for selected, expected_error in [("", True), ("local", False)]:
        env = dict(
            os.environ,
            CREATORBRIDGE_SECRET_KEY=settings.secret_key.get_secret_value(),
            CREATORBRIDGE_DATABASE=str(settings.database),
            CREATORBRIDGE_STDIO_USER_ID=selected,
            PYTHONPATH=os.path.abspath("src"),
        )
        params = StdioServerParameters(command=sys.executable, args=["-m", "creatorbridge", "stdio"], env=env)
        async with stdio_client(params) as (read, write):
            async with ClientSession(read, write) as session:
                await session.initialize()
                result = await session.call_tool("list_accounts", {})
                assert result.isError is expected_error
                if expected_error:
                    assert result.structuredContent["error"]["code"] == "unauthorized"
                else:
                    assert result.structuredContent == {"accounts": []}
