import json
import os
from unittest.mock import AsyncMock

import pytest

from collector.sources.tiki.source import TikiSource
from collector.storage.jsonl import JsonlStore, iter_jsonl
from collector.storage.state import CrawlState
from collector.util.errors import CollectorPaused
from test_runner import fixture_runner, ROOT
from test_storage import record
from test_tiki_reviews import URL, review_html


def entries(count):
    return [(str(i), record(i), record(i)) for i in range(count)]


def test_batch_bytes_rotation_offsets_and_dedup_equal_single_writes(tmp_path):
    states = [CrawlState(tmp_path / name) for name in ('single', 'batch')]
    stores = [JsonlStore(state, records_per_file=3) for state in states]
    for identity, raw, normalized in entries(11):
        stores[0].append('shopee', 'products', identity, raw, normalized)
    inserted = stores[1].append_many('shopee', 'products', entries(11) + entries(3))
    assert inserted == [str(i) for i in range(11)]
    assert stores[1].append_many('shopee', 'products', entries(11)) == []
    assert stores[1].last_written_bytes == 0
    paths = sorted((states[0].root / 'real').rglob('*.jsonl'))
    for path in paths:
        relative = path.relative_to(states[0].root)
        assert path.read_bytes() == (states[1].root / relative).read_bytes()
    assert len(paths) == 8
    for state in states:
        for row in state.db.execute('SELECT path,offset,length,source_id FROM records'):
            with (state.root / row['path']).open('rb') as stream:
                stream.seek(row['offset'])
                assert json.loads(stream.read(row['length']))['sourceId'] == row['source_id']
        state.close()


def test_page_uses_one_commit_and_fsync_per_touched_shard(tmp_path, monkeypatch):
    state = CrawlState(tmp_path)
    store = JsonlStore(state)
    calls, statements = [], []
    real_fsync = os.fsync
    monkeypatch.setattr('collector.storage.jsonl.os.fsync', lambda fd: (calls.append(fd), real_fsync(fd))[1])
    state.db.set_trace_callback(statements.append)
    assert len(store.append_many('shopee', 'products', entries(5))) == 5
    assert len(calls) == 2
    assert sum(s == 'COMMIT' for s in statements) == 1
    assert len(list(iter_jsonl(tmp_path, 'products'))) == 5
    state.close()


def test_fsync_failure_rolls_back_entire_page_and_retry_is_complete(tmp_path, monkeypatch):
    state = CrawlState(tmp_path)
    store = JsonlStore(state)
    store.append('shopee', 'products', '0', record(0), record(0))
    sizes = {row['path']: row['size'] for row in state.db.execute('SELECT path,size FROM shards')}
    real_fsync, calls = os.fsync, []

    def fail_once(fd):
        calls.append(fd)
        if len(calls) == 2:
            raise OSError('Simulated disk failure before ledger commit')
        return real_fsync(fd)

    monkeypatch.setattr('collector.storage.jsonl.os.fsync', fail_once)
    with pytest.raises(OSError):
        store.append_many('shopee', 'products', entries(6))
    assert state.db.execute('SELECT COUNT(*) FROM records').fetchone()[0] == 1
    assert store.last_written_bytes == 0
    assert all((tmp_path / path).stat().st_size == size for path, size in sizes.items())
    monkeypatch.setattr('collector.storage.jsonl.os.fsync', real_fsync)
    state.close()
    state = CrawlState(tmp_path)
    store = JsonlStore(state)
    assert store.append_many('shopee', 'products', entries(6)) == ['1', '2', '3', '4', '5']
    assert len(list(iter_jsonl(tmp_path, 'products'))) == 6
    assert state.db.execute('PRAGMA quick_check').fetchone()[0] == 'ok'
    state.close()


async def test_user_batch_preserves_alias_rules_rotation_and_restart(tmp_path):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.store.limit = 2
    rows = [{'sourceId': f'500:{i}', 'reviewerDisplayName': name}
            for i, name in enumerate(['Same', 'Same', 'a***b', 'a***b', None])]
    assert runner.review_users.ensure_many('tiki', rows) == [1, 1, 2, 3, 4]
    assert runner.review_users.ensure_many('tiki', rows) == [1, 1, 2, 3, 4]
    assert len(list((tmp_path / 'synthetic/review_users').glob('*.jsonl'))) == 2
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0] == 4
    await runner.close()
    runner, _, _ = await fixture_runner(tmp_path)
    assert runner.review_users.ensure_many('tiki', rows) == [1, 1, 2, 3, 4]
    await runner.close()


async def test_failed_review_page_does_not_advance_checkpoint_or_duplicate_users(tmp_path, monkeypatch):
    runner, _, page = await fixture_runner(tmp_path)
    source = TikiSource(runner.settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki', '500', URL)
    runner.settings.privacy.collect_reviewer_names = True
    page.url = URL
    original = runner.store.append_many
    monkeypatch.setattr(runner.store, 'append_many', lambda *args: (_ for _ in ()).throw(OSError('Disk failure')))
    with pytest.raises(OSError):
        await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html(last_page=1))
    job = runner.state.db.execute('SELECT status,last_page FROM review_jobs').fetchone()
    assert tuple(job) == ('PENDING', None)
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 0
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0] == 1
    monkeypatch.setattr(runner.store, 'append_many', original)
    await runner._collect_reviews(page, source, {'product_id': '500', 'url': URL}, review_html(last_page=1))
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0] == 1
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0] == 1
    await runner.close()


async def test_obstacle_audit_budget_expires_during_review_backfill(tmp_path, monkeypatch):
    runner, _, _ = await fixture_runner(tmp_path)
    runner.obstacle_audits_remaining = 4
    runner.optimization_audits_remaining = 2
    current = AsyncMock(return_value=None)
    legacy = AsyncMock(return_value=None)
    monkeypatch.setattr('collector.runner.page_obstacle', current)
    monkeypatch.setattr('collector.runner.page_obstacle_legacy', legacy)
    for _ in range(10):
        assert await runner._obstacle(None, {}) is None
    assert current.await_count == 10 and legacy.await_count == 4
    assert runner.obstacle_audits_remaining == 0
    assert runner.optimization_audits_remaining == 2
    current.return_value = 'CAPTCHA_REQUIRED'
    assert await runner._obstacle(None, {}) == 'CAPTCHA_REQUIRED'
    runner.obstacle_audits_remaining = 1
    with pytest.raises(CollectorPaused, match='OBSTACLE_MISMATCH'):
        await runner._obstacle(None, {})
    await runner.close()
