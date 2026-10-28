import httpx
import pytest

from creatorbridge.platforms import CreatorClients
from creatorbridge.server import create_http_app, create_server
from creatorbridge.service import Application
from creatorbridge.storage import Store
from test_mcp import running_http


def application_for(settings, creator_fixture):
    return Application(
        settings,
        Store(settings.database, settings.secret_key.get_secret_value()),
        CreatorClients(settings, http=httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture))),
    )


async def test_management_login_page_is_public_and_has_no_external_assets(settings, creator_fixture):
    application = application_for(settings, creator_fixture)
    async with running_http(create_http_app(create_server(settings, application), settings)) as url:
        async with httpx.AsyncClient(base_url=url.removesuffix("/mcp"), trust_env=False) as client:
            page = await client.get("/")
            assert page.status_code == 200
            assert "CreatorBridge" in page.text
            assert "https://cdn." not in page.text
            assert "script-src 'self'" in page.headers["content-security-policy"]
            assert (await client.get("/api/accounts")).status_code == 401


async def test_web_sessions_csrf_admin_and_shared_data_isolation(settings, creator_fixture):
    application = application_for(settings, creator_fixture)
    identity = application.identity
    admin = identity.bootstrap("admin", "AdminPassword-1234")
    from creatorbridge.identity import principal_scope

    with principal_scope(admin):
        user = identity.create_user("alice", "AlicePassword-1234")
        own = application.register_material("admin only", "https://media.example/admin.jpg", "image")
    async with running_http(create_http_app(create_server(settings, application), settings)) as url:
        base = url.removesuffix("/mcp")
        async with httpx.AsyncClient(base_url=base, trust_env=False) as client:
            # Login is protected against cross-site request forgery too.
            rejected = await client.post(
                "/api/auth/login",
                json={"username": "admin", "password": "AdminPassword-1234"},
                headers={"Origin": "https://evil.example"},
            )
            assert rejected.status_code == 403
            invalid = await client.post(
                "/api/auth/login", json={"username": "admin", "password": {"secret": "do-not-echo"}}
            )
            assert "do-not-echo" not in invalid.text
            response = await client.post(
                "/api/auth/login", json={"username": "alice", "password": "AlicePassword-1234"}
            )
            assert response.status_code == 200, response.text
            assert "HttpOnly" in response.headers["set-cookie"]
            csrf = response.json()["csrf_token"]
            assert response.json()["user"]["id"] == user["id"]
            headers = {"X-CSRF-Token": csrf}
            assert (await client.get("/api/materials")).json() == {"materials": []}
            assert (await client.get("/api/users")).status_code == 403
            assert (
                await client.post(
                    "/api/materials",
                    json={"name": "x", "url": "https://media.example/x.jpg", "kind": "image"},
                )
            ).status_code == 403
            material = await client.post(
                "/api/materials",
                json={"name": "mine", "url": "https://media.example/a.jpg", "kind": "image"},
                headers=headers,
            )
            assert material.status_code == 200
            assert [m["name"] for m in (await client.get("/api/materials")).json()["materials"]] == ["mine"]
            # A browser session never grants MCP access; AI clients use separate keys.
            assert (await client.post("/mcp", json={})).status_code == 401
            key = (await client.post("/api/keys", json={"name": "AI"}, headers=headers)).json()
            assert key["token"] not in (await client.get("/api/keys")).text
            assert (await client.delete("/api/keys/" + key["id"], headers=headers)).status_code == 200
            assert (await client.post("/api/auth/logout", headers=headers)).status_code == 200
            assert (await client.get("/api/materials")).status_code == 401
        with principal_scope(admin):
            assert [m["id"] for m in application.list_materials()] == [own["id"]]


@pytest.mark.parametrize("route", ["/api/accounts", "/api/tasks", "/api/keys"])
async def test_management_no_cookie_no_access(settings, creator_fixture, route):
    app = application_for(settings, creator_fixture)
    async with running_http(create_http_app(create_server(settings, app), settings)) as url:
        async with httpx.AsyncClient(trust_env=False) as client:
            assert (await client.get(url.removesuffix("/mcp") + route)).status_code == 401
