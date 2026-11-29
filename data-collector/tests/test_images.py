import io

import httpx
import pytest
from PIL import Image

from collector.config import CrawlerSettings, StorageSettings
from collector.storage.budget import DiskBudget
from collector.storage.images import ImageStore
from collector.storage.state import CrawlState
from collector.util.errors import SourceLimited, StorageLimit
from collector.util.events import Events


def binary_image():
    data = io.BytesIO()
    Image.new("RGB", (32, 24), "blue").save(data, "PNG")
    return data.getvalue()


def create_store(tmp_path, transport):
    state = CrawlState(tmp_path)
    state.close()
    storage = StorageSettings(min_free_gb=0)
    crawler = CrawlerSettings(retry_base_seconds=0.001)
    client = httpx.AsyncClient(transport=httpx.MockTransport(transport))
    store = ImageStore(tmp_path, storage, crawler, DiskBudget(tmp_path, storage), Events(tmp_path), client)
    return store, client


async def test_binary_download_hash_dedup_and_url_cache(tmp_path):
    calls = []
    data = binary_image()
    def handler(request):
        calls.append(str(request.url))
        return httpx.Response(200, content=data, headers={"content-type": "image/png"})
    store, client = create_store(tmp_path, handler)
    images = await store.collect("shopee", ["https://cdn.susercontent.com/a.png", "https://cdn.susercontent.com/b.png"], "products", ["susercontent.com"])
    assert len(images) == 2
    assert images[0]["sha256"] == images[1]["sha256"]
    assert images[0]["localPath"] == images[1]["localPath"]
    assert images[0]["width"] == 32 and images[0]["height"] == 24
    assert (tmp_path / images[0]["localPath"]).read_bytes() == data
    assert len(list((tmp_path / "images").rglob("*.png"))) == 1
    await store.download("shopee", "https://cdn.susercontent.com/a.png", "products", ["susercontent.com"])
    assert len(calls) == 2
    assert dict(store.db.execute("SELECT key,value FROM metrics"))["duplicates_skipped"] == 1
    assert not list((tmp_path / "images").rglob("*.part"))
    assert store.budget.reserved == {}
    await store.close()
    await client.aclose()


@pytest.mark.parametrize("data,content_type", [(b"<html>Sign in</html>", "text/html"), (b"broken-image", "image/jpeg"), (b"", "image/png")])
async def test_invalid_images_not_saved(tmp_path, data, content_type):
    store, client = create_store(tmp_path, lambda request: httpx.Response(200, content=data, headers={"content-type": content_type}))
    assert await store.download("shopee", "https://cdn.susercontent.com/bad", "products", ["susercontent.com"]) is None
    assert store.db.execute("SELECT COUNT(*) FROM images").fetchone()[0] == 0
    await store.close()
    await client.aclose()


async def test_image_rate_limit_pauses_without_retry_bypass(tmp_path):
    calls = []
    def handler(request):
        calls.append(request)
        return httpx.Response(429)
    store, client = create_store(tmp_path, handler)
    with pytest.raises(SourceLimited):
        await store.download("shopee", "https://cdn.susercontent.com/a", "products", ["susercontent.com"])
    assert len(calls) == 1
    await store.close()
    await client.aclose()


async def test_disallowed_redirect_not_fetched(tmp_path):
    calls = []
    def handler(request):
        calls.append(request)
        return httpx.Response(302, headers={"location": "https://127.0.0.1/private"})
    store, client = create_store(tmp_path, handler)
    assert await store.download("shopee", "https://cdn.susercontent.com/a", "products", ["susercontent.com"]) is None
    assert len(calls) == 1
    await store.close()
    await client.aclose()


def test_storage_limit_including_concurrent_reservations(tmp_path):
    settings = StorageSettings(max_disk_gb=0.000001, min_free_gb=0)
    budget = DiskBudget(tmp_path, settings)
    budget.reserve("a", 600)
    with pytest.raises(StorageLimit):
        budget.reserve("b", 600)
    assert budget.reserved["a"] == 600
