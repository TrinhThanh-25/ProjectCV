import asyncio
from copy import deepcopy
from unittest.mock import AsyncMock, MagicMock

import pytest
from pydantic import ValidationError

from collector.config import CrawlerSettings
from collector.sources.tiki.reviews import ReviewPage
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused
from test_runner import fixture_runner, ROOT
from test_tiki_reviews import URL, review_html


def test_review_delay_can_be_zero_and_defaults_to_product_pacing():
    settings = CrawlerSettings(request_delay_min_ms=123, request_delay_max_ms=456)
    assert settings.review_delay_range() == (123, 456)
    settings = CrawlerSettings(review_delay_min_ms=0, review_delay_max_ms=0)
    assert settings.review_delay_range() == (0, 0)
    assert settings.request_delay_min_ms > 0
    assert settings.review_checkpoint_every == 50
    for fields in ({'review_delay_min_ms': -1}, {'review_delay_min_ms': 20, 'review_delay_max_ms': 10},
                   {'review_checkpoint_every': 0}):
        with pytest.raises(ValidationError):
            CrawlerSettings(**fields)


async def setup_pages(tmp_path, monkeypatch):
    runner, _, page = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki', '500', URL)
    page.url = URL
    sample = source.review_page(review_html(), URL).entries[0]
    pages = []
    for number in range(1, 13):
        entries = []
        for item in range(5):
            raw, record = deepcopy(sample)
            for row in (raw, record):
                row['sourceId'] = f'500:{number * 5 + item}'
                row['sourceReviewId'] = str(number * 5 + item)
            entries.append((raw, record))
        pages.append(ReviewPage(entries, number, 12, 60, available=True))
    source.review_page = MagicMock(return_value=pages[0])
    next_page = AsyncMock(side_effect=pages[1:])
    monkeypatch.setattr('collector.sources.tiki.pagination.click_review_page', next_page)
    runner.state.finish_review = MagicMock(wraps=runner.state.finish_review)
    return runner, source, page, next_page


async def test_progress_checkpoint_every_fifty_but_data_is_saved_each_page(tmp_path, monkeypatch):
    runner, source, page, next_page = await setup_pages(tmp_path, monkeypatch)
    original = runner._persist_review_page
    observations = []

    async def persist(source, entries):
        inserted = await original(source, entries)
        observations.append(runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0])
        return inserted

    runner._persist_review_page = persist
    try:
        await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, 'initial')
        assert observations == list(range(5, 61, 5))
        calls = runner.state.finish_review.call_args_list
        assert [call.args[2] for call in calls] == ['PROCESSING', 'COMPLETED']
        assert [call.kwargs['page'] for call in calls] == [10, 12]
        assert tuple(runner.state.db.execute('SELECT status,coverage,last_page FROM review_jobs').fetchone()) == ('COMPLETED', 'COMPLETE', 12)
        assert next_page.await_count == 11
    finally:
        await runner.close()


@pytest.mark.parametrize('failure', [CollectorPaused('REVIEW_UI_PAGE_MISMATCH'), asyncio.CancelledError()])
async def test_interruption_flushes_latest_durable_page_before_fifty_reviews(tmp_path, monkeypatch, failure):
    runner, source, page, next_page = await setup_pages(tmp_path, monkeypatch)
    next_page.side_effect = failure
    try:
        with pytest.raises(type(failure)):
            await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, 'initial')
        calls = runner.state.finish_review.call_args_list
        assert len(calls) == 1 and calls[0].args[2] == 'PENDING' and calls[0].kwargs['page'] == 1
        assert tuple(runner.state.db.execute('SELECT status,last_page FROM review_jobs').fetchone()) == ('PENDING', 1)
        assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 5
    finally:
        await runner.close()


async def test_failed_page_write_does_not_advance_checkpoint(tmp_path, monkeypatch):
    runner, source, page, _ = await setup_pages(tmp_path, monkeypatch)
    original = runner._persist_review_page
    count = 0

    async def persist(source, entries):
        nonlocal count
        count += 1
        if count == 2:
            raise OSError('Disk failure')
        return await original(source, entries)

    runner._persist_review_page = persist
    try:
        with pytest.raises(OSError):
            await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, 'initial')
        assert tuple(runner.state.db.execute('SELECT status,last_page FROM review_jobs').fetchone()) == ('PENDING', 1)
        assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 5
    finally:
        await runner.close()


async def test_review_click_uses_zero_pacing_without_disabling_readiness_or_scope_checks(tmp_path, monkeypatch):
    runner, source, page, next_page = await setup_pages(tmp_path, monkeypatch)
    runner.settings.crawler.review_delay_min_ms = 0
    runner.settings.crawler.review_delay_max_ms = 0
    runner._allowed = AsyncMock(return_value=True)
    runner._obstacle = AsyncMock(return_value=None)
    runner.robots.pace = AsyncMock()

    async def click(page, source, result, before, after):
        await before()
        await after()
        raise CollectorPaused('Stop after verified click')

    monkeypatch.setattr('collector.sources.tiki.pagination.click_review_page', click)
    try:
        with pytest.raises(CollectorPaused, match='Stop after verified click'):
            await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, 'initial')
        runner.robots.pace.assert_awaited_once_with(URL, 0)
        runner._allowed.assert_awaited_once_with(URL)
        assert runner._obstacle.await_count == 2
        assert runner.settings.crawler.request_delay_min_ms > 0
    finally:
        await runner.close()
