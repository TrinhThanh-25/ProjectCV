from types import SimpleNamespace
from unittest.mock import AsyncMock

import pytest

from collector.sources.tiki.source import TikiSource
from collector.storage.state import CrawlState
from collector.util.errors import CollectorPaused, ParseFailure
from test_runner import fixture_runner, ROOT
from test_tiki_reviews import URL


def test_due_failed_reviews_can_be_excluded_and_retry_budget_is_bounded(tmp_path):
    state = CrawlState(tmp_path)
    try:
        with state.db:
            state.db.execute("INSERT INTO records(source,kind,source_id) VALUES('tiki','products','500')")
        state.enqueue_review('tiki', '500', URL)
        state.defer_review('tiki', '500', 'REVIEW_UI_INVALID_JSON', 600)
        with state.db:
            state.db.execute('UPDATE review_jobs SET retry_after=0')
        assert state.claim_review('tiki', include_retries=False) is None
        assert state.claim_review('tiki', max_retry_failures=1) is None
        assert state.claim_review('tiki', max_retry_failures=3)['product_id'] == '500'
    finally:
        state.close()


async def setup_runner(tmp_path):
    runner, _, page = await fixture_runner(tmp_path)
    runner.settings.crawl.collect_reviews = True
    runner.settings.targets['products'] = 50000
    runner.settings.crawl.stop_at_product_target = True
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.store.append('tiki', 'products', '500', {}, {'sourceId': '500'})
    runner.state.enqueue_review('tiki', '500', URL)
    runner.state.defer_review('tiki', '500', 'REVIEW_UI_INVALID_JSON', 600)
    with runner.state.db:
        runner.state.db.execute('UPDATE review_jobs SET retry_after=0')
    return runner, source, page


async def test_fresh_frontier_runs_before_due_failed_reviews(tmp_path):
    runner, source, page = await setup_runner(tmp_path)
    runner.state.enqueue('tiki', 'https://tiki.vn/search?q=books', 'discovery')
    runner._navigate = AsyncMock(return_value=('<html></html>', None))
    source.discover_links = lambda *args: []
    runner._collect_reviews = AsyncMock()
    try:
        await runner._source(page, source, None, 1)
        runner._navigate.assert_awaited_once()
        runner._collect_reviews.assert_not_awaited()
        assert runner.state.db.execute('SELECT status FROM review_jobs').fetchone()[0] == 'RETRY_WAIT'
    finally:
        await runner.close()


async def test_failed_review_retry_only_when_fresh_frontier_exhausted_below_target(tmp_path):
    runner, source, page = await setup_runner(tmp_path)
    runner._collect_reviews = AsyncMock()
    try:
        await runner._source(page, source, None, 1)
        runner._collect_reviews.assert_awaited_once()
        assert runner._collect_reviews.await_args.args[2]['retry_failures'] == 1
    finally:
        await runner.close()


async def test_reaching_target_skips_failed_and_pending_reviews(tmp_path):
    runner, source, page = await setup_runner(tmp_path)
    runner.settings.targets['products'] = 1
    runner.state.enqueue_review('tiki', '501', URL)
    runner.store.append('tiki', 'products', '501', {}, {'sourceId': '501'})
    runner._collect_reviews = AsyncMock()
    try:
        await runner._source(page, source, None, None)
        runner._collect_reviews.assert_not_awaited()
        assert runner.state.db.execute('SELECT status FROM source_state').fetchone()[0] == 'TARGET_REACHED'
        assert runner.state.db.execute("SELECT status FROM review_jobs WHERE product_id='500'").fetchone()[0] == 'RETRY_WAIT'
    finally:
        await runner.close()


@pytest.mark.parametrize('failure', [CollectorPaused('NAVIGATION_FAILED: transient errors, queue saved'),
                                   CollectorPaused('SOURCE_SERVER_ERROR'), ParseFailure('Missing product name')])
async def test_product_error_is_marked_and_next_product_runs(tmp_path, failure):
    runner, source, page = await setup_runner(tmp_path)
    order = []
    async def navigate(page, url, source):
        order.append(url)
        if '501' in url:
            raise failure
        return None, 'HTTP_404'
    runner._navigate = navigate
    runner.state.enqueue('tiki', 'https://tiki.vn/book-p501.html', 'product')
    runner.state.enqueue('tiki', 'https://tiki.vn/book-p502.html', 'product')
    try:
        await runner._source(page, source, None, 1 if isinstance(failure, ParseFailure) else 2)
        assert len(order) == 2
        assert list(map(tuple, runner.state.db.execute('SELECT status FROM queue ORDER BY id'))) == [('FAILED',), ('SKIPPED',)]
    finally:
        await runner.close()


def test_failed_product_requeue_preserves_attempt_budget_and_excludes_other_errors(tmp_path):
    state = CrawlState(tmp_path)
    try:
        for identity in ['500', '501']:
            state.enqueue('tiki', f'https://tiki.vn/book-p{identity}.html', 'product')
        first = state.claim('tiki')
        state.finish(first['id'], 'FAILED', 'NAVIGATION_FAILED')
        second = state.claim('tiki')
        state.finish(second['id'], 'FAILED', 'manual_action')
        assert state.retry_failed_products('tiki', 1) == 0
        assert state.retry_failed_products('tiki', 3) == 1
        assert state.claim('tiki')['attempts'] == 1  # Returned row precedes claim increment.
        assert state.db.execute('SELECT attempts FROM queue WHERE id=?', (first['id'],)).fetchone()[0] == 2
    finally:
        state.close()
