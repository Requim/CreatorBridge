"""Typed business operations over independent creator HTTP services."""

import re
from typing import Any
from urllib.parse import urlsplit

import httpx

from .config import Settings
from .errors import DomainError, PlatformError
from .models import Platform

ENDPOINTS = {
    "douyin": {
        "account_info": "/api/douyin/get_creator_info",
        "topics": "/api/douyin/search_hashtag",
        "publish_image": "/api/douyin/create_note",
        "publish_video": "/api/douyin/create_vod",
        "login_start": "/api/douyin/get_qrcode",
        "login_poll": "/api/douyin/check_qrcode",
        "login_send_code": "/api/douyin/send_verify_code",
        "login_verify_code": "/api/douyin/verify_code",
        "interaction_content": "/api/douyin/comments_aweme_list",
        "interaction_comments": "/api/douyin/comments_list",
        "interaction_replies": "/api/douyin/comment_replies",
        "interaction_reply_comment": "/api/douyin/reply_comment",
        "interaction_conversations": "/api/douyin/conversations",
        "interaction_messages": "/api/douyin/messages",
        "interaction_reply_message": "/api/douyin/reply_message",
        "interaction_security": "/api/douyin/im_security",
    },
    "xhs": {
        "login_start": "/api/xhs/login_qr_code",
        "login_poll": "/api/xhs/check_login",
        "login_verification_start": "/api/xhs/captcha_init",
        "login_verification_poll": "/api/xhs/query_captcha",
        "account_info": "/api/xhs/me_v2",
        "topics": "/api/xhs/get_suggest_topic",
        "publish_image": "/api/xhs/create_images_note",
        "publish_video": "/api/xhs/create_note",
        "interaction_content": "/api/xhs/note_list",
        "interaction_comments": "/api/xhs/comment_list",
        "interaction_replies": "/api/xhs/comment_replies",
        "interaction_reply_comment": "/api/xhs/comment_user",
        "interaction_conversations": "/api/xhs/conversations",
        "interaction_messages": "/api/xhs/messages",
        "interaction_reply_message": "/api/xhs/reply_message",
    },
}


def zero(value):
    return not isinstance(value, bool) and value in (0, "0")


def account_avatar(platform: Platform, user: dict[str, Any]) -> str | None:
    fields = (
        ("avatar_medium", "avatar_larger", "avatar_thumb", "avatar_url")
        if platform == "douyin"
        else ("imageb", "images", "avatar")
    )
    for field in fields:
        value = user.get(field)
        urls = value.get("url_list", []) if isinstance(value, dict) else [value]
        if not isinstance(urls, list):
            continue
        for url in urls:
            if not isinstance(url, str) or not url.strip():
                continue
            url = url.strip()
            try:
                parsed = urlsplit(url)
                if (
                    parsed.scheme in {"http", "https"}
                    and parsed.hostname
                    and not (parsed.username or parsed.password)
                ):
                    return url
            except ValueError:
                continue
    return None


def check_success(platform: Platform, data: dict[str, Any]):
    status = data.get("status_code" if platform == "douyin" else "code")
    if not (type(status) is int or isinstance(status, str) and re.fullmatch(r"(?:0|-?[1-9][0-9]*)", status)):
        raise PlatformError(
            "invalid_platform_response", f"{platform} 响应缺少有效业务状态，操作结果未知", uncertain=True
        )
    passed = zero(status) and (platform == "douyin" or data.get("success") is not False)
    if not passed:
        raise PlatformError("platform_business_error", f"{platform} 返回业务失败，未确认操作成功")


