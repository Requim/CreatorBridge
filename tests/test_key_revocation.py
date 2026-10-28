import asyncio
import json
import threading
from urllib.parse import urlsplit

from creatorbridge.identity import principal_scope
from creatorbridge.server import create_http_app, create_server
from test_mcp import running_http
from test_web import application_for


async def test_key_revoked_while_body_is_pending_cannot_dispatch_tool(settings, creator_fixture):
    app = application_for(settings, creator_fixture)
    admin = app.identity.bootstrap("admin", "AdminPassword-1234")
    with principal_scope(admin):
        key = app.identity.create_key("delayed request")
        material = app.register_material("private", "https://media.example/private.jpg", "image")
    authenticated = threading.Event()
    original = app.identity.authenticate_api_key

    def observed(token):
        result = original(token)
        authenticated.set()
        return result

    app.identity.authenticate_api_key = observed
    async with running_http(create_http_app(create_server(settings, app), settings)) as url:
        address = urlsplit(url)
        reader, writer = await asyncio.open_connection(address.hostname, address.port)
        try:
            body = json.dumps(
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call",
                    "params": {"name": "list_materials", "arguments": {}},
                }
            ).encode()
            headers = f"POST /mcp HTTP/1.1\r\nHost: {address.netloc}\r\nAuthorization: Bearer {key['token']}\r\nContent-Type: application/json\r\nAccept: application/json, text/event-stream\r\nContent-Length: {len(body)}\r\nConnection: close\r\n\r\n"
            writer.write(headers.encode())
            await writer.drain()
            assert await asyncio.to_thread(authenticated.wait, 3)
            with principal_scope(admin):
                app.identity.revoke_key(key["id"])
            writer.write(body)
            await writer.drain()
            response = await asyncio.wait_for(reader.read(), 5)
            assert material["id"].encode() not in response
            assert b'"isError":true' in response or b"401 Unauthorized" in response
        finally:
            writer.close()
            await writer.wait_closed()
