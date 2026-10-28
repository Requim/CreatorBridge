import json

import httpx
import pytest


@pytest.mark.anyio
async def test_xhs_qr_login_is_encrypted_and_binds_only_after_profile(settings):
    from creatorbridge.service import Application
    from creatorbridge.platforms import CreatorClients
    from creatorbridge.storage import Store
    from creatorbridge.errors import PlatformError

    mode = {"status": "new", "profile_fail": True}
    calls = []

    def remote(request):
        calls.append((request.url.path, json.loads(request.content)))
        if request.url.path.endswith("/login_qr_code"):
            data = {
                "qr_id": "private-id",
                "code": "private-code",
                "url": "https://www.xiaohongshu.com/scan?qr=public",
                "cookie": "a1=private-anonymous",
            }
        elif request.url.path.endswith("/captcha_init"):
            data = {
                "rid": "private-rid",
                "qrcode_url": "https://www.xiaohongshu.com/web-login/qrcode-transfer?rid=public",
            }
        elif request.url.path.endswith("/query_captcha"):
            data = {"status": 4}
        elif request.url.path.endswith("/check_login"):
            data = {
                "status": mode["status"],
                "cookie": "a1=private-anonymous; web_session=private-session"
                if mode["status"] == "confirmed"
                else "a1=private-anonymous",
            }
            if mode["status"] == "verification_required":
                data["verification"] = {
                    "verify_biz": "471",
                    "verify_type": "124",
                    "verify_uuid": "private-verification",
                }
        else:
            if mode["profile_fail"]:
                return httpx.Response(502)
            data = {"guest": False, "user_id": "user", "nickname": "Test Creator"}
        return httpx.Response(200, json={"code": 200, "data": {"code": 0, "success": True, "data": data}})

    async with httpx.AsyncClient(transport=httpx.MockTransport(remote)) as http:
        app = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        try:
            started = await app.login_start("xhs")
            assert started["qrcode"].startswith("https://")
            assert "private-" not in json.dumps(started)
            assert (await app.login_poll(started["login_id"]))["status"] == "new"
            assert not app.store.list_accounts()
            mode["status"] = "verification_required"
            pending = await app.login_poll(started["login_id"])
            assert pending["status"] == "verification_required"
            assert "qrcode-transfer?" in pending["qrcode"]
            assert "private-" not in json.dumps(pending)
            mode["status"] = "confirmed"
            with pytest.raises(PlatformError):
                await app.login_poll(started["login_id"])
            assert app.store.get_login(started["login_id"])["status"] == "account_pending"
            assert not app.store.list_accounts()
            count = len([p for p, _ in calls if p.endswith("/check_login")])
            mode["profile_fail"] = False
            confirmed = await app.login_poll(started["login_id"])
            assert confirmed["status"] == "confirmed"
            assert confirmed["account"]["platform"] == "xhs"
            assert confirmed["account"]["nickname"] == "Test Creator"
            assert len([p for p, _ in calls if p.endswith("/check_login")]) == count
            assert "private-" not in json.dumps(confirmed)
            assert b"private-session" not in settings.database.read_bytes()
        finally:
            await app.aclose()


@pytest.mark.anyio
async def test_xhs_identity_uses_stable_web_user_id_and_rejects_guests(settings):
    from creatorbridge.platforms import CreatorClients
    from creatorbridge.errors import PlatformError

    guest = False

    def remote(request):
        assert request.url.path == "/api/xhs/me_v2"
        return httpx.Response(
            200,
            json={
                "code": 200,
                "data": {
                    "code": 0,
                    "success": True,
                    "data": {
                        "guest": guest,
                        "user_id": "stable-id",
                        "nickname": "Creator",
                    },
                },
            },
        )

    async with httpx.AsyncClient(transport=httpx.MockTransport(remote)) as http:
        clients = CreatorClients(settings, http=http)
        assert (await clients.account_info("xhs", {"cookie": "private"}))["external_id"] == "stable-id"
        for invalid_guest in (True, "true", 1, None):
            guest = invalid_guest
            with pytest.raises(PlatformError):
                await clients.account_info("xhs", {"cookie": "private"})
