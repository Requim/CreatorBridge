import asyncio
import json

import httpx
import pytest


@pytest.fixture
async def app(settings, creator_fixture):
    from creatorbridge.platforms import CreatorClients
    from creatorbridge.service import Application
    from creatorbridge.storage import Store

    async with httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture)) as http:
        application = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        yield application
        await application.aclose()


async def test_login_requires_confirmed_and_account_query_after_sms_verification(app, creator_fixture):
    login = await app.login_start("douyin")
    assert "cookie" not in json.dumps(login)
    assert app.store.list_accounts() == []
    creator_fixture.verification = True
    pending = await app.login_poll(login["login_id"])
    assert pending["status"] == "verification_required"
    assert "std_verify_token" not in json.dumps(pending)
    sent = await app.login_send_code(login["login_id"])
    assert sent["sms_status"] == "sent"
    confirmed = await app.login_verify_code(login["login_id"], "123456")
    assert confirmed["status"] == "confirmed"
    assert confirmed["account"]["nickname"] == "Douyin Creator"
    assert "private-cookie" not in json.dumps(confirmed)
    poll_body = [body for path, body in creator_fixture.calls if path.endswith("/check_qrcode")][-1]
    assert poll_body["std_verify_token"] == "mfa-secret"
    assert poll_body["passport_mfa_retry_tag"] == "1"
    assert poll_body["std_verify_way"] == "mobile_sms_verify"
    assert len(app.store.list_accounts()) == 1
    assert "123456" not in app.store.path.read_bytes().decode(errors="ignore")


async def test_sms_cooldown_does_not_send_network_calls(app, creator_fixture):
    from creatorbridge.errors import DomainError

    login = await app.login_start("douyin")
    creator_fixture.verification = True
    await app.login_poll(login["login_id"])
    await app.login_send_code(login["login_id"])
    count = len(creator_fixture.calls)
    with pytest.raises(DomainError, match="稍后"):
        await app.login_send_code(login["login_id"])
    assert len(creator_fixture.calls) == count


async def test_failed_account_info_cannot_create_account(app, creator_fixture):
    from creatorbridge.errors import PlatformError

    creator_fixture.reject_accounts = True
    with pytest.raises(PlatformError):
        await app.bind_account("xhs", "private-cookie")
    assert app.store.list_accounts() == []


async def test_publish_validates_entire_batch_before_enqueue_and_persists_idempotency(app):
    from creatorbridge.errors import DomainError
    from creatorbridge.models import PublishInput

    account = await app.bind_account("douyin", "fake-cookie")
    video = app.register_material("Video", "https://media.example/a.mp4", "video")
    payload = dict(
        account_ids=[account["id"]],
        kind="video",
        material_ids=[video["id"]],
        title="Title",
        description="Body",
        idempotency_key="request-1",
    )
    with pytest.raises(DomainError, match="封面"):
        app.publish_content(PublishInput(**payload))
    assert app.store.claim_job() is None
    cover = app.register_material("Cover", "https://media.example/a.jpg", "image")
    request = PublishInput(**payload, cover_material_id=cover["id"])
    task = app.publish_content(request)
    assert app.publish_content(request)["id"] == task["id"]
    assert len(task["jobs"]) == 1


async def wait_terminal(app, task_id):
    for _ in range(200):
        task = app.store.get_task(task_id)
        if task["status"] not in ("queued", "running"):
            return task
        await asyncio.sleep(0.01)
    pytest.fail("Worker did not finish the fixture task")


@pytest.mark.parametrize("timeout,expected", [(False, "succeeded"), (True, "unknown")])
async def test_worker_executes_both_platform_jobs_and_never_retries_uncertain_publish(
    app, creator_fixture, timeout, expected
):
    from creatorbridge.models import PublishInput

    one = await app.bind_account("douyin", "dy-cookie")
    two = await app.bind_account("xhs", "xhs-cookie")
    image = app.register_material("Image", "https://media.example/a.jpg", "image")
    task = app.publish_content(
        PublishInput(
            account_ids=[one["id"], two["id"]],
            kind="image",
            material_ids=[image["id"]],
            title="Title",
            description="Keep these spaces",
            idempotency_key="batch",
        )
    )
    creator_fixture.publish_timeout = timeout
    await app.start()
    result = await wait_terminal(app, task["id"])
    assert result["status"] == expected
    await asyncio.sleep(0.05)
    publishes = [
        path
        for path, _ in creator_fixture.calls
        if path.endswith("/create_note") or path.endswith("/create_images_note")
    ]
    assert len(publishes) == 2
    assert "cookie" not in json.dumps(result)
    assert "SECRET" not in json.dumps(result)


async def test_two_live_workers_cannot_recover_each_others_database(app, settings):
    from creatorbridge.errors import DomainError
    from creatorbridge.service import Application

    await app.start()
    with pytest.raises(DomainError, match="已被"):
        Application.build(settings)


async def test_batch_rejected_before_enqueue_for_platform_content_limits(app):
    from creatorbridge.errors import DomainError
    from creatorbridge.models import PublishInput

    account = await app.bind_account("xhs", "fake-cookie")
    image = app.register_material("Image", "https://media.example/a.jpg", "image")
    request = PublishInput(
        account_ids=[account["id"]],
        kind="image",
        material_ids=[image["id"]],
        title="x" * 21,
        description="body",
        idempotency_key="invalid-title",
    )
    with pytest.raises(DomainError, match="20"):
        app.publish_content(request)
    assert app.store.claim_job() is None


async def test_sms_timeout_is_durable_unknown_and_not_retried(app, creator_fixture):
    from creatorbridge.errors import DomainError, PlatformError

    login = await app.login_start("douyin")
    creator_fixture.verification = True
    await app.login_poll(login["login_id"])
    original = app.clients.request

    async def timeout(platform, operation, payload):
        raise PlatformError("platform_unreachable", "request timed out", uncertain=True)

    app.clients.request = timeout
    with pytest.raises(PlatformError):
        await app.login_send_code(login["login_id"])
    app.clients.request = original
    count = len(creator_fixture.calls)
    with pytest.raises(DomainError, match="未知"):
        await app.login_send_code(login["login_id"])
    assert len(creator_fixture.calls) == count


async def test_cancelled_running_job_is_unknown_and_never_retried(app):
    from creatorbridge.models import PublishInput

    account = await app.bind_account("douyin", "fake-cookie")
    image = app.register_material("Image", "https://media.example/a.jpg", "image")
    task = app.publish_content(
        PublishInput(
            account_ids=[account["id"]],
            kind="image",
            material_ids=[image["id"]],
            title="Title",
            description="Body",
            idempotency_key="cancel",
        )
    )
    started = asyncio.Event()

    async def pending(*args):
        started.set()
        await asyncio.Event().wait()

    app.clients.publish = pending
    await app.start()
    await asyncio.wait_for(started.wait(), 1)
    await app.worker.aclose()
    assert app.store.get_task(task["id"])["status"] == "unknown"
    assert app.store.claim_job() is None
