"""Measure an independent public review sample without touching the active crawler."""
import asyncio
import json
import math
from pathlib import Path
from unittest.mock import patch
from uuid import uuid4

from playwright.async_api import async_playwright
from protego import Protego

from collector.browser.policy import RobotsPolicy
from collector.browser.verification import page_obstacle
from collector.config import load_settings
from collector.sources.tiki import pagination
from collector.sources.tiki.profiling import PaginationProfile, TimedPage
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused
from collector.util.events import Events, utc_now

ROOT = Path(__file__).resolve().parents[1]
URLS = [
    'https://tiki.vn/bo-hop-com-giu-nhiet-pump-vacuum-lunch-box-locknlock-lhc8052s02-5pcs-3-hop-1-tui-1-bo-muong-dia-p271539474.html',
    'https://tiki.vn/hop-com-cam-dien-doi-moi-chinh-hang-miniin-ham-nong-giu-nhiet-nau-chin-com-va-thuc-an-2-tang-nho-gon-4-bat-innox-khong-gi-tang-kem-bo-dua-va-thia-da-chuc-nang-de-dang-ve-sinh-p148810239.html',
    'https://tiki.vn/bep-doi-dien-tu-sunhouse-shb82032-ec-hang-chinh-hang-p275068671.html',
]
GROUPS = {
    'widget_lookup': ['widget_lookup', 'locator_setup'],
    'widget_scroll': ['widget_scroll'],
    'button_ready': ['button_visible', 'button_enabled', 'button_attribute'],
    'before_checks': ['before_checks'],
    'button_click': ['button_click'],
    'response_wait_after_click': ['response_wait_after_click', 'response_resolve'],
    'body_read': ['body_read'],
    'json_decode': ['json_decode'],
    'after_checks': ['after_checks'],
    'review_fields': ['review_fields'],
    'listener_setup': ['response_listener_setup'],
}


def describe(values):
    values = sorted(values)
    return {'samples': len(values), 'meanMs': round(sum(values) / len(values) * 1000, 4),
            'p95Ms': round(values[math.ceil(len(values) * .95) - 1] * 1000, 4)}


def summarize(profile, products, failure):
    rows = profile.samples
    total = sum(row['total'] for row in rows)
    groups = {}
    if rows:
        for name, stages in GROUPS.items():
            values = [sum(row.get(stage, 0) for stage in stages) for row in rows]
            groups[name] = {**describe(values), 'percent': round(sum(values) / total * 100, 4)}
        rest = [max(0, row['total'] - sum(row.get(stage, 0) for stages in GROUPS.values() for stage in stages))
                for row in rows]
        groups['other'] = {**describe(rest), 'percent': round(sum(rest) / total * 100, 4)}
    network = {}
    for name in ('network_ttfb', 'network_body'):
        values = [row[name] for row in rows if name in row]
        if values:
            network[name] = describe(values)
    return {'updatedAt': utc_now(), 'environment': 'independent headless Chrome; active crawler unchanged',
            'scope': 'successful review pagination calls only; initial product loading excluded',
            'totalCalls': len(rows), 'pagination': describe([row['total'] for row in rows]) if rows else None,
            'exclusiveStages': groups, 'overlappingNetworkIndicators': network,
            'networkNote': 'TTFB/body resource timings can overlap button_click and body_read; do not add them to exclusive stages',
            'products': products, 'failure': failure}


async def main():
    settings = load_settings(ROOT / 'config/tiki.yaml')
    source = TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    isolated = ROOT / '.test-runs' / ('review-profile-' + uuid4().hex[:8])
    isolated.mkdir(parents=True)
    robots = RobotsPolicy(Events(isolated))
    profile = PaginationProfile()
    products = []
    failure = None
    original_parse = pagination.parse_review_response

    def measured_parse(*args, **kwargs):
        with profile.step('review_fields'):
            return original_parse(*args, **kwargs)

    try:
        async with async_playwright() as playwright:
            browser = await playwright.chromium.launch(channel='chrome', headless=True)
            try:
                page = await browser.new_page()
                timed_page = TimedPage(page, profile)
                try:
                    await robots.allowed(URLS[0])
                except CollectorPaused as exc:
                    if str(exc) != 'ROBOTS_INVALID_RESPONSE':
                        raise
                    response = await page.goto('https://tiki.vn/robots.txt', wait_until='domcontentloaded')
                    text = await page.locator('body').inner_text()
                    if response.status != 200 or '<html' in text.lower() or 'user-agent' not in text.lower():
                        raise
                    robots.cache['https://tiki.vn'] = Protego.parse(text)

                async def check():
                    if await page_obstacle(page, source.selectors):
                        raise CollectorPaused('Public verification required')

                async def before():
                    with profile.step('before_checks'):
                        if not await robots.allowed(page.url):
                            raise CollectorPaused('Robots disallowed')
                        await robots.pace(page.url, 0)
                        await check()

                async def after():
                    with profile.step('after_checks'):
                        await check()

                with patch.object(pagination, 'parse_review_response', measured_parse):
                    for url in URLS:
                        if not await robots.allowed(url):
                            raise CollectorPaused('Robots disallowed')
                        await robots.pace(url, 2)
                        response = await page.goto(url, wait_until='load')
                        if response.status >= 400:
                            raise CollectorPaused('Public access unavailable')
                        await check()
                        await page.locator('#customer-review-widget-id').scroll_into_view_if_needed()
                        await page.wait_for_timeout(1500)
                        current = source.review_page(await page.content(), page.url)
                        if not current.available or current.page != 1 or not current.entries:
                            raise CollectorPaused('Initial review page unavailable')
                        ids = {record['sourceId'] for _, record in current.entries}
                        images = sum(len(record['images']) for _, record in current.entries)
                        while current.page < current.last_page:
                            result = await profile.collect(lambda: pagination.click_review_page(
                                timed_page, source, current, before, after))
                            if result is None:
                                raise CollectorPaused('Pagination unavailable')
                            for _, record in result.entries:
                                if record['sourceId'] in ids:
                                    raise CollectorPaused('Repeated review ID')
                                ids.add(record['sourceId'])
                                images += len(record['images'])
                            current = result
                        if len(ids) != current.total:
                            raise CollectorPaused('Review count mismatch')
                        products.append({'productId': source.product_identity(page.url)[0],
                                         'reviews': len(ids), 'total': current.total, 'images': images})
                        print(json.dumps(products[-1]), flush=True)
            finally:
                await browser.close()
    except CollectorPaused as exc:
        # Preserve successful measurements; never bypass a challenge or retry
        # faster after an access limit. This is only the independent probe.
        failure = str(exc)
    finally:
        await robots.close()
        report = summarize(profile, products, failure)
        (isolated / 'report.json').write_text(json.dumps(report, indent=2), encoding='utf-8')
        output = settings.storage.dataset_dir / 'metadata/review-pagination-profile.json'
        output.write_text(json.dumps(report, indent=2), encoding='utf-8')
        print(json.dumps(report), flush=True)


if __name__ == '__main__':
    asyncio.run(main())
