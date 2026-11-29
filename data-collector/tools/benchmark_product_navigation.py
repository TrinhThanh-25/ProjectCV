"""Verify progressively faster public product loading against current behavior."""
import asyncio
import hashlib
import json
import sqlite3
import time
from collections import Counter
from pathlib import Path
from uuid import uuid4

from protego import Protego

from collector.browser.chrome import ChromeBrowser
from collector.config import load_settings
from collector.runner import Runner
from collector.sources.tiki.equivalence import comparable, verify_snapshot
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused, ParseFailure

ROOT = Path(__file__).resolve().parents[1]
STAGES = [(1000, 2000), (500, 1000), (200, 500), (50, 200), (0, 50), (0, 0)]


def urls(root):
    path = root / 'indexes/crawl_state.sqlite'
    with sqlite3.connect(path.as_uri() + '?mode=ro', uri=True) as db:
        rows = db.execute("SELECT path,offset,length FROM records WHERE kind='products' ORDER BY rowid DESC LIMIT 4").fetchall()
        rows += db.execute("SELECT path,offset,length FROM records WHERE kind='products' ORDER BY rowid LIMIT 4").fetchall()
    result = []
    for path, offset, length in rows:
        with (root / path).open('rb') as stream:
            stream.seek(offset)
            record = json.loads(stream.read(length))
        if record['sourceUrl'] not in result:
            result.append(record['sourceUrl'])
    return result


def digest(value):
    return hashlib.sha256(json.dumps(comparable(value), ensure_ascii=False, sort_keys=True).encode()).hexdigest()


async def main():
    settings = load_settings(ROOT / 'config/tiki.yaml')
    production = settings.storage.dataset_dir
    samples = urls(production)
    settings.storage.dataset_dir = ROOT / '.test-runs' / ('product-navigation-' + uuid4().hex[:8])
    settings.storage.dataset_dir.mkdir(parents=True)
    settings.storage.min_free_gb = 0
    settings.crawler.verify_optimization_pages = 0
    runner = Runner(settings, ROOT / 'config/selectors')
    runner.timings.start()
    source = TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    baseline = {}
    reports = []
    selected = None
    failure = None
    try:
        async with ChromeBrowser(settings.browser, runner.events) as chrome:
            page = await chrome.context.new_page()
            try:
                await runner.robots.allowed(samples[0])
            except CollectorPaused as exc:
                if str(exc) != 'ROBOTS_INVALID_RESPONSE':
                    raise
                response = await page.goto('https://tiki.vn/robots.txt', wait_until='domcontentloaded')
                text = await page.locator('body').inner_text()
                if response.status != 200 or '<html' in text.lower() or 'user-agent' not in text.lower():
                    raise
                runner.robots.cache['https://tiki.vn'] = Protego.parse(text)
            for stage, (low, high) in enumerate(STAGES):
                settings.crawler.product_delay_min_ms = low
                settings.crawler.product_delay_max_ms = high
                products = []
                started = time.perf_counter()
                for url in samples:
                    nav_start = time.perf_counter()
                    content, reason = await runner._navigate(page, url, source)
                    elapsed = time.perf_counter() - nav_start
                    if reason:
                        raise CollectorPaused('Product navigation unavailable: ' + reason)
                    records = source.fetch_catalog(content, page.url)
                    review = source.review_page(content, page.url)
                    links = list(source.discover_links(content, page.url))[:settings.crawler.max_links_per_page]
                    # Current fast HTML must also match the independent parser,
                    # not just a previous snapshot cached by the shared parser.
                    from itertools import islice
                    discovery = list(islice(source.discover_links(content, page.url), settings.crawler.max_links_per_page))
                    discovery.sort(key=lambda entry: entry[1] != 'product')
                    verify_snapshot(source, content, page.url, records,
                                    discovery[:settings.crawler.queue_batch_size],
                                    settings.crawler.max_links_per_page, settings.crawler.queue_batch_size)
                    projection = {'records': records, 'initialReviews': review}
                    identity = source.product_identity(page.url)[0]
                    fingerprint = digest(projection)
                    if stage == 0:
                        baseline[identity] = fingerprint
                    elif baseline[identity] != fingerprint:
                        raise CollectorPaused(f'PRODUCT_SNAPSHOT_MISMATCH: {identity}; faster configuration rejected')
                    counts = dict(Counter(kind for kind, _, _ in records))
                    products.append({'productId': identity, 'navigationSeconds': round(elapsed, 4),
                                     'records': counts, 'imageUrls': sum(len(record.get('images', [])) for _, _, record in records),
                                     'initialReviews': len(review.entries), 'reviewTotal': review.total,
                                     'reviewImageUrls': sum(len(record['images']) for _, record in review.entries),
                                     'discoveryLinks': len(links), 'identical': True})
                report = {'delayMs': [low, high], 'products': products,
                          'secondsPerProduct': round((time.perf_counter() - started) / len(products), 4),
                          'navigationSecondsPerProduct': round(sum(p['navigationSeconds'] for p in products) / len(products), 4)}
                selected = [low, high]
                reports.append(report)
                print(json.dumps(report), flush=True)
    except (CollectorPaused, ParseFailure) as exc:
        failure = str(exc)
    finally:
        await runner.close()
        result = {'stages': reports, 'selectedDelayMs': selected, 'failure': failure,
                  'environment': 'configured crawler Chrome profile; isolated test dataset',
                  'adaptiveRender': settings.crawler.adaptive_product_render,
                  'fallbackRenderWaitMs': settings.crawler.render_wait_ms,
                  'fallbackScrollSteps': settings.crawler.scroll_steps}
        output = production / 'metadata/product-navigation-benchmark.json'
        output.write_text(json.dumps(result, indent=2), encoding='utf-8')
        print(json.dumps({'selectedDelayMs': selected, 'failure': failure}), flush=True)


if __name__ == '__main__':
    asyncio.run(main())
