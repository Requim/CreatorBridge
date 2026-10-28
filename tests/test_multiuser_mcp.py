import asyncio

import httpx
from mcp import ClientSession
from mcp.client.streamable_http import streamable_http_client

from creatorbridge.server import create_http_app, create_server
from test_mcp import running_http
from test_web import application_for


async def test_two_official_mcp_clients_are_isolated_and_keys_revoke(settings, creator_fixture):
    from creatorbridge.identity import principal_scope

    app = application_for(settings, creator_fixture)
    admin = app.identity.bootstrap("admin", "AdminPassword-1234")
    with principal_scope(admin):
        alice = app.identity.create_user("alice", "AlicePassword-1234")
        bob = app.identity.create_user("bob", "BobPassword-123456")
    credentials = {}
    resources = {}
    for user in (alice, bob):
        principal = app.store.get_user_principal(user["id"])
        with principal_scope(principal):
            credentials[user["username"]] = app.identity.create_key("test")
            resources[user["username"]] = {
                "account": await app.bind_account("xhs", user["username"] + "-cookie"),
                "material": app.register_material(user["username"], "https://media.example/a.jpg", "image"),
                "login": await app.login_start("douyin"),
            }
    assert resources["alice"]["account"]["id"] != resources["bob"]["account"]["id"]
    legacy_token = settings.http_token.get_secret_value()
    # A valid personal key must work even if an operator also configured it in the old setting.
    from pydantic import SecretStr

    settings.http_token = SecretStr(credentials["alice"]["token"])

    async with running_http(create_http_app(create_server(settings, app), settings)) as url:

        async def client_work(username, foreign):
            key = credentials[username]
            async with httpx.AsyncClient(
                headers={"Authorization": "Bearer " + key["token"]}, trust_env=False
            ) as http:
                async with streamable_http_client(url, http_client=http) as (read, write, _):
                    async with ClientSession(read, write) as session:
                        assert (await session.initialize()).serverInfo.name == "CreatorBridge"
                        for _ in range(5):
                            accounts = await session.call_tool("list_accounts", {})
                            assert [a["id"] for a in accounts.structuredContent["accounts"]] == [
                                resources[username]["account"]["id"]
                            ]
                            materials = await session.call_tool("list_materials", {})
                            assert [m["name"] for m in materials.structuredContent["materials"]] == [username]
                            await asyncio.sleep(0)
                        for tool, args in [
                            ("refresh_account", {"account_id": foreign["account"]["id"]}),
                            ("search_topics", {"account_id": foreign["account"]["id"], "keyword": "test"}),
                            ("login_poll", {"login_id": foreign["login"]["login_id"]}),
                            ("login_send_code", {"login_id": foreign["login"]["login_id"]}),
                            (
                                "login_verify_code",
                                {"login_id": foreign["login"]["login_id"], "code": "123456"},
                            ),
                            (
                                "publish_content",
                                {
                                    "request": {
                                        "account_ids": [foreign["account"]["id"]],
                                        "material_ids": [resources[username]["material"]["id"]],
                                        "kind": "image",
                                        "title": "test",
                                        "description": "test",
                                        "idempotency_key": "foreign-account",
                                    }
                                },
                            ),
                            (
                                "publish_content",
                                {
                                    "request": {
                                        "account_ids": [resources[username]["account"]["id"]],
                                        "material_ids": [foreign["material"]["id"]],
                                        "kind": "image",
                                        "title": "test",
                                        "description": "test",
                                        "idempotency_key": "foreign-material",
                                    }
                                },
                            ),
                        ]:
                            result = await session.call_tool(tool, args)
                            assert result.isError, (tool, result)
                            assert result.structuredContent["error"]["code"] == "not_found", (tool, result)
                        request = {
                            "account_ids": [resources[username]["account"]["id"]],
                            "material_ids": [resources[username]["material"]["id"]],
                            "kind": "image",
                            "title": username,
                            "description": "fixture only",
                            "idempotency_key": "same-key-per-user",
                        }
                        task = await session.call_tool("publish_content", {"request": request})
                        assert not task.isError, task
                        return task.structuredContent

        first, second = await asyncio.gather(
            client_work("alice", resources["bob"]), client_work("bob", resources["alice"])
        )
        assert first["id"] != second["id"]
        # HTTP management and MCP operate on the same scoped application resources.
        async with httpx.AsyncClient(base_url=url.removesuffix("/mcp"), trust_env=False) as web:
            login = await web.post(
                "/api/auth/login", json={"username": "alice", "password": "AlicePassword-1234"}
            )
            csrf = {"X-CSRF-Token": login.json()["csrf_token"]}
            assert (await web.get("/api/tasks/" + second["id"])).status_code == 404
            assert (await web.get("/api/tasks/" + first["id"])).status_code == 200
            assert (
                await web.delete("/api/keys/" + credentials["bob"]["id"], headers=csrf)
            ).status_code == 404
            assert (
                await web.delete("/api/keys/" + credentials["alice"]["id"], headers=csrf)
            ).status_code == 200
        async with httpx.AsyncClient(trust_env=False) as probe:
            assert (
                await probe.post(url, json={}, headers={"Authorization": "Bearer " + legacy_token})
            ).status_code == 401
            assert (
                await probe.post(
                    url,
                    json={},
                    headers={"Authorization": "Bearer " + settings.http_token.get_secret_value()},
                )
            ).status_code == 401
            assert (
                await probe.post(
                    url, json={}, headers={"Authorization": "Bearer " + credentials["alice"]["token"]}
                )
            ).status_code == 401
