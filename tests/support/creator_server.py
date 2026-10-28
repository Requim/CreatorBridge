"""Contract fixture: real creator FastAPI adapters, substituted business operations.

Run in each creator repository's OWN interpreter to keep applications packages apart.
This script never contacts a social platform or downloads media.
"""

import argparse
import sys
from pathlib import Path
from types import SimpleNamespace

parser = argparse.ArgumentParser()
parser.add_argument("--repo", required=True)
parser.add_argument("--platform", choices=["douyin", "xhs"], required=True)
parser.add_argument("--port", type=int, required=True)
args = parser.parse_args()
sys.path.insert(0, str(Path(args.repo).resolve()))

from applications.config import Settings  # noqa: E402
from applications.web import create_app  # noqa: E402


async def noop():
    pass


class Operations:
    def __init__(self, *args, **kwargs):
        pass

    async def creator_info(self, model):
        return {"status_code": 0, "user": {"uid": "contract-dy", "nickname": "Contract Douyin"}}

    async def personal_info(self, model):
        return {"success": True, "code": 0, "data": {"userId": "contract-xhs", "nickname": "Contract XHS"}}

    async def me_v2(self, model):
        return {
            "success": True,
            "code": 0,
            "data": {"user_id": "contract-xhs", "nickname": "Contract XHS", "guest": False},
        }

    async def search_hash_tag(self, model):
        return {"status_code": 0, "data": [{"id": "topic-dy", "name": model.keyword}]}

    async def get_topic_list(self, model):
        return {"success": True, "code": 0, "data": {"topic": [{"id": "topic-xhs", "name": model.keyword}]}}

    async def create_images(self, model, uploads):
        assert model.description == "Body with spaces"
        assert model.images == ["https://media.example/photo.jpg"]
        return {"status_code": 0, "aweme_id": "contract-dy-note"}

    async def create_image_note(self, model, files):
        assert model.desc == "Body with spaces"
        assert model.images == ["https://media.example/photo.jpg"]
        return {"success": True, "code": 0, "data": {"id": "contract-xhs-note"}}

    async def create_vod(self, model, uploads):
        assert model.video == "https://media.example/video.mp4"
        assert model.upload_poster == "https://media.example/photo.jpg"
        return {"status_code": 0, "aweme_id": "contract-dy-video"}

    async def create_vod_note(self, model, files):
        assert model.video == ["https://media.example/video.mp4"]
        assert model.cover == ["https://media.example/photo.jpg"]
        return {"success": True, "code": 0, "data": {"id": "contract-xhs-video"}}


settings = Settings(_env_file=None, api_pwd="contract-api-password")
runtime = SimpleNamespace(settings=settings, start=noop, aclose=noop)
if args.platform == "douyin":
    from applications.src.douyin.views import get_service

    app = create_app(settings=settings, resources=runtime)
    app.dependency_overrides[get_service] = lambda: Operations()
else:
    from applications.src.xhs import views

    views.XhsService = Operations
    app = create_app(settings=settings, runtime=runtime)

if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="127.0.0.1", port=args.port, log_level="error", access_log=False)
