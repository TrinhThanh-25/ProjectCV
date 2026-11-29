from types import SimpleNamespace
from unittest.mock import AsyncMock

import pytest
from pydantic import ValidationError
from playwright.async_api import TimeoutError as PlaywrightTimeout

from collector.config import CrawlerSettings
from collector.runner import Runner
from collector.sources.tiki.source import TikiSource
from collector.util.errors import SourceLimited
from test_runner import ROOT, fixture_runner
from test_tiki_reviews import URL, review_html


def test_product_pacing_is_optional_validated_and_independent():
    settings = CrawlerSettings(request_delay_min_ms=123, request_delay_max_ms=456)
    assert settings.product_delay_range() == (123, 456)
    settings = CrawlerSettings(product_delay_min_ms=0, product_delay_max_ms=0)
    assert settings.product_delay_range() == (0, 0)
    assert settings.review_delay_range() == (1000, 3000)
    for fields in ({'product_delay_min_ms': -1}, {'product_delay_min_ms': 30, 'product_delay_max_ms': 20}):
        with pytest.raises(ValidationError):
            CrawlerSettings(**fields)


async def navigation_fixture(tmp_path, monkeypatch, url=URL):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.settings.crawler.product_delay_min_ms = 0
    runner.settings.crawler.product_delay_max_ms = 0
    runner.settings.crawler.request_delay_min_ms = 1000
    runner.settings.crawler.request_delay_max_ms = 2000
    runner.settings.crawler.adaptive_product_render = True
    runner.settings.crawler.render_wait_ms = 0
    runner.settings.crawler.scroll_steps = 0
    runner.settings.crawl.collect_reviews = True
    runner._backoff = AsyncMock()
    runner.robots.allowed = AsyncMock(return_value=True)
    runner.robots.pace = AsyncMock()
    monkeypatch.setattr('collector.runner.page_obstacle', AsyncMock(return_value=None))
    monkeypatch.setattr('collector.sources.tiki.dialogs.acknowledge_product_information', AsyncMock(return_value=False))
    monkeypatch.setattr('collector.runner.random.uniform', lambda low, high: (low + high) / 2)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    page = SimpleNamespace(url=url, goto=AsyncMock(return_value=SimpleNamespace(status=200)),
                           content=AsyncMock(return_value=review_html()), evaluate=AsyncMock())
    return runner, source, page


@pytest.mark.parametrize('url, expected', [(URL, 0), ('https://tiki.vn/search?q=test', 1.5)])
async def test_zero_delay_only_applies_to_tiki_products(tmp_path, monkeypatch, url, expected):
    runner, source, page = await navigation_fixture(tmp_path, monkeypatch, url)
    try:
        assert (await Runner._navigate(runner, page, url, source))[0] == review_html()
        runner.robots.pace.assert_awaited_once_with(url, expected)
        runner.robots.allowed.assert_awaited()
    finally:
        await runner.close()


async def test_fast_product_load_retains_timeout_retry_and_backoff(tmp_path, monkeypatch):
    runner, source, page = await navigation_fixture(tmp_path, monkeypatch)
    page.goto.side_effect = [PlaywrightTimeout('Temporary timeout'), SimpleNamespace(status=200)]
    try:
        assert (await Runner._navigate(runner, page, URL, source))[0] == review_html()
        assert page.goto.await_count == 2
        runner._backoff.assert_awaited_once_with(0)
        assert all(call.args == (URL, 0) for call in runner.robots.pace.await_args_list)
    finally:
        await runner.close()


@pytest.mark.parametrize('status', [403, 429])
async def test_zero_product_delay_does_not_bypass_access_limits(tmp_path, monkeypatch, status):
    runner, source, page = await navigation_fixture(tmp_path, monkeypatch)
    page.goto.return_value = SimpleNamespace(status=status)
    try:
        with pytest.raises(SourceLimited):
            await Runner._navigate(runner, page, URL, source)
        assert page.goto.await_count == 1
        page.content.assert_not_awaited()
    finally:
        await runner.close()
