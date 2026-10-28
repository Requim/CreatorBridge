import asyncio
from contextvars import Context

from .errors import DomainError
from .identity import principal_scope


class PublishWorker:
    def __init__(self, settings, store, clients):
        self.settings, self.store, self.clients = settings, store, clients
        self._tasks = []

    def start(self):
        if not self._tasks:
            self.store._recover_jobs()
            self._tasks = [
                asyncio.create_task(self._run(), name=f"publish-worker-{i}", context=Context())
                for i in range(self.settings.worker_concurrency)
            ]

    async def _run(self):
        while True:
            job = self.store._claim_job()
            if job is None:
                await asyncio.sleep(self.settings.worker_interval)
                continue
            try:
                principal = self.store.get_user_principal(job["user_id"])
                with principal_scope(principal):
                    account = self.store.get_account(job["account_id"])
                    if account["status"] != "active":
                        raise DomainError("account_needs_login", "账号需要重新登录")
                    payload = job["payload"]
                    materials = self.store.get_materials(payload["material_ids"])
                    cover_id = payload.get("cover_material_id")
                    cover = self.store.get_materials([cover_id])[0]["url"] if cover_id else None
                    result = await self.clients.publish(
                        account["platform"],
                        self.store.account_credentials(account["id"]),
                        payload,
                        materials,
                        cover,
                    )
                self.store._finish_job(job["id"], "succeeded", user_id=job["user_id"], result=result)
            except asyncio.CancelledError:
                self.store._finish_job(
                    job["id"],
                    "unknown",
                    user_id=job["user_id"],
                    error={"code": "interrupted", "message": "执行中断，外部结果未知，未自动重试"},
                )
                raise
            except DomainError as error:
                self.store._finish_job(
                    job["id"],
                    "unknown" if error.uncertain else "failed",
                    user_id=job["user_id"],
                    error={"code": error.code, "message": error.message},
                )
            except Exception:
                self.store._finish_job(
                    job["id"],
                    "unknown",
                    user_id=job["user_id"],
                    error={"code": "internal_error", "message": "任务执行异常，外部结果未确认，未自动重试"},
                )

    async def aclose(self):
        tasks, self._tasks = self._tasks, []
        for task in tasks:
            task.cancel()
        if tasks:
            await asyncio.gather(*tasks, return_exceptions=True)
