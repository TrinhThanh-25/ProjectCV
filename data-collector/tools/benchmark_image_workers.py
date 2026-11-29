"""Compare bounded worker counts on the same observed public image URLs."""
import asyncio
import json
import sqlite3
import time
from pathlib import Path
from uuid import uuid4

from collector.config import load_settings
from collector.storage.budget import DiskBudget
from collector.storage.images import ImageStore
from collector.storage.state import CrawlState
from collector.util.events import Events
from collector.util.errors import SourceLimited
from collector.util.timing import Timings

ROOT = Path(__file__).resolve().parents[1]


async def main():
    settings = load_settings(ROOT / 'config/tiki.yaml')
    production = settings.storage.dataset_dir
    with sqlite3.connect((production / 'indexes/image_index.sqlite').as_uri() + '?mode=ro', uri=True) as db:
        # Mix the current backlog with verified older images, avoiding a cache-only benchmark.
        pending = db.execute("SELECT source,url,kind,hosts,NULL FROM download_queue WHERE status='PENDING' ORDER BY rowid LIMIT 24").fetchall()
        known = db.execute("SELECT u.source,u.url,'reviews',?,u.sha256 FROM urls u WHERE u.source='tiki' "
                           'ORDER BY u.rowid DESC LIMIT 24', (json.dumps(['tikicdn.com']),)).fetchall()
    sample = list({(row[0], row[1]): row for row in pending + known}.values())
    if not sample:
        raise RuntimeError('No observed image sample')
    results = []
    benchmark_root = ROOT / '.test-runs' / ('image-workers-' + uuid4().hex[:8])
    for concurrency in (4, 6, 8):
        stage = settings.model_copy(deep=True)
        stage.storage.dataset_dir = benchmark_root / str(concurrency)
        stage.storage.min_free_gb = 0
        stage.crawler.image_concurrency = concurrency
        stage.crawler.image_max_attempts = 1
        state = CrawlState(stage.storage.dataset_dir)
        state.close()
        timings = Timings(stage.storage.dataset_dir, enabled=True)
        store = ImageStore(stage.storage.dataset_dir, stage.storage, stage.crawler,
                           DiskBudget(stage.storage.dataset_dir, stage.storage), Events(stage.storage.dataset_dir), timings=timings)
        start = time.monotonic()
        print(json.dumps({'stageStarted': concurrency, 'sample': len(sample)}), flush=True)
        try:
            for source, url, kind, hosts, _ in sample:
                await store.enqueue(source, [url], kind, json.loads(hosts))
            await store.drain()
            elapsed = time.monotonic() - start
            completed = store.db.execute("SELECT COUNT(*) FROM download_queue WHERE status='COMPLETED'").fetchone()[0]
            failures = store.db.execute("SELECT COUNT(*) FROM download_queue WHERE status='FAILED'").fetchone()[0]
            mismatch = 0
            for source, url, _, _, expected in sample:
                row = store.db.execute('SELECT sha256 FROM urls WHERE source=? AND url=?', (source, url)).fetchone()
                mismatch += bool(expected and row and row[0] != expected)
            result = {'concurrency': concurrency, 'sample': len(sample), 'completed': completed,
                      'failed': failures, 'seconds': round(elapsed, 3), 'successfulImagesPerMinute': round(completed * 60 / elapsed, 2),
                      'errorRate': failures / len(sample), 'hashMismatches': mismatch,
                      'httpFailures': list(map(list, store.db.execute('SELECT http_status,COUNT(*) FROM download_queue WHERE http_status IS NOT NULL GROUP BY http_status')))}
            results.append(result)
            print(json.dumps(result), flush=True)
        except SourceLimited:
            print(json.dumps({'stopped': 'image_access_or_rate_limit', 'concurrency': concurrency}), flush=True)
            raise
        finally:
            await store.close()
    eligible = [row for row in results if row['errorRate'] <= results[0]['errorRate'] and row['hashMismatches'] == 0]
    chosen = max(eligible, key=lambda row: row['successfulImagesPerMinute'])
    report = {'results': results, 'selectedConcurrency': chosen['concurrency'], 'sampleSize': len(sample),
              'selection': 'highest successful throughput with no higher error rate or known-image hash mismatches'}
    output = production / 'metadata/image-workers-benchmark.json'
    output.write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps({'selectedConcurrency': chosen['concurrency'], 'report': str(output)}), flush=True)


if __name__ == '__main__':
    asyncio.run(main())
