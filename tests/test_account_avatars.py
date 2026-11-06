import sqlite3

import httpx
import pytest
from cryptography.fernet import Fernet

from creatorbridge.platforms import CreatorClients
from creatorbridge.storage import Store


@pytest.mark.parametrize(
    "platform,fields,expected",
    [
        (
            "douyin",
            {"avatar_medium": {"url_list": ["https://avatars.test/dy.jpg"]}},
            "https://avatars.test/dy.jpg",
        ),
        (
            "douyin",
            {"avatar_larger": {"url_list": ["", "https://avatars.test/large.jpg"]}},
            "https://avatars.test/large.jpg",
        ),
        (
            "douyin",
            {"avatar_thumb": {"url_list": ["https://avatars.test/thumb.jpg"]}},
            "https://avatars.test/thumb.jpg",
        ),
        (
            "xhs",
            {"imageb": "https://avatars.test/xhs.jpg", "images": "https://avatars.test/small.jpg"},
            "https://avatars.test/xhs.jpg",
        ),
        ("xhs", {"images": "http://avatars.test/small.jpg"}, "http://avatars.test/small.jpg"),
        ("xhs", {"imageb": "javascript:alert(1)"}, None),
        ("douyin", {"avatar_medium": {"url_list": ["https://user:secret@avatars.test/a"]}}, None),
        ("douyin", {"avatar_medium": {"url_list": "https://avatars.test/a"}}, None),
        ("douyin", {}, None),
    ],
)
async def test_account_profile_extracts_usable_platform_avatar(settings, platform, fields, expected):
    user = {"uid": "creator", "nickname": "Creator", **fields}
    payload = (
        {"status_code": 0, "user": user}
        if platform == "douyin"
        else {"code": 0, "data": {"guest": False, **user}}
    )
    async with httpx.AsyncClient(
        transport=httpx.MockTransport(
            lambda request: httpx.Response(200, json={"code": 200, "data": payload})
        )
    ) as http:
        profile = await CreatorClients(settings, http=http).account_info(platform, {"cookie": "secret"})
    assert profile["avatar_url"] == expected


def test_existing_database_upgrades_and_keeps_avatar_on_reopen(tmp_path):
    path, key = tmp_path / "accounts.sqlite3", Fernet.generate_key().decode()
    store = Store(path, key)
    account = store.save_account("xhs", "creator", "Creator", {"cookie": "secret"})
    store.close()
    with sqlite3.connect(path) as db:
        if "avatar_url" in {row[1] for row in db.execute("PRAGMA table_info(accounts)")}:
            db.execute("ALTER TABLE accounts DROP COLUMN avatar_url")
    store = Store(path, key)
    try:
        assert store.get_account(account["id"])["avatar_url"] is None
        updated = store.save_account(
            "xhs", "creator", "Creator", {"cookie": "secret"}, avatar_url="https://avatars.test/a.jpg"
        )
        assert updated["id"] == account["id"]
    finally:
        store.close()
    store = Store(path, key)
    try:
        assert store.list_accounts()[0]["avatar_url"] == "https://avatars.test/a.jpg"
        assert store.account_credentials(account["id"]) == {"cookie": "secret"}
    finally:
        store.close()


@pytest.mark.parametrize("platform", ["douyin", "xhs"])
async def test_binding_refresh_and_qr_confirmation_save_current_avatar(settings, platform):
    from creatorbridge.service import Application

    avatar = "https://avatars.test/first.jpg"

    def upstream(request):
        user = {
            "uid": "creator",
            "nickname": "Creator",
            "avatar_medium": {"url_list": [avatar]},
            "imageb": avatar,
        }
        payload = (
            {"status_code": 0, "user": user}
            if platform == "douyin"
            else {"code": 0, "data": {"guest": False, **user}}
        )
        return httpx.Response(200, json={"code": 200, "data": payload})

    async with httpx.AsyncClient(transport=httpx.MockTransport(upstream)) as http:
        app = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        try:
            account = await app.bind_account(platform, "secret")
            assert account["avatar_url"] == "https://avatars.test/first.jpg"
            avatar = "https://avatars.test/updated.jpg"
            refreshed = await app.refresh_account(account["id"])
            assert refreshed["id"] == account["id"]
            assert refreshed["avatar_url"] == "https://avatars.test/updated.jpg"
            login = app.store.create_login(platform, {})
            avatar = "https://avatars.test/login.jpg"
            confirmed = await app.logins._confirm_account(
                login["id"], {"confirmed_credentials": {"cookie": "secret"}}
            )
            assert confirmed["account"]["avatar_url"] == "https://avatars.test/login.jpg"
        finally:
            await app.aclose()
