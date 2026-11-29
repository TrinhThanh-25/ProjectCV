import asyncio
import json
from types import SimpleNamespace
from unittest.mock import AsyncMock

import httpx
import pytest

from collector.runner import Runner
from collector.sources.tiki.source import TikiSource
from collector.storage.jsonl import JsonlStore, iter_jsonl
from collector.storage.state import CrawlState
from collector.util.errors import SourceLimited
from collector.util.errors import CollectorPaused
from playwright.async_api import Error
from collector.util.events import Events
from test_images import binary_image, create_store
from test_runner import ROOT, fixture_runner
from test_tiki_reviews import URL, review_html


async def test_deferred_images_do_not_block_records_and_resume(tmp_path):
    gate = asyncio.Event()
    started = asyncio.Event()
    calls = []
    async def handler(request):
        calls.append(str(request.url))
        started.set()
        await gate.wait()
        return httpx.Response(200, content=binary_image(), headers={'content-type': 'image/png'})
    store, client = create_store(tmp_path, handler)
    url = 'https://cdn.susercontent.com/a.png'
    assert await store.enqueue('shopee', [url, url], 'products', ['susercontent.com']) == []
    state = CrawlState(tmp_path)
    record = {'source': 'SHOPEE', 'sourceId': '1', 'images': [{'sourceUrl': url, 'imagePosition': 3}]}
    assert JsonlStore(state).append('shopee', 'products', '1', record, record)
    await started.wait()
    assert state.exists('shopee', 'products', '1')
    await store.close()
    await client.aclose()
    state.close()
    gate.set()
    store, client = create_store(tmp_path, handler)
    await store.drain()
    assert store.pending_count() == 0
    assert len(calls) == 2  # Interrupted request plus the resumed download.
    resolved = list(iter_jsonl(tmp_path, 'products'))[0]['images'][0]
    assert resolved['imagePosition'] == 3
    assert (tmp_path / resolved['localPath']).exists()
    await store.enqueue('shopee', [url], 'products', ['susercontent.com'])
    await store.drain()
    assert len(calls) == 2
    await store.close()
    await client.aclose()


async def test_background_image_concurrency_and_rate_limit(tmp_path):
    active = 0
    peak = 0
    calls = []
    async def handler(request):
        nonlocal active, peak
        active += 1
        peak = max(peak, active)
        calls.append(str(request.url))
        await asyncio.sleep(0.01)
        active -= 1
        return httpx.Response(200, content=binary_image(), headers={'content-type': 'image/png'})
    store, client = create_store(tmp_path, handler)
    store.crawler.image_concurrency = 4
    await store.enqueue('tiki', [f'https://salt.tikicdn.com/ts/product/{n}.jpg' for n in range(10)], 'products', ['tikicdn.com'])
    await store.drain()
    assert peak == 4 and len(calls) == 10
    await store.close()
    await client.aclose()
    limited = tmp_path / 'limited'
    limited.mkdir()
    store, client = create_store(limited, lambda request: httpx.Response(429))
    store.crawler.image_concurrency = 1
    await store.enqueue('tiki', ['https://salt.tikicdn.com/ts/product/a.jpg'], 'products', ['tikicdn.com'])
    with pytest.raises(SourceLimited):
        await store.drain()
    assert store.pending_count() == 1
    with pytest.raises(SourceLimited):
        await store.enqueue('tiki', ['https://salt.tikicdn.com/ts/product/b.jpg'], 'products', ['tikicdn.com'])
    await store.close()
    await client.aclose()


@pytest.mark.parametrize('complete', [True, False])
async def test_adaptive_render_requires_product_and_reviews(tmp_path, monkeypatch, complete):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.settings.crawler.adaptive_product_render = True
    runner.settings.crawler.scroll_steps = 3
    runner.settings.crawler.render_wait_ms = 0
    runner.settings.crawl.collect_reviews = True
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    content = review_html() if complete else '<h1>Loading</h1>'
    page = SimpleNamespace(url=URL, goto=AsyncMock(return_value=SimpleNamespace(status=200)),
                           content=AsyncMock(return_value=content), evaluate=AsyncMock())
    runner.robots.allowed = AsyncMock(return_value=True)
    runner.robots.pace = AsyncMock()
    monkeypatch.setattr('collector.runner.page_obstacle', AsyncMock(return_value=None))
    monkeypatch.setattr('collector.sources.tiki.dialogs.acknowledge_product_information', AsyncMock(return_value=False))
    assert (await Runner._navigate(runner, page, URL, source))[0] == content
    assert page.evaluate.await_count == (0 if complete else 3)
    assert runner.robots.pace.await_count == 1
    await runner.close()


def test_progress_logs_are_aggregated_without_losing_counts(tmp_path):
    events = Events(tmp_path)
    for _ in range(123):
        events.emit('RECORD_COLLECTED', source='tiki', kind='products', inserted=True)
    events.flush()
    records = [json.loads(line) for line in (tmp_path / 'metadata/crawl_sessions.jsonl').read_text().splitlines()]
    assert len(records) == 2 and sum(row['count'] for row in records) == 123


@pytest.mark.parametrize('snapshot_index', [0, 1])
async def test_navigation_race_retries_full_public_navigation(tmp_path, monkeypatch, snapshot_index):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.settings.crawler.adaptive_product_render = True
    runner.settings.crawl.collect_reviews = True
    runner.settings.crawler.retry_attempts = 2
    runner._backoff = AsyncMock()
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    content = review_html()
    snapshots = [content] * snapshot_index + [Error(
        'Page.content: Unable to retrieve content because the page is navigating and changing the content.'
    )] + [content, content]
    page = SimpleNamespace(url=URL, goto=AsyncMock(return_value=SimpleNamespace(status=200)),
                           content=AsyncMock(side_effect=snapshots), evaluate=AsyncMock())
    runner.robots.allowed = AsyncMock(return_value=True)
    runner.robots.pace = AsyncMock()
    monkeypatch.setattr('collector.runner.page_obstacle', AsyncMock(return_value=None))
    monkeypatch.setattr('collector.sources.tiki.dialogs.acknowledge_product_information', AsyncMock(return_value=False))
    assert await Runner._navigate(runner, page, URL, source) == (content, None)
    assert page.goto.await_count == runner.robots.pace.await_count == 2
    runner._backoff.assert_awaited_once_with(0)
    await runner.close()


async def test_content_retry_is_bounded_and_does_not_hide_other_errors(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.settings.crawler.retry_attempts = 2
    runner._backoff = AsyncMock()
    page = SimpleNamespace(content=AsyncMock(side_effect=Error(
        'Page.content: Unable to retrieve content because the page is navigating and changing the content.'
    )))
    with pytest.raises(CollectorPaused, match='CONTENT_NAVIGATION_FAILED'):
        await runner._capture_content(page, 1)
    runner._backoff.assert_not_awaited()
    page.content.side_effect = Error('Target closed')
    with pytest.raises(Error, match='Target closed'):
        await runner._capture_content(page, 0)
    await runner.close()
