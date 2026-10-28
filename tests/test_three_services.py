"""Actual MCP -> actual two FastAPI HTTP adapters; creator business is substituted."""

import asyncio
import os
import socket
import subprocess
import sys
from contextlib import asynccontextmanager
from pathlib import Path

import httpx
import pytest
from mcp import ClientSession
from mcp.client.streamable_http import streamable_http_client

from test_mcp import running_http

ROOT = Path(__file__).resolve().parents[1]
REPOS = {
    "douyin": Path(os.environ.get("FUX_TEST_DOUYIN_REPO", ROOT.parent / "MoreCreator_by_douyin_v260418")),
    "xhs": Path(os.environ.get("FUX_TEST_XHS_REPO", ROOT.parent / "MoreCreator_By_xhs")),
}


@asynccontextmanager
async def creator_process(platform, temp):
    repo = REPOS[platform]
    interpreter = repo / ".venv" / ("Scripts/python.exe" if sys.platform == "win32" else "bin/python")
    if not interpreter.is_file():
        pytest.skip(f"Integration requires sibling {platform} .venv; see docs/testing.md")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    args = [
        str(interpreter),
        str(ROOT / "tests/support/creator_server.py"),
        "--repo",
        str(repo),
        "--platform",
        platform,
        "--port",
        str(port),
    ]
    with (temp / f"{platform}.log").open("w", encoding="utf-8") as log:
        process = subprocess.Popen(
            args, cwd=temp, stdout=log, stderr=log, env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1")
        )
        try:
            async with httpx.AsyncClient(trust_env=False) as client:
                for _ in range(300):
                    if process.poll() is not None:
                        pytest.fail(
                            f"Creator fixture {platform} exited: {(temp / f'{platform}.log').read_text(encoding='utf-8')}"
                        )
                    try:
                        if (await client.get(f"http://127.0.0.1:{port}/openapi.json")).status_code == 200:
                            break
                    except httpx.HTTPError:
                        pass
                    await asyncio.sleep(0.02)
                else:
                    pytest.fail(f"Creator fixture {platform} did not start")
            yield f"http://127.0.0.1:{port}"
        finally:
            process.terminate()
            try:
                await asyncio.to_thread(process.wait, 5)
            except subprocess.TimeoutExpired:
                process.kill()
                await asyncio.to_thread(process.wait, 5)


async def test_mcp_to_two_real_fastapi_adapters(settings, tmp_path):
    from creatorbridge.server import create_http_app, create_server

    async with creator_process("douyin", tmp_path) as dy, creator_process("xhs", tmp_path) as xhs:
        settings.douyin_url, settings.xhs_url = dy, xhs
        from pydantic import SecretStr

        settings.douyin_password = settings.xhs_password = SecretStr("contract-api-password")
        async with running_http(create_http_app(create_server(settings), settings)) as url:
            async with httpx.AsyncClient(
                headers={"Authorization": "Bearer test-mcp-token"}, trust_env=False
            ) as http:
                async with streamable_http_client(url, http_client=http) as (read, write, _):
                    async with ClientSession(read, write) as session:
                        await session.initialize()

                        async def call(name, body):
                            result = await session.call_tool(name, body)
                            assert not result.isError, result.model_dump_json()
                            return result.structuredContent

                        accounts = [
                            await call("bind_account", {"platform": p, "cookie": "contract-cookie"})
                            for p in ("douyin", "xhs")
                        ]
                        for account in accounts:
                            topics = await call(
                                "search_topics", {"account_id": account["id"], "keyword": "test topic"}
                            )
                            assert topics["topics"][0]["name"] == "test topic"
                        image = await call(
                            "register_material",
                            {"name": "Photo", "url": "https://media.example/photo.jpg", "kind": "image"},
                        )
                        video = await call(
                            "register_material",
                            {"name": "Video", "url": "https://media.example/video.mp4", "kind": "video"},
                        )
                        for kind, material in (("image", image), ("video", video)):
                            payload = {
                                "account_ids": [a["id"] for a in accounts],
                                "material_ids": [material["id"]],
                                "kind": kind,
                                "title": "Title",
                                "description": "Body with spaces",
                                "idempotency_key": "three-services-" + kind,
                            }
                            if kind == "video":
                                payload["cover_material_id"] = image["id"]
                            task = await call("publish_content", {"request": payload})
                            for _ in range(200):
                                result = await call("get_task", {"task_id": task["id"]})
                                if result["status"] not in ("queued", "running"):
                                    break
                                await asyncio.sleep(0.01)
                            assert result["status"] == "succeeded", result
                            assert len(result["jobs"]) == 2
                            assert all(
                                j["result"]["content_id"].startswith("contract-") for j in result["jobs"]
                            )