class CreatorClients:
    def __init__(self, settings: Settings, *, http: httpx.AsyncClient | None = None):
        self.settings = settings
        self._owned = http is None
        self.http = http or httpx.AsyncClient(timeout=settings.request_timeout, trust_env=False)

    def capabilities(self):
        return {
            platform: {"operations": list(paths), "qr_login": "login_start" in paths}
            for platform, paths in ENDPOINTS.items()
        }

    async def request(self, platform: Platform, operation: str, payload: dict[str, Any]):
        path = ENDPOINTS.get(platform, {}).get(operation)
        if path is None:
            raise DomainError("unsupported", f"本地 {platform} 创作者服务未提供 {operation} 能力")
        base_url = self.settings.douyin_url if platform == "douyin" else self.settings.xhs_url
        password = self.settings.douyin_password if platform == "douyin" else self.settings.xhs_password
        body = dict(payload)
        if password.get_secret_value():
            body[self.settings.platform_password_field] = password.get_secret_value()
        try:
            response = await self.http.post(base_url + path, json=body)
        except httpx.HTTPError:
            raise PlatformError(
                "platform_unreachable", f"{platform} 请求未取得确定结果", uncertain=True
            ) from None
        if response.status_code in (401, 403):
            raise PlatformError("platform_auth", f"{platform} 服务认证失败，请检查服务端配置")
        if response.status_code != 200:
            raise PlatformError(
                "platform_http_error",
                f"{platform} 服务 HTTP {response.status_code}",
                uncertain=response.status_code >= 500,
            )
        try:
            outer = response.json()
        except ValueError:
            raise PlatformError(
                "invalid_platform_response", f"{platform} 返回非 JSON 响应", uncertain=True
            ) from None
        if not isinstance(outer, dict) or outer.get("code") != 200 or not isinstance(outer.get("data"), dict):
            raise PlatformError("invalid_platform_response", f"{platform} 服务响应合同不匹配", uncertain=True)
        return outer["data"]

    async def account_info(self, platform: Platform, credentials: dict[str, Any]):
        data = await self.request(platform, "account_info", {"cookie": credentials["cookie"]})
        check_success(platform, data)
        if platform == "douyin":
            candidates = [data.get("user")]
        else:
            body = data.get("data")
            if not isinstance(body, dict) or body.get("guest") is not False:
                raise PlatformError("login_required", "小红书未返回已登录身份标志，未确认账号登录")
            candidates = [body]
            if isinstance(body, dict):
                candidates = [
                    body.get(k)
                    for k in (
                        "user",
                        "userInfo",
                        "user_info",
                        "userBasicInfo",
                        "basicInfo",
                        "user_base_info",
                        "personalInfo",
                    )
                ] + candidates
        for user in candidates:
            if not isinstance(user, dict):
                continue
            uid = next((user[k] for k in ("uid", "user_id", "userId", "userid", "id") if user.get(k)), None)
            nickname = next((user[k] for k in ("nickname", "nickName", "name") if user.get(k)), None)
            if (
                isinstance(uid, (str, int))
                and not isinstance(uid, bool)
                and str(uid).strip()
                and isinstance(nickname, str)
                and nickname.strip()
            ):
                return {
                    "external_id": str(uid),
                    "nickname": nickname,
                    "avatar_url": account_avatar(platform, user),
                }
        raise PlatformError("invalid_account_profile", f"{platform} 账号响应缺少有效 ID 或昵称")

    async def search_topics(self, platform: Platform, credentials: dict, keyword: str):
        data = await self.request(platform, "topics", {"cookie": credentials["cookie"], "keyword": keyword})
        check_success(platform, data)
        topics = []

        def collect(value, depth=0):
            if depth > 5 or len(topics) >= 50:
                return
            if isinstance(value, list):
                for item in value[:50]:
                    collect(item, depth + 1)
            elif isinstance(value, dict):
                name = value.get("name") or value.get("challenge_name") or value.get("topic_name")
                topic_id = value.get("id") or value.get("cid") or value.get("topic_id")
                if isinstance(name, str) and topic_id is not None:
                    topics.append({"id": str(topic_id), "name": name})
                else:
                    for key in ("data", "items", "topic", "topics", "challenge_list", "suggestions", "list"):
                        if key in value:
                            collect(value[key], depth + 1)

        collect(data)
        return {"platform": platform, "topics": topics}

    async def publish(
        self, platform: Platform, credentials: dict, payload: dict, materials: list[dict], cover_url=None
    ):
        body = {"cookie": credentials["cookie"], "title": payload["title"]}
        body["description" if platform == "douyin" else "desc"] = payload["description"]
        if payload["kind"] == "image":
            body["images"] = [m["url"] for m in materials]
        else:
            body["video"] = materials[0]["url"]
            if platform == "douyin" and not cover_url:
                raise DomainError("missing_cover", "抖音视频发布必须指定图片封面")
            if cover_url:
                body["upload_poster" if platform == "douyin" else "cover"] = cover_url
        if platform == "douyin":
            security = credentials.get("security_sdk", {})
            fields = ("ec_privateKey", "ticket", "ts_sign")
            if all(security.get(k) for k in fields):
                body.update({k: security[k] for k in fields})
        data = await self.request(platform, "publish_" + payload["kind"], body)
        if platform == "xhs" and "result" in data:
            # /web_api/sns/v2/note uses result; read APIs use code. If both
            # statuses exist, neither an error nor an invalid value may be hidden.
            if "code" in data:
                check_success(platform, data)
            check_success(platform, {**data, "code": data["result"]})
        else:
            check_success(platform, data)
        nested = data.get("data") if isinstance(data.get("data"), dict) else {}
        aweme = data.get("aweme") if isinstance(data.get("aweme"), dict) else {}
        content_id = (
            data.get("aweme_id")
            or data.get("note_id")
            or nested.get("id")
            or nested.get("note_id")
            or aweme.get("aweme_id")
        )
        return {"platform": platform, "accepted": True, "content_id": str(content_id) if content_id else None}

    async def aclose(self):
        if self._owned:
            await self.http.aclose()
