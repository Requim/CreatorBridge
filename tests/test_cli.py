import asyncio
import os
import socket
import subprocess
import sys

import httpx


async def test_cli_direct_server_ignores_spoofed_proxy_headers(settings):
    # Exercise the production CLI's Uvicorn policy, not a test-only ASGI runner.
    sock = socket.socket()
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
    sock.close()
    env = dict(
        os.environ,
        PYTHONPATH=os.path.abspath("src"),
        CREATORBRIDGE_SECRET_KEY=settings.secret_key.get_secret_value(),
        CREATORBRIDGE_DATABASE=str(settings.database),
        CREATORBRIDGE_PORT=str(port),
        CREATORBRIDGE_TRUSTED_PROXY_IPS="",
    )
    process = subprocess.Popen(
        [sys.executable, "-m", "creatorbridge", "http"],
        env=env,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
    )
    try:
        async with httpx.AsyncClient(base_url=f"http://127.0.0.1:{port}", trust_env=False) as client:
            for _ in range(100):
                assert process.poll() is None, "CLI failed to start"
                try:
                    if (await client.get("/")).status_code == 200:
                        break
                except httpx.ConnectError:
                    pass
                await asyncio.sleep(0.05)
            else:
                raise AssertionError("CLI startup timed out")
            for _ in range(10):
                assert (
                    await client.post("/api/auth/login", json={"username": "missing", "password": "wrong"})
                ).status_code == 401
            for address in ("203.0.113.1", "203.0.113.2"):
                result = await client.post(
                    "/api/auth/login",
                    json={"username": "missing", "password": "wrong"},
                    headers={"X-Forwarded-For": address},
                )
                assert result.status_code == 429
    finally:
        process.terminate()
        await asyncio.to_thread(process.wait, 5)
