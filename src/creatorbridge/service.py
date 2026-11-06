"""Application operations shared by MCP transports and direct Python callers."""

from .config import Settings
from .errors import DomainError, PlatformError
from .identity import IdentityService
from .interactions import InteractionService
from .login import LoginFlow
from .models import MaterialInput, Platform, PublishInput
from .platforms import CreatorClients
from .runtime import RuntimeLease
from .storage import Store
from .worker import PublishWorker


class Application:
    def __init__(self, settings: Settings, store: Store, clients: CreatorClients, *, lease=None):
        self.settings, self.store, self.clients = settings, store, clients
        self.identity = IdentityService(store)
        self.interactions = InteractionService(store, clients)
        self.logins = LoginFlow(settings, store, clients)
        self.worker = PublishWorker(settings, store, clients)
        self._lease = lease if lease is not None else RuntimeLease(store.path)
        self._lease_acquired = lease is not None
        self._started, self._closed = False, False

    @classmethod
    def build(cls, settings: Settings):
        # Lock before opening/migrating the DB: a legacy process may still own it.
        settings.database.parent.mkdir(parents=True, exist_ok=True)
        lease = RuntimeLease(settings.database)
        lease.acquire()
        store = None
        try:
            store = Store(settings.database, settings.secret_key.get_secret_value())
            return cls(settings, store, CreatorClients(settings), lease=lease)
        except BaseException:
            if store is not None:
                store.close()
            lease.release()
            raise

    async def start(self):
        if self._closed:
            raise DomainError("closed", "应用已关闭")
        if not self._started:
            if not self._lease_acquired:
                self._lease.acquire()
                self._lease_acquired = True
            try:
                self.interactions.records.recover()
                self.worker.start()
                self._started = True
            except BaseException:
                self._lease.release()
                self._lease_acquired = False
                raise

    async def aclose(self):
        if self._closed:
            return
        self._closed = True
        try:
            await self.worker.aclose()
        finally:
            try:
                await self.clients.aclose()
            finally:
                try:
                    self.store.close()
                finally:
                    self._lease.release()
                    self._lease_acquired = False

    async def bind_account(self, platform: Platform, cookie: str):
        self.store.effective_principal()
        if not cookie.strip() or len(cookie) > 65536:
            raise DomainError("invalid_cookie", "请提供有效 Cookie")
        credentials = {"cookie": cookie}
        profile = await self.clients.account_info(platform, credentials)
        return self.store.save_account(
            platform,
            profile["external_id"],
            profile["nickname"],
            credentials,
            avatar_url=profile.get("avatar_url"),
        )

    async def refresh_account(self, account_id: str):
        account = self.store.get_account(account_id)
        credentials = self.store.account_credentials(account_id)
        try:
            profile = await self.clients.account_info(account["platform"], credentials)
        except PlatformError as error:
            if error.code == "platform_business_error":
                self.store.set_account_status(account_id, "needs_login")
            raise
        if profile["external_id"] != account["external_id"]:
            raise DomainError("account_identity_changed", "凭证返回了不同账号，请重新绑定")
        return self.store.save_account(
            account["platform"],
            profile["external_id"],
            profile["nickname"],
            credentials,
            avatar_url=profile.get("avatar_url"),
        )

    def register_material(self, name: str, url: str, kind: str):
        self.store.effective_principal()
        item = MaterialInput(name=name, url=url, kind=kind)
        return self.store.save_material(item.name, str(item.url), item.kind)

    def list_accounts(self):
        return self.store.list_accounts()

    def list_materials(self):
        return self.store.list_materials()

    def get_task(self, task_id: str):
        return self.store.get_task(task_id)

    def list_tasks(self):
        return self.store.list_tasks()

    def publish_content(self, request: PublishInput):
        payload = request.model_dump(exclude={"idempotency_key"})
        previous = self.store.find_task(payload, request.idempotency_key)
        if previous is not None:
            return previous
        accounts = [self.store.get_account(aid) for aid in request.account_ids]
        materials = self.store.get_materials(request.material_ids)
        if any(account["status"] != "active" for account in accounts):
            raise DomainError("account_needs_login", "有账号需要重新登录")
        if any(account["platform"] == "xhs" for account in accounts):
            if len(request.title.strip()) > 20:
                raise DomainError("platform_content_limit", "小红书标题最多 20 字符")
            if request.kind == "image" and len(materials) > 18:
                raise DomainError("platform_content_limit", "小红书图文最多包含 18 张图片")
        if any(m["kind"] != request.kind for m in materials):
            raise DomainError("material_kind_mismatch", "素材类型与发布类型不符")
        if request.kind == "video" and len(materials) != 1:
            raise DomainError("invalid_video_count", "一次发布只能包含一个视频")
        if request.cover_material_id:
            cover = self.store.get_materials([request.cover_material_id])[0]
            if cover["kind"] != "image":
                raise DomainError("invalid_cover", "封面必须是图片素材")
        if (
            request.kind == "video"
            and any(a["platform"] == "douyin" for a in accounts)
            and not request.cover_material_id
        ):
            raise DomainError("missing_cover", "抖音视频发布必须指定图片封面")
        return self.store.create_task(payload, request.idempotency_key)

    async def search_topics(self, account_id: str, keyword: str):
        if not keyword.strip() or len(keyword) > 200:
            raise DomainError("invalid_keyword", "请输入 1 至 200 字符的话题关键词")
        account = self.store.get_account(account_id)
        return await self.clients.search_topics(
            account["platform"], self.store.account_credentials(account_id), keyword
        )

    async def login_start(self, platform: Platform):
        self.store.effective_principal()
        return await self.logins.start(platform)

    async def login_poll(self, login_id: str):
        return await self.logins.poll(login_id)

    async def login_send_code(self, login_id: str):
        return await self.logins.send_code(login_id)

    async def login_verify_code(self, login_id: str, code: str):
        return await self.logins.verify_code(login_id, code)
