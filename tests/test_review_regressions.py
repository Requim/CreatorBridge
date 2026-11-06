"""Review regressions: fake credentials, local transports and temporary SQLite only."""

import asyncio
import json
import logging
import os
import subprocess
import sys
import threading
from concurrent.futures import ThreadPoolExecutor

import httpx
import pytest

from creatorbridge.errors import DomainError, PlatformError
from creatorbridge.models import PublishInput
from creatorbridge.platforms import CreatorClients, check_success
from creatorbridge.service import Application
from creatorbridge.storage import Store
from test_mcp import running_http

SECRET = "FAKE_REVIEW_COOKIE"


def malformed_messages():
    call = {"jsonrpc": "2.0", "id": 1, "method": "tools/call"}
    return [
        {**call, "params": {"name": "bind_account", "arguments": [{"cookie": SECRET}]}},
        {**call, "jsonrpc": "bad", "params": {"name": "bind_account", "arguments": {"cookie": SECRET}}},
        {"jsonrpc": "2.0", "method": "notifications/cancelled", "params": {"requestId": {"cookie": SECRET}}},
        {**call, "method": "initialize", "params": {"capabilities": {"cookie": SECRET}}},
        {**call, "method": "unknown", "params": {"cookie": SECRET}},
        {"jsonrpc": "2.0", "id": 1, "result": {"cookie": SECRET}},
    ]


def legal_notifications():
    extras = {"cookie": SECRET, "_meta": {"private": SECRET}}
    return [
        {"jsonrpc": "2.0", "method": "notifications/roots/list_changed", "params": extras},
        {
            "jsonrpc": "2.0",
            "method": "notifications/progress",
            "params": {
                "progressToken": "fixture-progress",
                "progress": 1,
                "message": SECRET,
                **extras,
            },
        },
        {
            "jsonrpc": "2.0",
            "method": "notifications/cancelled",
            "params": {
                "requestId": 999,
                "reason": SECRET,
                **extras,
            },
        },
    ]


async def test_stdio_handshake_order_and_ready_notifications_do_not_leak(settings):
    """Legal schemas in illegal lifecycle states must never reach SDK diagnostics."""
    program = (
        "from creatorbridge.config import Settings; "
        "from creatorbridge.server import create_server; "
        "import logging; server=create_server(Settings()); "
        "logging.getLogger().setLevel(logging.DEBUG); server.run(transport='stdio')"
    )
    process = await asyncio.create_subprocess_exec(
        sys.executable,
        "-c",
        program,
        stdin=asyncio.subprocess.PIPE,
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
        env=dict(
            os.environ,
            FUX_SECRET_KEY=settings.secret_key.get_secret_value(),
            FUX_DATABASE=str(settings.database),
            PYTHONPATH=os.path.abspath("src"),
        ),
    )
    stderr = asyncio.create_task(process.stderr.read())
    responses = []

    async def send(messages):
        process.stdin.write(("\n".join(json.dumps(message) for message in messages) + "\n").encode())
        await process.stdin.drain()

    async def receive_ids(ids):
        async with asyncio.timeout(5):
            while not ids.issubset({item.get("id") for item in responses}):
                line = await process.stdout.readline()
                assert line, "stdio server exited before responding"
                responses.append(json.loads(line))

    def call(request_id):
        return {
            "jsonrpc": "2.0",
            "id": request_id,
            "method": "tools/call",
            "params": {
                "name": "platform_capabilities",
                "arguments": {},
                "_meta": {"private": SECRET},
                "extra": SECRET,
            },
        }

    def ping(request_id):
        return {"jsonrpc": "2.0", "id": request_id, "method": "ping", "params": {"extra": SECRET}}

    def initialize(request_id):
        return {
            "jsonrpc": "2.0",
            "id": request_id,
            "method": "initialize",
            "params": {
                "protocolVersion": "2025-11-25",
                "capabilities": {},
                "clientInfo": {"name": "review", "version": "1"},
                "_meta": {"private": SECRET},
            },
        }

    initialized = {
        "jsonrpc": "2.0",
        "method": "notifications/initialized",
        "params": {"extra": SECRET, "_meta": {"private": SECRET}},
    }
    try:
        await send([*legal_notifications(), initialized, call(10), ping(100)])
        await receive_ids({10, 100})
        # Pipeline more input before reading the initialization response, then
        # exercise the distinct response-received/initialized-not-yet-sent phase.
        await send([initialize(1), *legal_notifications(), call(11), ping(103), initialize(4)])
        await receive_ids({1, 11, 103, 4})
        await send([*legal_notifications(), initialize(2), call(20), ping(101)])
        await receive_ids({2, 20, 101})
        await send([initialized, initialized, initialize(3), *legal_notifications(), call(30), ping(102)])
        await receive_ids({3, 30, 102})
        process.stdin.close()
        await asyncio.wait_for(process.wait(), 5)
        remaining = await process.stdout.read()
        diagnostic = (await stderr).decode(errors="replace")
        output = json.dumps(responses) + remaining.decode(errors="replace")
        assert SECRET not in output + diagnostic
        by_id = {item.get("id"): item for item in responses}
        assert all("error" in by_id[item] for item in (10, 11, 20, 2, 3, 4))
        assert all("result" in by_id[item] for item in (1, 30, 100, 101, 102, 103))
        assert process.returncode == 0
    finally:
        if process.returncode is None:
            process.kill()
            await process.wait()
        await stderr


