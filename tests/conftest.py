import httpx
import pytest
from cryptography.fernet import Fernet


@pytest.fixture(autouse=True)
def trusted_local_identity():
    """Legacy direct-call tests explicitly act as the trusted local operator."""
    from creatorbridge.identity import local_principal, principal_scope

    with principal_scope(local_principal()):
        yield


@pytest.fixture
def settings(tmp_path):
    from creatorbridge.config import Settings

    return Settings(
        _env_file=None,
        secret_key=Fernet.generate_key().decode(),
        database=tmp_path / "fux.sqlite3",
        http_token="test-mcp-token",
        worker_interval=0.01,
    )


class CreatorFixture:
    """Captures real HTTP payloads; replaces only the remote platform servers."""

    def __init__(self):
        self.calls = []
        self.reject_accounts = False
        self.publish_timeout = False
        self.verification = False
        self.verified = False

    def __call__(self, request):
        import json

        body = json.loads(request.content)
        self.calls.append((request.url.path, body))
        path = request.url.path
        if path.endswith("/get_creator_info"):
            data = (
                {"status_code": 8}
                if self.reject_accounts
                else {
                    "status_code": 0,
                    "user": {"uid": "dy-user", "nickname": "Douyin Creator"},
                }
            )
        elif path.endswith("/me_v2"):
            data = (
                {"code": -100, "success": False}
                if self.reject_accounts
                else {
                    "code": 0,
                    "success": True,
                    "data": {"guest": False, "user_id": "xhs-user", "nickname": "XHS Creator"},
                }
            )
        elif path.endswith("/login_qr_code"):
            data = {
                "code": 0,
                "success": True,
                "data": {
                    "qr_id": "xhs-qr",
                    "code": "xhs-code",
                    "url": "https://www.xiaohongshu.com/mobile/login?qrId=example",
                    "cookie": "a1=private-cookie",
                },
            }
        elif path.endswith("/get_qrcode"):
            data = {
                "message": "success",
                "cookie": "qr-private-cookie",
                "data": {"token": "qr-secret", "qrcode": "png-base64"},
            }
        elif path.endswith("/check_qrcode"):
            if not self.verification:
                data = {"message": "success", "data": {"status": "new", "error_code": 0}}
            elif (
                self.verified
                and body.get("std_verify_way") == "mobile_sms_verify"
                and body.get("std_verify_token") == "mfa-secret"
            ):
                data = {
                    "message": "success",
                    "cookie": "confirmed-private-cookie",
                    "data": {"status": "confirmed", "error_code": 0},
                    "security_sdk": {
                        "ticket": "ticket-secret",
                        "ec_privateKey": "key-secret",
                        "ts_sign": "sign-secret",
                    },
                }
            else:
                data = {
                    "message": "error",
                    "data": {
                        "error_code": 2046,
                        "account_flow": "verify",
                        "encrypt_uid": "encrypted-uid",
                        "biz_params": {
                            "std_verify_token": "mfa-secret",
                            "std_verify_flow_id": "flow",
                            "std_verify_scene": "account_login",
                            "std_verify_template": "ato_web",
                            "std_verify_type": "MFA",
                            "passport_mfa_retry_tag": "1",
                        },
                        "verify_ways": [{"verify_way": "mobile_sms_verify", "mobile": "+86***86"}],
                    },
                }
        elif path.endswith("/send_verify_code"):
            data = {"message": "success", "cookie": "sms-private-cookie", "data": {"retry_time": 60}}
        elif path.endswith("/verify_code"):
            self.verified = True
            data = {
                "message": "success",
                "cookie": "verified-private-cookie",
                "data": {"ticket": "validation-ticket-secret"},
            }
        elif any(path.endswith("/" + name) for name in ("create_note", "create_vod", "create_images_note")):
            if self.publish_timeout:
                raise httpx.ReadTimeout("SECRET upstream detail", request=request)
            data = (
                {"status_code": 0, "aweme_id": "dy-note"}
                if "/douyin/" in path
                else {"success": True, "code": 0, "data": {"id": "xhs-note"}}
            )
        elif path.endswith("/search_hashtag"):
            data = {"status_code": 0, "data": [{"id": "topic-1", "name": "cats"}]}
        elif path.endswith("/get_suggest_topic"):
            data = {"success": True, "code": 0, "data": {"topic": [{"id": "topic-2", "name": "cats"}]}}
        else:
            return httpx.Response(404, json={"code": 404})
        return httpx.Response(200, json={"code": 200, "msg": "success", "data": data})


@pytest.fixture
def creator_fixture():
    return CreatorFixture()
