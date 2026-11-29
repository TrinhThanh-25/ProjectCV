import json
from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock

import pytest
from bs4 import BeautifulSoup
from playwright.async_api import TimeoutError as PlaywrightTimeout

from collector.sources.tiki.pagination import click_review_page, matches_review_response
from collector.sources.tiki.reviews import parse_review_response
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused, SourceLimited
from test_runner import fixture_runner, ROOT
from test_tiki_reviews import URL, review_html


def response_payload(page=2, review_id=9002):
    data = json.loads(BeautifulSoup(review_html(), 'html.parser').select_one('script').get_text())
    payload = data['props']['initialState']['productv2']['reviewData']['response']
    payload['data'][0]['id'] = review_id
    payload['paging'] = {'current_page': page, 'last_page': 2, 'total': 2}
    return payload


def ui_page(response):
    button = SimpleNamespace(wait_for=AsyncMock(), is_enabled=AsyncMock(return_value=True),
                             get_attribute=AsyncMock(return_value=None), click=AsyncMock())
    widget = SimpleNamespace(count=AsyncMock(return_value=1))
    widget.first = SimpleNamespace(scroll_into_view_if_needed=AsyncMock())
    controls = SimpleNamespace(filter=lambda **kwargs: SimpleNamespace(first=button))
    observed = SimpleNamespace(value=None)

    async def resolved():
        return response

    observed.value = resolved()
    context = MagicMock()
    context.__aenter__ = AsyncMock(return_value=observed)
    context.__aexit__ = AsyncMock(return_value=False)
    page = SimpleNamespace(url=URL, locator=lambda selector: widget if 'widget' in selector else controls,
                           expect_response=MagicMock(return_value=context))
    return page, button


@pytest.mark.parametrize('operation', ['is_enabled', 'get_attribute'])
async def test_disappearing_pager_is_deferred_with_saved_reviews(tmp_path, operation):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    page, button = ui_page(SimpleNamespace(status=200))
    getattr(button, operation).side_effect = PlaywrightTimeout('Pager disappeared')
    runner.state.enqueue_review('tiki', '500', URL)
    runner._obstacle = AsyncMock(return_value=None)
    try:
        await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html())
        assert tuple(runner.state.db.execute('SELECT status,last_page,reason FROM review_jobs').fetchone()) == (
            'RETRY_WAIT', 1, 'REVIEW_UI_TIMEOUT: checkpoint preserved')
        assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 1
        runner._obstacle.assert_awaited_once()
        button.click.assert_not_awaited()
    finally:
        page.expect_response.return_value.__aenter__.return_value.value.close()
        await runner.close()


async def test_disappearing_pager_still_honors_source_limit(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    page, button = ui_page(SimpleNamespace(status=200))
    button.is_enabled.side_effect = PlaywrightTimeout('Pager disappeared')
    after = AsyncMock(side_effect=SourceLimited('REVIEW_UI_ACCESS_LIMIT'))
    try:
        with pytest.raises(SourceLimited):
            await click_review_page(page, source, source.review_page(review_html(), URL), AsyncMock(), after)
        after.assert_awaited_once()
        button.click.assert_not_awaited()
    finally:
        page.expect_response.return_value.__aenter__.return_value.value.close()
        await runner.close()


async def test_zero_reviews_complete_without_pagination(tmp_path, monkeypatch):
    runner, _, page = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki', '500', URL)
    page.url = URL
    pager = AsyncMock(side_effect=AssertionError('Zero reviews must not request pagination'))
    monkeypatch.setattr('collector.sources.tiki.pagination.click_review_page', pager)
    try:
        await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html(empty=True))
        pager.assert_not_awaited()
        assert tuple(runner.state.db.execute('SELECT status,coverage,reason FROM review_jobs').fetchone()) == (
            'COMPLETED', 'COMPLETE', None)
    finally:
        await runner.close()


