"""QR and MFA state machine, independent of MCP and Web hosting."""

import asyncio
from contextlib import asynccontextmanager
import re
import time

from .errors import DomainError, PlatformError

VERIFICATION_FIELDS = (
    "verify_ticket",
    "passport_mfa_retry_tag",
    "std_verify_token",
    "std_verify_flow_id",
    "std_verify_scene",
    "std_verify_template",
    "std_verify_type",
    "std_verify_way",
)


class LoginFlow:
    def __init__(self, settings, store, clients):
        self.settings, self.store, self.clients = settings, store, clients
        self._locks = {}

    @asynccontextmanager
    async def _lock(self, login_id):
        # Validate ownership before allocating state for attacker-supplied identifiers.
        self.store.get_login(login_id)
        entry = self._locks.setdefault(login_id, [asyncio.Lock(), 0])
        entry[1] += 1
        try:
            async with entry[0]:
                yield
        finally:
            entry[1] -= 1
            if entry[1] == 0:
                self._locks.pop(login_id, None)

    def _state(self, login_id):
        session = self.store.get_login(login_id)
        state = self.store.login_state(login_id)
        if session["status"] == "expired" or (
            session["status"] not in ("account_pending", "confirmed") and time.time() > state["deadline"]
        ):
            self.store.update_login(login_id, "expired", state)
            raise DomainError("login_expired", "登录会话已过期，请重新生成二维码")
        return session, state

    def _public(self, login_id):
        session = self.store.get_login(login_id)
        state = self.store.login_state(login_id)
        result = {"login_id": login_id, "platform": session["platform"], "status": session["status"]}
        if state.get("verification_methods"):
            result["verification_methods"] = state["verification_methods"]
        if state.get("account_id"):
            result["account"] = self.store.get_account(state["account_id"])
        if (
            session["platform"] == "xhs"
            and session["status"] == "verification_required"
            and state.get("verification_qrcode")
        ):
            result.update(
                qrcode=state["verification_qrcode"], qrcode_format="url", verification_methods=["app_qr"]
            )
        return result

    async def start(self, platform):
        if platform == "xhs":
            return await self._start_xhs()
        response = await self.clients.request(platform, "login_start", {})
        data = response.get("data", {})
        if (
            response.get("message") != "success"
            or not isinstance(data, dict)
            or not data.get("token")
            or not data.get("qrcode")
            or not response.get("cookie")
        ):
            raise PlatformError("invalid_qrcode", "抖音未返回有效二维码会话")
        state = {
            "cookie": response["cookie"],
            "token": data["token"],
            "verification": {},
            "deadline": time.time() + self.settings.login_ttl_seconds,
        }
        session = self.store.create_login(platform, state)
        return {
            **self._public(session["id"]),
            "qrcode": data["qrcode"],
            "qrcode_expires_at": data.get("expire_time"),
        }

    async def poll(self, login_id):
        async with self._lock(login_id):
            return await self._poll(login_id)

    async def _poll(self, login_id):
        session, state = self._state(login_id)
        if session["status"] == "confirmed":
            return self._public(login_id)
        if session["status"] == "account_pending":
            return await self._confirm_account(login_id, state)
        if session["platform"] == "xhs":
            return await self._poll_xhs(login_id, state)
        response = await self.clients.request(
            "douyin",
            "login_poll",
            {
                "cookie": state["cookie"],
                "token": state["token"],
                **state.get("verification", {}),
            },
        )
        data = response.get("data", {})
        if not isinstance(data, dict):
            raise PlatformError("invalid_login_response", "扫码查询返回无效数据")
        state["cookie"] = response.get("cookie") or state["cookie"]
        status = data.get("status")
        if status == "confirmed" and response.get("message") == "success":
            if not response.get("cookie"):
                raise PlatformError("missing_login_cookie", "抖音未返回登录凭证")
            state["confirmed_credentials"] = {
                "cookie": state["cookie"],
                "security_sdk": response.get("security_sdk", {}),
            }
            # Persist before the next network operation: the QR may be consumed.
            self.store.update_login(login_id, "account_pending", state)
            return await self._confirm_account(login_id, state)
        elif data.get("account_flow") == "verify" and data.get("error_code") == 2046:
            status = "verification_required"
            common = data.get("common_params") or {}
            biz = data.get("biz_params") or {}
            verification = {
                k: str(biz.get(k) or common.get(k) or data.get(k))
                for k in VERIFICATION_FIELDS
                if biz.get(k) or common.get(k) or data.get(k)
            }
            if verification.get("std_verify_token") != state.get("verification", {}).get("std_verify_token"):
                state.pop("sms_state", None)
                state.pop("sms_retry_after", None)
            state["verification"] = verification
            state["encrypt_uid"] = data.get("encrypt_uid", "")
            state["encrypt_oper_staff_uid"] = data.get("encrypt_oper_staff_uid", "")
            state["new_verify_flow"] = common.get("new_verify_flow", "")
            methods = data.get("verify_ways") or []
            state["verification_methods"] = [
                w["verify_way"]
                for w in methods
                if isinstance(w, dict) and isinstance(w.get("verify_way"), str)
            ]
        elif status not in ("new", "scanned", "expired") or response.get("message") != "success":
            raise PlatformError("login_failed", "抖音拒绝了本次扫码登录")
        self.store.update_login(login_id, status, state)
        return self._public(login_id)

    async def _confirm_account(self, login_id, state):
        credentials = state["confirmed_credentials"]
        platform = self.store.get_login(login_id)["platform"]
        profile = await self.clients.account_info(platform, credentials)
        account = self.store.save_account(
            platform,
            profile["external_id"],
            profile["nickname"],
            credentials,
            avatar_url=profile.get("avatar_url"),
        )
        state["account_id"] = account["id"]
        self.store.update_login(login_id, "confirmed", state)
        return self._public(login_id)

    async def _start_xhs(self):
        from .platforms import check_success

        response = await self.clients.request("xhs", "login_start", {})
        check_success("xhs", response)
        data = response.get("data")
        if not isinstance(data, dict) or not all(
            isinstance(data.get(k), str) and data[k] for k in ("qr_id", "code", "url", "cookie")
        ):
            raise PlatformError("invalid_qrcode", "小红书未返回有效二维码会话")
        state = {k: data[k] for k in ("qr_id", "code", "cookie")}
        state["deadline"] = time.time() + self.settings.login_ttl_seconds
        session = self.store.create_login("xhs", state)
        return {**self._public(session["id"]), "qrcode": data["url"], "qrcode_format": "url"}

    async def _poll_xhs(self, login_id, state):
        from .platforms import check_success

        if state.get("verification"):
            if not state.get("verification_rid"):
                challenge = await self.clients.request(
                    "xhs", "login_verification_start", {"cookie": state["cookie"], **state["verification"]}
                )
                check_success("xhs", challenge)
                data = challenge.get("data")
                if not isinstance(data, dict) or not all(
                    isinstance(data.get(k), str) and data[k] for k in ("rid", "qrcode_url")
                ):
                    raise PlatformError("invalid_verification", "小红书未返回有效验证二维码")
                state["verification_rid"] = data["rid"]
                state["verification_qrcode"] = data["qrcode_url"]
                self.store.update_login(login_id, "verification_required", state)
                return self._public(login_id)
            response = await self.clients.request(
                "xhs",
                "login_verification_poll",
                {"cookie": state["cookie"], "rid": state["verification_rid"], **state["verification"]},
            )
            check_success("xhs", response)
            data = response.get("data")
            status = data.get("status") if isinstance(data, dict) else None
            if type(status) is not int or status not in (1, 2, 3, 4, 5, 6):
                raise PlatformError("invalid_verification", "小红书验证查询返回无效状态")
            if status in (3, 5, 6):
                raise DomainError("verification_failed", "小红书验证已取消、过期或失败，请重新登录")
            if status != 4:
                return self._public(login_id)
            state.pop("verification")
            state.pop("verification_rid", None)
            state.pop("verification_qrcode", None)
            self.store.update_login(login_id, "verifying", state)
        response = await self.clients.request(
            "xhs", "login_poll", {k: state[k] for k in ("qr_id", "code", "cookie")}
        )
        check_success("xhs", response)
        data = response.get("data")
        if not isinstance(data, dict) or data.get("status") not in (
            "new",
            "scanned",
            "expired",
            "confirmed",
            "verification_required",
        ):
            raise PlatformError("invalid_login_response", "小红书扫码查询返回无效状态")
        if not isinstance(data.get("cookie"), str) or not data["cookie"]:
            raise PlatformError("missing_login_cookie", "小红书未返回登录凭证")
        state["cookie"] = data["cookie"]
        if data["status"] == "verification_required":
            context = data.get("verification")
            if not isinstance(context, dict) or not all(
                isinstance(context.get(k), str) and context[k]
                for k in ("verify_biz", "verify_type", "verify_uuid")
            ):
                raise PlatformError("invalid_verification", "小红书缺少验证上下文")
            state["verification"] = {k: context[k] for k in ("verify_biz", "verify_type", "verify_uuid")}
            self.store.update_login(login_id, "verification_required", state)
            return await self._poll_xhs(login_id, state)
        if data["status"] == "confirmed":
            state["confirmed_credentials"] = {"cookie": state["cookie"]}
            self.store.update_login(login_id, "account_pending", state)
            return await self._confirm_account(login_id, state)
        self.store.update_login(login_id, data["status"], state)
        return self._public(login_id)

    def _sms_payload(self, session, state):
        if session["status"] != "verification_required":
            raise DomainError("verification_not_requested", "当前登录会话不需要短信验证")
        if "mobile_sms_verify" not in state.get("verification_methods", []):
            raise DomainError("unsupported_verification", "当前验证方式不支持接收短信")
        return {
            "cookie": state["cookie"],
            "encrypt_uid": state.get("encrypt_uid", ""),
            "encrypt_oper_staff_uid": state.get("encrypt_oper_staff_uid", ""),
            "new_verify_flow": state.get("new_verify_flow", ""),
            **state["verification"],
            "std_verify_way": "mobile_sms_verify",
        }

    async def send_code(self, login_id):
        async with self._lock(login_id):
            session, state = self._state(login_id)
            payload = self._sms_payload(session, state)
            if state.get("sms_state") in ("sending", "unknown"):
                raise DomainError("sms_unknown", "上次短信结果未知，未自动重发；请核对手机或重新开始登录")
            if time.time() < state.get("sms_retry_after", 0):
                raise DomainError("sms_cooldown", "短信已发送，请稍后再试")
            state["sms_state"] = "sending"
            self.store.update_login(login_id, session["status"], state)
            try:
                response = await self.clients.request("douyin", "login_send_code", payload)
                data = response.get("data", {})
                if response.get("message") != "success" or data.get("error_code", 0) != 0:
                    raise PlatformError("sms_rejected", "抖音未接受短信发码请求")
            except DomainError as error:
                state["sms_state"] = "unknown" if error.uncertain else "failed"
                self.store.update_login(login_id, session["status"], state)
                raise
            state["cookie"] = response.get("cookie") or state["cookie"]
            state["sms_state"] = "sent"
            delay = max(60, min(int(data.get("retry_time", 60)), 600))
            state["sms_retry_after"] = time.time() + delay
            self.store.update_login(login_id, session["status"], state)
            return {**self._public(login_id), "sms_status": "sent", "retry_after_seconds": delay}

    async def verify_code(self, login_id, code):
        if re.fullmatch(r"[0-9]{6}", code) is None:
            raise DomainError("invalid_code", "短信验证码必须为 6 位数字")
        async with self._lock(login_id):
            session, state = self._state(login_id)
            payload = self._sms_payload(session, state)
            if state.get("sms_state") != "sent":
                raise DomainError("sms_not_sent", "尚未确认本次验证码发送成功")
            response = await self.clients.request("douyin", "login_verify_code", {**payload, "code": code})
            data = response.get("data", {})
            if response.get("message") != "success" or data.get("error_code", 0) != 0:
                raise PlatformError("verification_rejected", "抖音未接受本次验证码")
            state["cookie"] = response.get("cookie") or state["cookie"]
            state["verification"]["std_verify_way"] = "mobile_sms_verify"
            if not state["verification"].get("std_verify_token") and data.get("ticket"):
                state["verification"]["verify_ticket"] = data["ticket"]
            state["sms_state"] = "verified"
            self.store.update_login(login_id, "verifying", state)
            return await self._poll(login_id)