async def test_stateless_http_notifications_do_not_leak_to_sdk_debug_logs(settings, caplog, capsys):
    from creatorbridge.server import create_http_app, create_server

    caplog.set_level(logging.DEBUG)
    async with running_http(create_http_app(create_server(settings), settings)) as url:
        async with httpx.AsyncClient(trust_env=False) as client:
            headers = {
                "Authorization": "Bearer test-mcp-token",
                "Accept": "application/json, text/event-stream",
            }
            initialized = {
                "jsonrpc": "2.0",
                "method": "notifications/initialized",
                "params": {"extra": SECRET},
            }
            for message in [*legal_notifications(), initialized, initialized]:
                response = await client.post(url, json=message, headers=headers)
                assert response.status_code == 202
                assert SECRET not in response.text
            response = await client.post(
                url, json={"jsonrpc": "2.0", "id": 1, "method": "tools/list"}, headers=headers
            )
            assert response.status_code == 200 and len(response.json()["result"]["tools"]) == 21
    captured = capsys.readouterr()
    assert SECRET not in caplog.text + captured.out + captured.err


async def test_raw_http_protocol_rejects_malformed_inputs_without_secrets(settings, caplog, capsys):
    from creatorbridge.server import create_http_app, create_server

    caplog.set_level(logging.DEBUG)
    async with running_http(create_http_app(create_server(settings), settings)) as url:
        async with httpx.AsyncClient(trust_env=False) as client:
            headers = {
                "Authorization": "Bearer test-mcp-token",
                "Accept": "application/json, text/event-stream",
            }
            for payload in malformed_messages():
                response = await client.post(url, json=payload, headers=headers)
                assert SECRET not in response.text
                assert response.status_code in (202, 400)
            response = await client.post(
                url, content='{"cookie":"' + SECRET, headers={**headers, "Content-Type": "application/json"}
            )
            assert response.status_code == 400
            assert SECRET not in response.text
    captured = capsys.readouterr()
    assert SECRET not in captured.out + captured.err + caplog.text


def test_raw_stdio_protocol_rejects_malformed_inputs_without_secrets(settings):
    messages = [json.dumps(message) for message in malformed_messages()]
    messages += [
        '{"cookie":"' + SECRET,
        json.dumps(
            {
                "jsonrpc": "2.0",
                "id": 99,
                "method": "initialize",
                "params": {
                    "protocolVersion": "2025-11-25",
                    "capabilities": {},
                    "clientInfo": {"name": "review", "version": "1"},
                },
            }
        ),
    ]
    result = subprocess.run(
        [sys.executable, "-m", "creatorbridge", "stdio"],
        input="\n".join(messages) + "\n",
        capture_output=True,
        text=True,
        encoding="utf-8",
        timeout=15,
        env=dict(
            os.environ,
            FUX_SECRET_KEY=settings.secret_key.get_secret_value(),
            FUX_DATABASE=str(settings.database),
            PYTHONPATH=os.path.abspath("src"),
        ),
    )
    assert SECRET not in result.stdout + result.stderr
    responses = [json.loads(line) for line in result.stdout.splitlines()]
    assert any(response.get("id") == 99 and "result" in response for response in responses)
    assert any("error" in response for response in responses)
    assert result.returncode == 0


