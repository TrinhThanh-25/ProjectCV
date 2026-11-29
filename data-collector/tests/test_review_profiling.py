import json
from types import SimpleNamespace
from unittest.mock import AsyncMock

import pytest
from playwright.async_api import Error

from collector.sources.tiki.equivalence import comparable
from collector.sources.tiki.pagination import click_review_page
from collector.sources.tiki.profiling import PaginationProfile, TimedPage
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused, SourceLimited
from test_review_pagination import response_payload, ui_page
from test_runner import fixture_runner, ROOT
from test_tiki_reviews import URL, review_html


async def test_profiler_preserves_fields_callbacks_and_reads_body_once(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    payload = response_payload()
    payload['data'][0]['content'] = 'Sản phẩm tốt'
    response = SimpleNamespace(status=200, json=AsyncMock(return_value=payload),
                               body=AsyncMock(return_value=json.dumps(payload, ensure_ascii=False).encode('utf-8')),
                               request=SimpleNamespace(timing={'requestStart': 10, 'responseStart': 160, 'responseEnd': 180}))
    try:
        plain_page, _ = ui_page(response)
        current = source.review_page(review_html(), URL)
        original = await click_review_page(plain_page, source, current, AsyncMock(), AsyncMock())
        page, button = ui_page(response)
        before, after = AsyncMock(), AsyncMock()
        profile = PaginationProfile()
        result = await profile.collect(lambda: click_review_page(TimedPage(page, profile), source, current, before, after))
        assert comparable(result) == comparable(original)
        before.assert_awaited_once()
        after.assert_awaited_once()
        button.click.assert_awaited_once()
        response.body.assert_awaited_once()
        response.json.assert_awaited_once()  # Only the original unwrapped call.
        assert len(profile.samples) == 1
        sample = profile.samples[0]
        assert sample['network_ttfb'] == .15 and sample['network_body'] == .02
        assert {'widget_scroll', 'button_click', 'body_read', 'json_decode'} <= sample.keys()
        assert 'PRIVATE' not in json.dumps(profile.samples)
    finally:
        await runner.close()


@pytest.mark.parametrize('failure, expected', [(b'<html>Unavailable</html>', 'REVIEW_UI_INVALID_JSON'),
                                              (Error('Body unavailable'), 'REVIEW_UI_BODY_UNAVAILABLE')])
async def test_profiler_does_not_mask_invalid_or_missing_response(tmp_path, failure, expected):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    response = SimpleNamespace(status=200, body=AsyncMock())
    if isinstance(failure, bytes):
        response.body.return_value = failure
    else:
        response.body.side_effect = failure
    page, _ = ui_page(response)
    profile = PaginationProfile()
    try:
        with pytest.raises(CollectorPaused, match=expected):
            await profile.collect(lambda: click_review_page(TimedPage(page, profile), source,
                                                            source.review_page(review_html(), URL), AsyncMock(), AsyncMock()))
        assert not profile.samples
    finally:
        await runner.close()


async def test_profiler_retains_access_limit_handling(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    response = SimpleNamespace(status=429, body=AsyncMock())
    page, _ = ui_page(response)
    profile = PaginationProfile()
    try:
        with pytest.raises(SourceLimited):
            await profile.collect(lambda: click_review_page(TimedPage(page, profile), source,
                                                            source.review_page(review_html(), URL), AsyncMock(), AsyncMock()))
        response.body.assert_not_awaited()
        assert not profile.samples
    finally:
        await runner.close()
