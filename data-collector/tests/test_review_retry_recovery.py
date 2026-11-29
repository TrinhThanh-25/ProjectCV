from types import SimpleNamespace
from unittest.mock import AsyncMock
import sqlite3

import pytest

from collector.storage.state import CrawlState
from collector.util.errors import CollectorPaused, SourceLimited
from test_runner import fixture_runner
from test_tiki_reviews import URL


async def test_transient_job_is_deferred_immediately_without_losing_cursor_or_data(tmp_path):
    runner, _, page = await fixture_runner(tmp_path)
    job = {'product_id': '500', 'url': URL}
    runner.state.enqueue_review('tiki', '500', URL)
    runner.state.finish_review('tiki', '500', 'PENDING', 'IN_PROGRESS', page=81, next_url=URL)
    runner.store.append('tiki', 'reviews', '500:1', {}, {'sourceId': '500:1'})
    runner._collect_review_pages = AsyncMock(side_effect=CollectorPaused('REVIEW_UI_INVALID_JSON'))
    runner._backoff = AsyncMock()
    try:
        await runner._collect_reviews(page, SimpleNamespace(name='tiki'), job)
        row = runner.state.db.execute('SELECT status,coverage,last_page,next_url,retry_failures FROM review_jobs').fetchone()
        assert tuple(row) == ('RETRY_WAIT', 'IN_PROGRESS', 81, URL, 1)
        assert runner.state.exists('tiki', 'reviews', '500:1')
        assert runner._collect_review_pages.await_count == 1
        runner._backoff.assert_not_awaited()
        assert runner.review_delay_floor_seconds == 0
    finally:
        await runner.close()


@pytest.mark.parametrize('failure', [SourceLimited('REVIEW_UI_ACCESS_LIMIT'), CollectorPaused('REVIEW_UI_MANUAL_RETRY: checkpoint preserved')])
async def test_access_limits_and_verification_are_never_deferred(tmp_path, failure):
    runner, _, page = await fixture_runner(tmp_path)
    runner.state.enqueue_review('tiki', '500', URL)
    runner._collect_review_pages = AsyncMock(side_effect=failure)
    runner._backoff = AsyncMock()
    try:
        with pytest.raises(type(failure)):
            await runner._collect_reviews(page, SimpleNamespace(name='tiki'), {'product_id': '500', 'url': URL})
        assert runner.state.db.execute('SELECT status FROM review_jobs').fetchone()[0] == 'PENDING'
        runner._backoff.assert_not_awaited()
    finally:
        await runner.close()


async def test_deferred_retry_increases_spacing_and_restores_fast_pacing(tmp_path):
    runner, _, page = await fixture_runner(tmp_path)
    floors = []
    async def collect(*args):
        floors.append(runner.review_delay_floor_seconds)
    runner._collect_review_pages = collect
    try:
        await runner._collect_reviews(page, SimpleNamespace(name='tiki'),
                                      {'product_id': '500', 'url': URL, 'retry_failures': 2})
        assert floors == [2]
        assert runner.review_delay_floor_seconds == 0
    finally:
        await runner.close()


def test_deferred_job_waits_across_restart_then_becomes_claimable(tmp_path, monkeypatch):
    now = [1000]
    monkeypatch.setattr('collector.storage.state.time.time', lambda: now[0])
    state = CrawlState(tmp_path)
    with state.db:
        state.db.execute("INSERT INTO records(source,kind,source_id) VALUES('tiki','products','500')")
        state.db.execute("INSERT INTO records(source,kind,source_id) VALUES('tiki','products','501')")
    state.enqueue_review('tiki', '500', URL)
    state.enqueue_review('tiki', '501', URL)
    assert state.defer_review('tiki', '500', 'REVIEW_UI_INVALID_JSON', 600) == 600
    assert state.claim_review('tiki')['product_id'] == '501'
    state.close()
    state = CrawlState(tmp_path)
    state.recover('tiki')
    state.finish_review('tiki', '501', 'COMPLETED', 'COMPLETE', page=1)
    assert state.claim_review('tiki') is None
    now[0] = 1600
    assert state.claim_review('tiki')['product_id'] == '500'
    assert state.defer_review('tiki', '500', 'REVIEW_UI_INVALID_JSON', 600) == 1200
    state.finish_review('tiki', '500', 'COMPLETED', 'COMPLETE', page=5)
    assert state.next_review_retry('tiki') is None
    assert state.db.execute("SELECT retry_failures FROM review_jobs WHERE product_id='500'").fetchone()[0] == 0
    state.close()


async def test_three_consecutive_product_review_errors_do_not_stop_crawler(tmp_path):
    runner, _, page = await fixture_runner(tmp_path)
    runner._collect_review_pages = AsyncMock(side_effect=CollectorPaused('REVIEW_UI_INVALID_JSON'))
    runner._backoff = AsyncMock()
    try:
        for identity in ['500', '501', '502']:
            runner.state.enqueue_review('tiki', identity, URL)
            await runner._collect_reviews(page, SimpleNamespace(name='tiki'), {'product_id': identity, 'url': URL})
        assert runner.state.db.execute("SELECT COUNT(*) FROM review_jobs WHERE status='RETRY_WAIT'").fetchone()[0] == 3
        runner._backoff.assert_not_awaited()
    finally:
        await runner.close()


def test_existing_review_table_migrates_without_changing_saved_progress(tmp_path):
    (tmp_path / 'indexes').mkdir()
    with sqlite3.connect(tmp_path / 'indexes/crawl_state.sqlite') as db:
        db.execute('CREATE TABLE review_jobs (source TEXT,product_id TEXT,url TEXT,status TEXT,last_page INTEGER,'
                   'coverage TEXT,reason TEXT,next_url TEXT,PRIMARY KEY(source,product_id))')
        db.execute('INSERT INTO review_jobs VALUES(?,?,?,?,?,?,?,?)',
                   ('tiki', '500', URL, 'PENDING', 81, 'IN_PROGRESS', None, URL))
    state = CrawlState(tmp_path)
    assert tuple(state.db.execute('SELECT status,last_page,coverage,next_url,retry_after,retry_failures FROM review_jobs').fetchone()) == (
        'PENDING', 81, 'IN_PROGRESS', URL, 0, 0)
    state.close()


async def test_source_continues_to_other_product_after_deferred_job(tmp_path):
    from collector.sources.tiki.source import TikiSource
    from test_runner import ROOT
    runner, _, page = await fixture_runner(tmp_path)
    runner.settings.crawl.collect_reviews = True
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    for identity in ['500', '501']:
        runner.store.append('tiki', 'products', identity, {}, {'sourceId': identity})
        runner.state.enqueue_review('tiki', identity, URL)
    runner._backoff = AsyncMock()
    async def collect(page, source, job, content):
        if job['product_id'] == '500':
            raise CollectorPaused('REVIEW_UI_INVALID_JSON')
        runner.state.finish_review('tiki', '501', 'COMPLETED', 'COMPLETE', page=1)
    runner._collect_review_pages = collect
    try:
        await runner._source(page, source, None, 2)
        assert list(map(tuple, runner.state.db.execute('SELECT product_id,status FROM review_jobs ORDER BY product_id'))) == [
            ('500', 'RETRY_WAIT'), ('501', 'COMPLETED')]
        assert tuple(runner.state.db.execute('SELECT status,reason FROM source_state').fetchone()) == ('PAUSED', 'test_limit')
    finally:
        await runner.close()
