import io
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock
from playwright.async_api import TimeoutError as PlaywrightTimeout

import httpx
import pytest
from bs4 import BeautifulSoup
from PIL import Image

from collector.config import load_settings
from collector.reports import report, validate
from collector.runner import Runner
from collector.sources.shopee.source import ShopeeSource
from collector.storage.images import ImageStore
from collector.util.errors import CollectorPaused


ROOT = Path(__file__).resolve().parents[1]


async def fixture_runner(tmp_path):
    settings = load_settings(ROOT / "config/settings.yaml")
    settings.storage.dataset_dir = tmp_path
    settings.storage.min_free_gb = 0
    runner = Runner(settings, ROOT / "config/selectors")
    await runner.images.close()
    binary = io.BytesIO()
    Image.new("RGB", (8, 8), "green").save(binary, "PNG")
    client = httpx.AsyncClient(transport=httpx.MockTransport(lambda request: httpx.Response(200, content=binary.getvalue(), headers={"content-type": "image/png"})))
    runner.images = ImageStore(tmp_path, settings.storage, settings.crawler, runner.budget, runner.events, client)
    runner.images.owns_client = True
    source = ShopeeSource(settings.sources["shopee"], ROOT / "config/selectors/shopee.yaml")
    locator = MagicMock()
    locator.count = AsyncMock(return_value=0)
    locator.filter.return_value.first.wait_for = AsyncMock(side_effect=PlaywrightTimeout('No UI in fixture'))
    page = SimpleNamespace(url="", locator=MagicMock(return_value=locator))
    content = BeautifulSoup((ROOT / "tests/fixtures/shopee_product.html").read_text(encoding="utf-8"), "html.parser")
    for node in content.select("a:not([data-testid='shop-link'])"):
        node.decompose()
    product_html = str(content)
    shop_html = (ROOT / "tests/fixtures/shopee_shop.html").read_text(encoding="utf-8").replace('<a href="/product/100/201">Product</a>', "")

    async def navigate(page, url, source):
        page.url = url
        return (shop_html if "/shop/" in url else product_html), None

    runner._navigate = navigate
    return runner, source, page


async def test_pipeline_hundred_products_images_shop_integrity_and_resume(tmp_path):
    runner, source, page = await fixture_runner(tmp_path)
    for index in range(1, 101):
        runner.state.enqueue("shopee", f"https://shopee.vn/product/100/{index}", "product")
    await runner._source(page, source, None, None)
    assert validate(tmp_path)["valid"]
    result = report(tmp_path, {"products": 200000})
    assert result["totalReal"]["products"] == 100
    assert result["totalReal"]["shops"] == 1
    assert result["imageCoverage"]["productsWithOneRealImage"] == 100
    assert result["images"]["unique"] == 1
    assert not result["syntheticCatalogEligible"]
    runner.state.recover("shopee")
    await runner._source(page, source, None, None)
    assert report(tmp_path, {})["totalReal"]["products"] == 100
    await runner.close()


async def test_test_limit_is_pause_not_exhaustion(tmp_path):
    runner, source, page = await fixture_runner(tmp_path)
    for index in range(1, 3):
        runner.state.enqueue("shopee", f"https://shopee.vn/product/100/{index}", "product")
    await runner._source(page, source, 1, None)
    assert runner.state.db.execute("SELECT status FROM source_state WHERE source='shopee'").fetchone()[0] == "PAUSED"
    assert runner.state.db.execute("SELECT COUNT(*) FROM queue WHERE status='PENDING'").fetchone()[0] > 0
    assert not report(tmp_path, {})["syntheticCatalogEligible"]
    await runner.close()


async def test_interruption_returns_inflight_url_to_pending(tmp_path):
    runner, source, page = await fixture_runner(tmp_path)
    runner.state.enqueue("shopee", "https://shopee.vn/product/100/201", "product")

    async def paused(*args):
        raise CollectorPaused("LOGIN_REQUIRED")

    runner._navigate = paused
    with pytest.raises(CollectorPaused):
        await runner._source(page, source, None, None)
    assert runner.state.db.execute("SELECT status FROM queue").fetchone()[0] == "PENDING"
    assert runner.state.counts() == []
    await runner.close()


async def test_tiki_bundle_resume_keeps_categories_shop_variants_and_product(tmp_path):
    from collector.sources.tiki.source import TikiSource
    from collector.reports import audit_tiki_privacy
    from collector.util.errors import SourceLimited
    from test_tiki import catalog_page

    runner, _, page = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources["tiki"], ROOT / "config/selectors/tiki.yaml")
    runner.state.enqueue("tiki", "https://tiki.vn/camera-p500.html", "product")

    async def navigate(page, url, source):
        page.url = url
        return catalog_page(), None

    runner._navigate = navigate
    original = runner._persist

    async def interrupted(source, kind, raw, record):
        if kind == "products":
            raise SourceLimited("IMAGE_HTTP_429")
        return await original(source, kind, raw, record)

    runner._persist = interrupted
    with pytest.raises(SourceLimited):
        await runner._source(page, source, 1, None)
    assert not runner.state.exists("tiki", "products", "500")
    assert runner.state.exists("tiki", "variants", "500:501")
    runner._persist = original
    await runner._source(page, source, 1, None)
    assert runner.state.exists("tiki", "products", "500")
    assert validate(tmp_path)["valid"]
    assert audit_tiki_privacy(tmp_path)["valid"]
    counts = report(tmp_path, {})["totalReal"]
    assert counts == {"categories": 2, "products": 1, "shops": 1, "variants": 1}
    await runner.close()


async def test_tiki_non_catalog_navigation_and_redirect_are_skipped_before_captcha(tmp_path, monkeypatch):
    from collector.sources.tiki.source import TikiSource
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources["tiki"], ROOT / "config/selectors/tiki.yaml")
    page = SimpleNamespace(url="https://tiki.vn/", goto=AsyncMock())
    assert await Runner._navigate(runner, page, "https://tuyendung.tiki.vn/", source) == (None, "NON_CATALOG_HOST")
    page.goto.assert_not_called()
    runner.robots.allowed = AsyncMock(return_value=True)
    runner.robots.pace = AsyncMock()

    async def redirected(*args, **kwargs):
        page.url = "https://tuyendung.tiki.vn/"
        return SimpleNamespace(status=200)

    page.goto = AsyncMock(side_effect=redirected)
    obstacle = AsyncMock(side_effect=AssertionError("Career reCAPTCHA must not be treated as a catalog challenge"))
    monkeypatch.setattr("collector.runner.page_obstacle", obstacle)
    assert await Runner._navigate(runner, page, "https://tiki.vn/", source) == (None, "NON_CATALOG_REDIRECT")
    obstacle.assert_not_called()
    await runner.close()