@pytest.mark.parametrize("platform,field", [("douyin", "status_code"), ("xhs", "code")])
@pytest.mark.parametrize("value", [None, True, False, {}, [], "bad", 0.0, "", "0.0", "00", "-0"])
def test_invalid_business_status_is_uncertain(platform, field, value):
    with pytest.raises(PlatformError) as raised:
        check_success(platform, {field: value})
    assert raised.value.uncertain


@pytest.mark.parametrize("platform", ["douyin", "xhs"])
def test_missing_business_status_is_uncertain(platform):
    with pytest.raises(PlatformError) as raised:
        check_success(platform, {})
    assert raised.value.uncertain


@pytest.mark.parametrize("platform,field", [("douyin", "status_code"), ("xhs", "code")])
@pytest.mark.parametrize("value", [0, "0", 8, "-100"])
def test_explicit_business_status_distinguishes_success_and_rejection(platform, field, value):
    if value in (0, "0"):
        check_success(platform, {field: value})
    else:
        with pytest.raises(PlatformError) as raised:
            check_success(platform, {field: value})
        assert not raised.value.uncertain


@pytest.fixture
async def review_app(settings, creator_fixture):
    async with httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture)) as http:
        application = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        yield application
        await application.aclose()


@pytest.mark.parametrize(
    "platform,body,expected",
    [
        ("douyin", {}, "unknown"),
        ("xhs", {}, "unknown"),
        ("douyin", {"status_code": "bad"}, "unknown"),
        ("xhs", {"code": None}, "unknown"),
        ("douyin", {"status_code": 8}, "failed"),
        ("xhs", {"code": -100}, "failed"),
        ("xhs", {"result": 0, "data": {"id": "xhs-note"}}, "succeeded"),
        ("xhs", {"result": -100}, "failed"),
        ("xhs", {"result": None}, "unknown"),
    ],
)
async def test_worker_does_not_treat_missing_status_as_confirmed_rejection(
    review_app, creator_fixture, platform, body, expected
):
    app = review_app
    account = await app.bind_account(platform, SECRET)
    image = app.register_material("image", "https://media.example/a.jpg", "image")
    request = PublishInput(
        account_ids=[account["id"]],
        material_ids=[image["id"]],
        kind="image",
        title="Title",
        description="Body",
        idempotency_key="review-worker",
    )
    task = app.publish_content(request)

    def platform_response(request):
        creator_fixture.calls.append((request.url.path, json.loads(request.content)))
        return httpx.Response(200, json={"code": 200, "data": body})

    async with httpx.AsyncClient(transport=httpx.MockTransport(platform_response)) as http:
        app.clients.http = http
        await app.start()
        for _ in range(200):
            result = app.store.get_task(task["id"])
            if result["status"] not in ("queued", "running"):
                break
            await asyncio.sleep(0.01)
        assert result["status"] == expected
        if expected == "succeeded":
            assert result["jobs"][0]["result"] == {
                "platform": "xhs",
                "accepted": True,
                "content_id": "xhs-note",
            }
        await asyncio.sleep(0.03)
        assert len([path for path, _ in creator_fixture.calls if "create_" in path]) == 1
        await app.worker.aclose()


