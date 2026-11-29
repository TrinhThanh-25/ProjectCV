"""Inspect public review pagination controls without saving profile/page data."""
import asyncio
import argparse
import json
from contextlib import AsyncExitStack
from pathlib import Path
from uuid import uuid4

from playwright.async_api import async_playwright

from collector.browser.policy import RobotsPolicy
from collector.browser.chrome import ChromeBrowser
from collector.browser.verification import page_obstacle
from collector.config import load_settings
from collector.sources.tiki.source import TikiSource
from collector.sources.tiki.pagination import click_review_page
from collector.util.events import Events
from collector.util.errors import CollectorPaused
from protego import Protego

URL = 'https://tiki.vn/bep-doi-dien-tu-sunhouse-shb82032-ec-hang-chinh-hang-p275068671.html'
ROOT = Path(__file__).resolve().parents[1]


async def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--persist', action='store_true', help='Validate batched persistence in an isolated smoke dataset')
    parser.add_argument('--url', default=URL, help='Public product URL for the smoke test')
    parser.add_argument('--configured-profile', action='store_true', help='Use the configured crawler Chrome profile')
    args = parser.parse_args()
    settings = load_settings(ROOT / 'config/tiki.yaml')
    if args.persist:
        settings.storage.dataset_dir = ROOT / '.test-runs' / ('live-review-batch-' + uuid4().hex[:8])
        settings.storage.dataset_dir.mkdir(parents=True)
        settings.storage.min_free_gb = 0
    source = TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    robots = RobotsPolicy(Events(settings.storage.dataset_dir))
    try:
        async with AsyncExitStack() as stack:
            if args.configured_profile:
                chrome = await stack.enter_async_context(ChromeBrowser(settings.browser, Events(settings.storage.dataset_dir)))
                browser = chrome.context
            else:
                playwright = await stack.enter_async_context(async_playwright())
                browser = await playwright.chromium.launch(channel='chrome', headless=True)
                stack.push_async_callback(browser.close)
            page = await browser.new_page()
            try:
                allowed = await robots.allowed(args.url)
            except CollectorPaused as exc:
                if str(exc) != 'ROBOTS_INVALID_RESPONSE':
                    raise
                policy = await page.goto('https://tiki.vn/robots.txt', wait_until='domcontentloaded')
                text = await page.locator('body').inner_text()
                if policy.status != 200 or '<html' in text.lower() or 'user-agent' not in text.lower():
                    raise
                robots.cache['https://tiki.vn'] = Protego.parse(text)
                allowed = await robots.allowed(args.url)
            if not allowed:
                raise RuntimeError('Robots disallowed')
            response = await page.goto(args.url, wait_until='load')
            await page.wait_for_timeout(2000)
            if response.status >= 400 or await page_obstacle(page, source.selectors):
                raise RuntimeError('Public access unavailable')
            await page.locator('#customer-review-widget-id').scroll_into_view_if_needed()
            await page.wait_for_timeout(3000)
            content = await page.content()
            result = source.review_page(content, page.url)
            print(json.dumps({'initial': {'entries': len(result.entries), 'page': result.page,
                                        'last_page': result.last_page, 'total': result.total}}))
            if args.persist:
                from collector.runner import Runner
                from collector.reports import validate, audit_tiki_privacy
                from collector.storage.jsonl import iter_jsonl
                runner = Runner(settings, ROOT / 'config/selectors')
                runner.robots.cache.update(robots.cache)
                product_id = source.product_identity(page.url)[0]
                runner.state.enqueue_review('tiki', product_id, page.url)
                try:
                    content, reason = await runner._navigate(page, args.url, source)
                    if reason is not None:
                        raise RuntimeError(f'Product navigation failed: {reason}')
                    result = source.review_page(content, page.url)
                    for kind, raw, record in sorted(source.fetch_catalog(content, page.url), key=lambda row: row[0] == 'products'):
                        await runner._persist(source, kind, raw, record)
                    await runner._collect_reviews(page, source, {'product_id': product_id, 'url': page.url}, content)
                    await runner.images.drain()
                    reviews = list(iter_jsonl(settings.storage.dataset_dir, 'reviews'))
                    image_count = sum(len(row['images']) for row in reviews)
                    downloaded = sum(bool(image.get('localPath')) for row in reviews for image in row['images'])
                    job = dict(runner.state.db.execute('SELECT status,coverage,last_page FROM review_jobs').fetchone())
                    report = {'savedReviews': len(reviews), 'total': result.total,
                              'reviewImages': image_count, 'downloadedImages': downloaded, 'job': job,
                              'valid': validate(settings.storage.dataset_dir)['valid'],
                              'privacyValid': audit_tiki_privacy(settings.storage.dataset_dir)['valid'],
                              'reviewDelayMs': settings.crawler.review_delay_range(),
                              'productDelayMs': settings.crawler.product_delay_range(),
                              'checkpointEveryReviews': settings.crawler.review_checkpoint_every,
                              'progressCheckpoints': runner.timings.counters.get('review_progress_checkpoints', 0)}
                    print(json.dumps(report))
                    if len(reviews) != result.total or downloaded != image_count or not report['valid'] or not report['privacyValid']:
                        raise RuntimeError('Live batch verification failed')
                finally:
                    await runner.close()
                return
            async def check():
                if await page_obstacle(page, source.selectors):
                    raise CollectorPaused('Public verification required')

            async def pace():
                await robots.pace(page.url, 2)
                await check()

            ids = {record['sourceId'] for _, record in result.entries}
            pages = [result.page]
            image_count = sum(len(record['images']) for _, record in result.entries)
            while result.page < result.last_page:
                result = await click_review_page(page, source, result, pace, check)
                if result is None:
                    raise RuntimeError('Pagination unavailable')
                pages.append(result.page)
                ids.update(record['sourceId'] for _, record in result.entries)
                image_count += sum(len(record['images']) for _, record in result.entries)
            print(json.dumps({'pages': pages, 'uniqueReviews': len(ids), 'total': result.total,
                              'complete': len(ids) == result.total, 'reviewImages': image_count}))
    finally:
        await robots.close()


if __name__ == '__main__':
    asyncio.run(main())
