import httpx
import pytest


@pytest.fixture
async def clients(settings, creator_fixture):
    from creatorbridge.platforms import CreatorClients

    async with httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture)) as http:
        yield CreatorClients(settings, http=http)


@pytest.mark.parametrize("platform,expected", [("douyin", "dy-user"), ("xhs", "xhs-user")])
async def test_account_profile_requires_actual_platform_success(clients, creator_fixture, platform, expected):
    from creatorbridge.errors import PlatformError

    profile = await clients.account_info(platform, {"cookie": "private-cookie"})
    assert profile["external_id"] == expected
    assert "cookie" not in profile
    creator_fixture.reject_accounts = True
    with pytest.raises(PlatformError):
        await clients.account_info(platform, {"cookie": "private-cookie"})


@pytest.mark.parametrize(
    "platform,path,text_field",
    [
        ("douyin", "/api/douyin/create_note", "description"),
        ("xhs", "/api/xhs/create_images_note", "desc"),
    ],
)
async def test_image_publish_mapping_preserves_text_and_does_not_mix_platform_fields(
    clients, creator_fixture, platform, path, text_field
):
    result = await clients.publish(
        platform,
        {"cookie": "private"},
        {
            "kind": "image",
            "title": "A title",
            "description": "body with spaces",
        },
        [{"kind": "image", "url": "https://media.example/a.jpg"}],
    )
    actual_path, body = creator_fixture.calls[-1]
    assert actual_path == path
    assert body[text_field] == "body with spaces"
    assert body["images"] == ["https://media.example/a.jpg"]
    assert "cookie" not in str(result)
    assert ("desc" in body) == (platform == "xhs")
    assert ("description" in body) == (platform == "douyin")


async def test_douyin_video_requires_cover_and_security_fields_are_server_side(clients, creator_fixture):
    from creatorbridge.errors import DomainError

    payload = {"kind": "video", "title": "Title", "description": "Body"}
    material = [{"kind": "video", "url": "https://media.example/video.mp4"}]
    with pytest.raises(DomainError, match="封面"):
        await clients.publish("douyin", {"cookie": "private"}, payload, material)
    await clients.publish(
        "douyin",
        {"cookie": "private", "security_sdk": {"ec_privateKey": "key", "ticket": "ticket", "ts_sign": "sig"}},
        payload,
        material,
        "https://media.example/cover.jpg",
    )
    path, body = creator_fixture.calls[-1]
    assert path == "/api/douyin/create_vod"
    assert body["upload_poster"] == "https://media.example/cover.jpg"
    assert body["ec_privateKey"] == "key"


async def test_platform_password_is_sent_but_never_returned(settings, creator_fixture):
    from creatorbridge.platforms import CreatorClients

    configured = settings.model_copy(
        update={"douyin_password": __import__("pydantic").SecretStr("platform-password")}
    )
    async with httpx.AsyncClient(transport=httpx.MockTransport(creator_fixture)) as http:
        client = CreatorClients(configured, http=http)
        profile = await client.account_info("douyin", {"cookie": "secret"})
    assert creator_fixture.calls[-1][1]["pwd"] == "platform-password"
    assert "platform-password" not in str(profile)


async def test_timeout_is_unknown_and_raw_error_is_not_exposed(clients, creator_fixture):
    from creatorbridge.errors import PlatformError

    creator_fixture.publish_timeout = True
    with pytest.raises(PlatformError) as error:
        await clients.publish(
            "xhs",
            {"cookie": "private"},
            {"kind": "image", "title": "Title", "description": "Body"},
            [{"url": "https://example.com/a.jpg"}],
        )
    assert error.value.uncertain
    assert "SECRET" not in str(error.value)


@pytest.mark.parametrize("kind", ["image", "video"])
@pytest.mark.parametrize("status", [0, "0"])
@pytest.mark.parametrize("status_field", ["result", "code"])
async def test_xhs_publish_accepts_publish_and_legacy_status_fields(settings, kind, status, status_field):
    from creatorbridge.platforms import CreatorClients

    def published(request):
        assert request.url.path == (
            "/api/xhs/create_images_note" if kind == "image" else "/api/xhs/create_note"
        )
        return httpx.Response(
            200,
            json={"code": 200, "data": {status_field: status, "msg": "成功", "data": {"id": "xhs-note"}}},
        )

    async with httpx.AsyncClient(transport=httpx.MockTransport(published)) as http:
        result = await CreatorClients(settings, http=http).publish(
            "xhs",
            {"cookie": "private"},
            {"kind": kind, "title": "Title", "description": "Body"},
            [{"url": "https://media.example/material"}],
        )
    assert result == {"platform": "xhs", "accepted": True, "content_id": "xhs-note"}


@pytest.mark.parametrize(
    "response,uncertain",
    [
        ({"result": -1}, False),
        ({"result": "-100"}, False),
        ({"result": True}, True),
        ({"result": None}, True),
        ({"result": "bad"}, True),
        ({"result": 0, "success": False}, False),
        ({"result": 0, "code": -100}, False),
        ({"result": -100, "code": 0}, False),
        ({"result": 0, "code": None}, True),
        ({"success": True, "data": {"id": "xhs-note"}}, True),
    ],
)
async def test_xhs_publish_does_not_ignore_rejections_or_invalid_status(settings, response, uncertain):
    from creatorbridge.errors import PlatformError
    from creatorbridge.platforms import CreatorClients

    async with httpx.AsyncClient(
        transport=httpx.MockTransport(
            lambda request: httpx.Response(200, json={"code": 200, "data": response})
        )
    ) as http:
        with pytest.raises(PlatformError) as raised:
            await CreatorClients(settings, http=http).publish(
                "xhs",
                {"cookie": "private"},
                {"kind": "image", "title": "Title", "description": "Body"},
                [{"url": "https://media.example/a.jpg"}],
            )
    assert raised.value.uncertain == uncertain
