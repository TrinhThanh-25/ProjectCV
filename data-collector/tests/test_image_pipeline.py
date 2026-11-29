import asyncio
import json
import sqlite3

import httpx
import pytest

from collector.storage.images import ImageStore
from collector.storage.budget import DiskBudget
from collector.config import CrawlerSettings, StorageSettings
from collector.util.events import Events
from collector.util.errors import SourceLimited
from test_images import binary_image, create_store


async def test_full_durable_queue_does_not_block_enqueue_and_survives_restart(tmp_path):
    gate = asyncio.Event()
    async def handler(request):
        await gate.wait()
        return httpx.Response(200, content=binary_image(), headers={'content-type': 'image/png'})
    store, client = create_store(tmp_path, handler)
    store.crawler.image_queue_blocking = False
    store.crawler.image_queue_max_pending = 1
    urls = [f'https://salt.tikicdn.com/{i}.png' for i in range(4)]
    try:
        for url in urls:
            await asyncio.wait_for(store.enqueue('tiki', [url], 'reviews', ['tikicdn.com']), 1)
        assert store.db.execute('SELECT COUNT(*) FROM download_queue').fetchone()[0] == 4
    finally:
        await store.close()
        await client.aclose()
    gate.set()
    store, client = create_store(tmp_path, handler)
    try:
        await asyncio.wait_for(store.drain(), 2)
        assert store.db.execute("SELECT COUNT(*) FROM download_queue WHERE status='COMPLETED'").fetchone()[0] == 4
    finally:
        await store.close()
        await client.aclose()


async def test_free_worker_takes_next_image_without_waiting_for_slow_batch(tmp_path):
    slow = asyncio.Event()
    third_started = asyncio.Event()
    async def handler(request):
        if request.url.path == '/slow':
            await slow.wait()
        if request.url.path == '/third':
            third_started.set()
        return httpx.Response(200, content=binary_image(), headers={'content-type': 'image/png'})
    store, client = create_store(tmp_path, handler)
    store.crawler.image_concurrency = 2
    try:
        await store.enqueue('tiki', [f'https://salt.tikicdn.com/{x}' for x in ['slow', 'fast', 'third']], 'reviews', ['tikicdn.com'])
        await asyncio.wait_for(third_started.wait(), 1)
        assert not slow.is_set()
        slow.set()
        await store.drain()
    finally:
        slow.set()
        await store.close()
        await client.aclose()


@pytest.mark.parametrize('status,expected', [(404, 'FAILED'), (500, 'RETRY_WAIT')])
async def test_failed_images_are_classified_without_immediate_retry(tmp_path, status, expected):
    calls = []
    def handler(request):
        calls.append(request)
        return httpx.Response(status)
    store, client = create_store(tmp_path, handler)
    try:
        await store.enqueue('tiki', ['https://salt.tikicdn.com/fail'], 'reviews', ['tikicdn.com'])
        await store.drain()
        row = store.db.execute('SELECT status,attempts,http_status,retry_after FROM download_queue').fetchone()
        assert tuple(row)[:3] == (expected, 1, status)
        assert (row['retry_after'] > 0) == (status == 500)
        assert len(calls) == 1
        assert store.db.execute('SELECT COUNT(*) FROM images').fetchone()[0] == 0
    finally:
        await store.close()
        await client.aclose()


async def test_delayed_retry_budget_and_success_clear_error_state(tmp_path):
    failures = [True]
    def handler(request):
        return (httpx.Response(503) if failures[0] else
                httpx.Response(200, content=binary_image(), headers={'content-type': 'image/png'}))
    store, client = create_store(tmp_path, handler)
    try:
        await store.enqueue('tiki', ['https://salt.tikicdn.com/retry'], 'reviews', ['tikicdn.com'])
        await store.drain()
        with store.db:
            store.db.execute('UPDATE download_queue SET retry_after=0')
        failures[0] = False
        # drain may have no active work yet, so explicitly claim the eligible retry.
        job = store._claim_image_jobs(1)[0]
        await store._download_job(job)
        assert tuple(store.db.execute('SELECT status,attempts,last_error,http_status,retry_after FROM download_queue').fetchone()) == (
            'COMPLETED', 2, None, None, 0)
    finally:
        await store.close()
        await client.aclose()


async def test_old_image_queue_migration_keeps_records_and_recovers_processing(tmp_path):
    (tmp_path / 'indexes').mkdir()
    with sqlite3.connect(tmp_path / 'indexes/image_index.sqlite') as db:
        db.execute('CREATE TABLE download_queue(source TEXT,url TEXT,kind TEXT,hosts TEXT,status TEXT,PRIMARY KEY(source,url))')
        db.execute('INSERT INTO download_queue VALUES(?,?,?,?,?)',
                   ('tiki', 'https://salt.tikicdn.com/a', 'reviews', json.dumps(['tikicdn.com']), 'PROCESSING'))
    settings = StorageSettings(min_free_gb=0)
    store = ImageStore(tmp_path, settings, CrawlerSettings(), DiskBudget(tmp_path, settings), Events(tmp_path))
    try:
        assert tuple(store.db.execute('SELECT status,attempts,retry_after,last_error,http_status FROM download_queue').fetchone()) == (
            'PENDING', 0, 0, None, None)
    finally:
        await store.close()


async def test_repeated_transient_image_failure_has_bounded_durable_attempts(tmp_path):
    calls = []
    def handler(request):
        calls.append(request)
        return httpx.Response(502)
    store, client = create_store(tmp_path, handler)
    try:
        with store.db:
            store.db.execute('INSERT INTO download_queue(source,url,kind,hosts) VALUES(?,?,?,?)',
                             ('tiki', 'https://salt.tikicdn.com/failed', 'reviews', json.dumps(['tikicdn.com'])))
        for attempt in range(1, 4):
            job = store._claim_image_jobs(1)[0]
            await store._download_job(job)
            row = store.db.execute('SELECT status,attempts,http_status FROM download_queue').fetchone()
            assert tuple(row) == ('FAILED' if attempt == 3 else 'RETRY_WAIT', attempt, 502)
            with store.db:
                store.db.execute('UPDATE download_queue SET retry_after=0')
        assert store._claim_image_jobs(1) == []
        assert len(calls) == 3
    finally:
        await store.close()
        await client.aclose()


@pytest.mark.parametrize('status', [401, 403, 429])
async def test_image_access_limits_still_pause_without_retry(tmp_path, status):
    calls = []
    def handler(request):
        calls.append(request)
        return httpx.Response(status)
    store, client = create_store(tmp_path, handler)
    try:
        with pytest.raises(SourceLimited):
            await store.download('tiki', 'https://salt.tikicdn.com/limited', 'reviews', ['tikicdn.com'])
        assert len(calls) == 1
        assert store.db.execute('SELECT COUNT(*) FROM images').fetchone()[0] == 0
    finally:
        await store.close()
        await client.aclose()
