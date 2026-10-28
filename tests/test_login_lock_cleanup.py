import pytest

from creatorbridge.errors import DomainError
from test_web import application_for


async def test_unknown_login_ids_do_not_allocate_permanent_locks(settings, creator_fixture):
    app = application_for(settings, creator_fixture)
    try:
        for index in range(25):
            with pytest.raises(DomainError) as error:
                await app.login_poll(f"unknown-{index}")
            assert error.value.code == "not_found"
        assert len(app.logins._locks) == 0
    finally:
        await app.aclose()