async def test_ui_page_extracts_only_review_fields_and_checks_scope(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    url = 'https://tiki.vn/api/v2/reviews?product_id=500&page=2'
    response = SimpleNamespace(url=url, status=200, json=AsyncMock(return_value=response_payload()))
    assert matches_review_response(response, source, '500', 2)
    assert not matches_review_response(response, source, '501', 2)
    assert not matches_review_response(response, source, '500', 3)
    assert not matches_review_response(SimpleNamespace(url=url.replace('/reviews', '/customer')), source, '500', 2)
    page, button = ui_page(response)
    before, after = AsyncMock(), AsyncMock()
    result = await click_review_page(page, source, source.review_page(review_html(), URL), before, after)
    assert result.page == 2 and len(result.entries) == 1
    assert 'PRIVATE' not in json.dumps(result.entries)
    assert result.entries[0][1]['comment'] == 'Good quality'
    assert len(result.entries[0][1]['images']) == 1
    button.click.assert_awaited_once()
    before.assert_awaited_once()
    after.assert_awaited_once()
    await runner.close()


@pytest.mark.parametrize('status', [403, 429])
async def test_ui_access_limits_are_not_ignored(tmp_path, status):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    response = SimpleNamespace(status=status, json=AsyncMock())
    page, _ = ui_page(response)
    with pytest.raises(SourceLimited):
        await click_review_page(page, source, source.review_page(review_html(), URL), AsyncMock(), AsyncMock())
    response.json.assert_not_awaited()
    await runner.close()


async def test_wrong_page_and_unrelated_reviews_do_not_complete_job(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    response = SimpleNamespace(status=200, json=AsyncMock(return_value=response_payload(page=1)))
    page, _ = ui_page(response)
    with pytest.raises(CollectorPaused, match='PAGE_MISMATCH'):
        await click_review_page(page, source, source.review_page(review_html(), URL), AsyncMock(), AsyncMock())
    payload = response_payload()
    payload['data'][0]['product_id'] = 999
    assert not parse_review_response(payload, URL, '500', source.settings).entries
    await runner.close()


async def test_runner_pages_and_resume_dedup_without_catalog_redownload(tmp_path, monkeypatch):
    runner, _, page = await fixture_runner(tmp_path)
    runner.settings.privacy.collect_reviewer_names = True
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki', '500', URL)
    page.url = URL
    first = json.loads(BeautifulSoup(review_html(), 'html.parser').select_one('script').get_text())
    first['props']['initialState']['productv2']['reviewData']['response']['paging']['total'] = 2
    content = '<script id="__NEXT_DATA__" type="application/json">' + json.dumps(first) + '</script>'
    second = parse_review_response(response_payload(), URL, '500', source.settings)
    next_page = AsyncMock(return_value=second)
    monkeypatch.setattr('collector.sources.tiki.pagination.click_review_page', next_page)
    job = {'product_id': '500', 'url': URL}
    for _ in range(2):
        await runner._collect_reviews(page, source, job, content)
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 2
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0] == 0
    assert tuple(runner.state.db.execute('SELECT status,coverage FROM review_jobs').fetchone()) == ('COMPLETED', 'COMPLETE')
    assert next_page.await_count == 2
    await runner.close()


async def test_last_page_with_missing_reviews_is_partial_and_failure_resumes(tmp_path, monkeypatch):
    runner, _, page = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki', '500', URL)
    page.url = URL
    await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html(last_page=1))
    assert runner.state.db.execute('SELECT reason FROM review_jobs').fetchone()[0] == 'REVIEW_COUNT_MISMATCH'
    monkeypatch.setattr('collector.sources.tiki.pagination.click_review_page',
                        AsyncMock(side_effect=CollectorPaused('REVIEW_UI_PAGE_MISMATCH')))
    with pytest.raises(CollectorPaused):
        await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html())
    assert runner.state.db.execute('SELECT status FROM review_jobs').fetchone()[0] == 'PENDING'
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 1
    await runner.close()


async def test_transient_body_failure_defers_without_reopening_product(tmp_path):
    runner, _, page = await fixture_runner(tmp_path)
    runner.state.enqueue_review('tiki', '500', URL)
    runner._collect_review_pages = AsyncMock(side_effect=CollectorPaused('REVIEW_UI_BODY_UNAVAILABLE'))
    runner._backoff = AsyncMock()
    try:
        await runner._collect_reviews(page, SimpleNamespace(name='tiki'),
                                      {'product_id': '500', 'url': URL}, 'initial HTML')
        runner._collect_review_pages.assert_awaited_once()
        runner._backoff.assert_not_awaited()
        assert runner.state.db.execute('SELECT status FROM review_jobs').fetchone()[0] == 'RETRY_WAIT'
    finally:
        await runner.close()


async def test_widget_scrolls_only_on_initial_review_page(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    try:
        payload = response_payload()
        payload['paging']['last_page'] = 3
        first_response = SimpleNamespace(status=200, json=AsyncMock(return_value=payload))
        page, _ = ui_page(first_response)
        widget = page.locator('#customer-review-widget-id')
        second = await click_review_page(page, source, source.review_page(review_html(), URL), AsyncMock(), AsyncMock())
        payload = response_payload(page=3, review_id=9003)
        payload['paging']['last_page'] = 3
        another_page, _ = ui_page(SimpleNamespace(status=200, json=AsyncMock(return_value=payload)))
        page.expect_response = another_page.expect_response
        third = await click_review_page(page, source, second, AsyncMock(), AsyncMock())
        assert third.page == 3
        widget.count.assert_awaited_once()
        widget.first.scroll_into_view_if_needed.assert_awaited_once()
    finally:
        await runner.close()


async def test_later_page_scrolls_widget_if_pager_is_not_visible(tmp_path):
    from playwright.async_api import TimeoutError as PlaywrightTimeout
    runner, _, _ = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    try:
        payload = response_payload(page=3, review_id=9003)
        payload['paging']['last_page'] = 3
        page, button = ui_page(SimpleNamespace(status=200, json=AsyncMock(return_value=payload)))
        button.wait_for.side_effect = [PlaywrightTimeout('Pager not rendered'), None]
        current = parse_review_response(response_payload(), URL, '500', source.settings)
        current.last_page = 3
        result = await click_review_page(page, source, current, AsyncMock(), AsyncMock())
        assert result.page == 3
        page.locator('#customer-review-widget-id').first.scroll_into_view_if_needed.assert_awaited_once()
        assert button.wait_for.await_count == 2
        button.click.assert_awaited_once()
    finally:
        await runner.close()
