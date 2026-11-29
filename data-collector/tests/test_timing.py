import asyncio
import json
from types import SimpleNamespace

import pytest

from collector.util.timing import Timings, timed
from test_runner import fixture_runner


def test_timing_totals_bounded_percentile_and_flush(tmp_path):
    now = [0.0]
    timings = Timings(tmp_path, enabled=True, interval_seconds=60, clock=lambda: now[0])
    timings.start()
    for index in range(600):
        with timings.measure('parse'):
            now[0] += 0.1
    with pytest.raises(ValueError), timings.measure('parse'):
        now[0] += 1
        raise ValueError('example')
    timings.count('products_inserted', 30)
    snapshot = timings.snapshot()
    stats = snapshot['stages']['parse']
    assert stats['calls'] == 601 and stats['failed_calls'] == 1
    assert stats['total_seconds'] == pytest.approx(61)
    assert stats['recent_p95_seconds'] == pytest.approx(0.1)
    assert len(timings.stages['parse']['recent']) == 512
    assert snapshot['products_per_minute'] == pytest.approx(30 * 60 / 61)
    timings.flush()
    saved = json.loads((tmp_path / 'metadata/timing-latest.json').read_text())
    assert saved['run_id'] == snapshot['run_id']
    timings.flush()
    assert len((tmp_path / 'metadata/timing-history.jsonl').read_text().splitlines()) == 1


async def test_async_timing_preserves_result_exception_and_cancellation(tmp_path):
    timings = Timings(tmp_path, enabled=True)
    timings.start()
    class Worker:
        def __init__(self):
            self.timings = timings

        @timed('operation', 'background')
        async def operation(self, result, gate=None):
            if gate:
                await gate.wait()
            if isinstance(result, BaseException):
                raise result
            return result

    worker = Worker()
    assert await worker.operation('unchanged') == 'unchanged'
    error = ValueError('unchanged')
    with pytest.raises(ValueError) as caught:
        await worker.operation(error)
    assert caught.value is error
    task = asyncio.create_task(worker.operation(None, asyncio.Event()))
    await asyncio.sleep(0)
    task.cancel()
    with pytest.raises(asyncio.CancelledError):
        await task
    stats = timings.snapshot()['stages']['operation']
    assert stats['calls'] == 3 and stats['failed_calls'] == 2
    assert stats['lane'] == 'background'


def test_disabled_timing_does_not_write(tmp_path):
    timings = Timings(tmp_path)
    with timings.measure('parse'):
        pass
    timings.count('products_inserted')
    timings.start()
    timings.flush(force=True)
    assert not timings.stages and not timings.counters
    assert not (tmp_path / 'metadata').exists()


async def test_crawl_timing_does_not_change_collected_records(tmp_path):
    runner, source, page = await fixture_runner(tmp_path)
    runner.timings.enabled = True
    runner.state.enqueue('shopee', 'https://shopee.vn/product/100/1', 'product')
    await runner._source(page, source, 1, None)
    await runner.close()
    saved = json.loads((tmp_path / 'metadata/timing-latest.json').read_text())
    assert saved['counters']['products_inserted'] == 1
    assert saved['stages']['catalog_parse']['calls'] == 1
    assert saved['stages']['record_write']['calls'] > 0
    assert saved['stages']['jsonl_write_fsync']['calls'] > 0
    assert 'shopee.vn' not in json.dumps(saved)