@pytest.mark.parametrize("first_failure", ["timeout", "rejected"])
async def test_confirmed_login_credentials_survive_account_failure_and_restart(
    settings, creator_fixture, first_failure
):
    confirmed_credentials = {
        "cookie": SECRET,
        "security_sdk": {"ticket": "FAKE_TICKET", "ec_privateKey": "FAKE_KEY", "ts_sign": "FAKE_SIGN"},
    }
    account_attempts = 0
    qr_polls = 0

    def platform_response(request):
        nonlocal account_attempts, qr_polls
        if request.url.path.endswith("/check_qrcode"):
            qr_polls += 1
            return httpx.Response(
                200,
                json={
                    "code": 200,
                    "data": {"message": "success", "data": {"status": "confirmed"}, **confirmed_credentials},
                },
            )
        if request.url.path.endswith("/get_creator_info"):
            account_attempts += 1
            assert json.loads(request.content)["cookie"] == SECRET
            if account_attempts == 1:
                if first_failure == "timeout":
                    raise httpx.ReadTimeout("temporary fixture timeout")
                return httpx.Response(200, json={"code": 200, "data": {"status_code": 8}})
        return creator_fixture(request)

    async with httpx.AsyncClient(transport=httpx.MockTransport(platform_response)) as http:
        app = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        login = await app.login_start("douyin")
        with pytest.raises(PlatformError):
            await app.login_poll(login["login_id"])
        assert app.store.list_accounts() == []
        assert app.store.get_login(login["login_id"])["status"] == "account_pending"
        await app.aclose()
        reopened = Application(
            settings,
            Store(settings.database, settings.secret_key.get_secret_value()),
            CreatorClients(settings, http=http),
        )
        try:
            # QR expiry must not discard a login that the platform already confirmed.
            state = reopened.store.login_state(login["login_id"])
            state["deadline"] = 0
            reopened.store.update_login(login["login_id"], "account_pending", state)
            result = await reopened.login_poll(login["login_id"])
            assert result["status"] == "confirmed"
            assert reopened.store.account_credentials(result["account"]["id"]) == confirmed_credentials
            assert qr_polls == 1 and account_attempts == 2
            assert SECRET not in json.dumps(result)
            assert SECRET.encode() not in settings.database.read_bytes()
        finally:
            await reopened.aclose()


async def test_idempotent_publish_recovers_original_task_after_account_expires(review_app, creator_fixture):
    app = review_app
    account = await app.bind_account("xhs", SECRET)
    image = app.register_material("image", "https://media.example/a.jpg", "image")
    request = PublishInput(
        account_ids=[account["id"]],
        material_ids=[image["id"]],
        kind="image",
        title="Title",
        description="Body",
        idempotency_key="lost-response",
    )
    task = app.publish_content(request)
    await app.start()
    for _ in range(200):
        if app.store.get_task(task["id"])["status"] == "succeeded":
            break
        await asyncio.sleep(0.01)
    app.store.set_account_status(account["id"], "needs_login")
    assert app.publish_content(request)["id"] == task["id"]
    with pytest.raises(DomainError) as conflict:
        app.publish_content(request.model_copy(update={"title": "different"}))
    assert conflict.value.code == "idempotency_conflict"
    with pytest.raises(DomainError) as new:
        app.publish_content(request.model_copy(update={"idempotency_key": "new-request"}))
    assert new.value.code == "account_needs_login"
    await asyncio.sleep(0.03)
    assert len([path for path, _ in creator_fixture.calls if "create_" in path]) == 1


@pytest.mark.parametrize("same_payload", [True, False])
def test_concurrent_task_creation_keeps_atomic_idempotency_check(settings, same_payload):
    store = Store(settings.database, settings.secret_key.get_secret_value())
    account = store.save_account("xhs", "fixture", "Fixture", {"cookie": SECRET})
    payload = {"account_ids": [account["id"]], "title": "Title"}
    barrier = threading.Barrier(2)

    def submit(title):
        from creatorbridge.identity import local_principal, principal_scope

        with principal_scope(local_principal()):
            return submit_scoped(title)

    def submit_scoped(title):
        connection = Store(settings.database, settings.secret_key.get_secret_value())
        try:
            request = {**payload, "title": title}
            assert connection.find_task(request, "concurrent") is None
            barrier.wait(timeout=5)
            try:
                return connection.create_task(request, "concurrent")["id"]
            except DomainError as error:
                return error.code
        finally:
            connection.close()

    try:
        with ThreadPoolExecutor(max_workers=2) as executor:
            results = list(executor.map(submit, ["Title", "Title" if same_payload else "Other"]))
        if same_payload:
            assert len(set(results)) == 1
        else:
            assert results.count("idempotency_conflict") == 1
        job = store.claim_job()
        assert job is not None and job["task_id"] in results
        assert store.claim_job() is None
    finally:
        store.close()
