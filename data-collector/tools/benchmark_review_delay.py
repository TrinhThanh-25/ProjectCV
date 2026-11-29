"""Compare public UI review pagination at successively smaller pacing intervals."""
import asyncio
import argparse
import importlib.util
import hashlib
import json
import random
import re
import time
from pathlib import Path
from urllib.parse import urlsplit

from protego import Protego

from collector.browser.chrome import ChromeBrowser
from collector.browser.policy import RobotsPolicy
from collector.browser.verification import page_obstacle
from collector.config import load_settings
from collector.sources.tiki.equivalence import comparable
from collector.sources.tiki.pagination import click_review_page
from collector.sources.tiki.source import TikiSource
from collector.sources.tiki.privacy import catalog_text
from collector.util.errors import CollectorPaused
from collector.util.events import Events

ROOT = Path(__file__).resolve().parents[1]
URLS = [
    'https://tiki.vn/bo-hop-com-giu-nhiet-pump-vacuum-lunch-box-locknlock-lhc8052s02-5pcs-3-hop-1-tui-1-bo-muong-dia-p271539474.html',
    'https://tiki.vn/hop-com-cam-dien-doi-moi-chinh-hang-miniin-ham-nong-giu-nhiet-nau-chin-com-va-thuc-an-2-tang-nho-gon-4-bat-innox-khong-gi-tang-kem-bo-dua-va-thia-da-chuc-nang-de-dang-ve-sinh-p148810239.html',
    'https://tiki.vn/bep-doi-dien-tu-sunhouse-shb82032-ec-hang-chinh-hang-p275068671.html',
]
STAGES = [(1000, 2000), (500, 1000), (200, 500), (50, 200), (0, 50), (0, 0)]


def fingerprint(record):
    return hashlib.sha256(json.dumps(comparable(record), sort_keys=True, ensure_ascii=False).encode()).hexdigest()


async def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--before-module', type=Path, help='Compare saved pre-change pagination code with current code at zero delay')
    args = parser.parse_args()
    variants = None
    stages = STAGES
    if args.before_module:
        spec = importlib.util.spec_from_file_location('pagination_before_scroll_change', args.before_module.resolve())
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        variants = [('before', module.click_review_page), ('after', click_review_page)]
        stages = [(0, 0), (0, 0)]
    settings = load_settings(ROOT / 'config/tiki.yaml')
    source = TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    robots = RobotsPolicy(Events(settings.storage.dataset_dir))
    baseline = {}
    reports = []
    output = settings.storage.dataset_dir / ('metadata/review-scroll-benchmark.json' if variants else
                                              'metadata/review-delay-benchmark.json')
    try:
        async with ChromeBrowser(settings.browser, Events(settings.storage.dataset_dir)) as chrome:
            page = await chrome.context.new_page()
            last_review_response = None

            def observe(response):
                nonlocal last_review_response
                if source.is_catalog_host(response.url) and urlsplit(response.url).path == '/api/v2/reviews':
                    last_review_response = response

            page.on('response', observe)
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

            for stage, (low, high) in enumerate(stages):
                variant, paginate = variants[stage] if variants else ('delay_trial', click_review_page)
                products = []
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
                    result = source.review_page(await page.content(), page.url)
                    if not result.available or not result.entries or result.page != 1:
                        raise RuntimeError('Initial review page unavailable')
                    identity = source.product_identity(page.url)[0]
                    records = {}
                    images = 0
                    pages = 0
                    clicks = 0
                    started = time.perf_counter()

                    async def pace():
                        await robots.pace(page.url, random.uniform(low, high) / 1000)
                        await check()

                    while True:
                        pages += 1
                        for _, record in result.entries:
                            key = record['sourceId']
                            if key in records:
                                raise RuntimeError('Repeated review ID across pages')
                            records[key] = fingerprint(record)
                            images += len(record['images'])
                        if result.page == result.last_page:
                            break
                        try:
                            result = await paginate(page, source, result, pace, check)
                        except CollectorPaused as exc:
                            diagnostic = {'delayMs': [low, high], 'productId': identity,
                                          'nextPage': result.page + 1, 'failure': str(exc)}
                            if last_review_response is not None:
                                diagnostic['status'] = last_review_response.status
                                diagnostic['contentType'] = last_review_response.headers.get('content-type')
                                diagnostic['fromServiceWorker'] = last_review_response.from_service_worker
                                diagnostic['cacheHeaders'] = {key: value for key, value in last_review_response.headers.items()
                                                              if key in ('age', 'cache-control', 'x-cache', 'retry-after', 'server')}
                                try:
                                    body = await last_review_response.body()
                                    diagnostic['bodyBytes'] = len(body)
                                    diagnostic['htmlResponse'] = body.lstrip().lower().startswith((b'<!doctype html', b'<html'))
                                    diagnostic['verificationResponse'] = any(marker in body.lower() for marker in
                                                                             (b'captcha', b'cf-chl-', b'just a moment', b'verify you are human'))
                                    title = re.search(rb'<title[^>]*>(.*?)</title>', body, re.I | re.S)
                                    diagnostic['publicErrorTitle'] = catalog_text(title[1].decode('utf-8', errors='replace')) if title else None
                                except Exception:
                                    diagnostic['bodyUnavailable'] = True
                            print(json.dumps(diagnostic), flush=True)
                            reports.append({'variant': variant, 'failedStage': diagnostic, 'completedProducts': products})
                            output.write_text(json.dumps(reports, indent=2), encoding='utf-8')
                            raise
                        if result is None:
                            reports.append({'variant': variant, 'failedStage': {
                                'productId': identity, 'failure': 'Pagination unavailable',
                                'pagesRead': pages, 'reviewsRead': len(records)}, 'completedProducts': products})
                            output.write_text(json.dumps(reports, indent=2), encoding='utf-8')
                            raise RuntimeError('Pagination unavailable')
                        clicks += 1
                    elapsed = time.perf_counter() - started
                    if len(records) != result.total:
                        raise RuntimeError(f'Review count mismatch for {identity}: {len(records)}/{result.total}')
                    if stage == 0:
                        baseline[identity] = records
                    elif records != baseline[identity]:
                        raise RuntimeError(f'Review fields/IDs/images changed at stage {low}-{high} for {identity}')
                    products.append({'variant': variant, 'productId': identity, 'reviews': len(records), 'images': images,
                                     'pages': pages, 'clicks': clicks, 'seconds': round(elapsed, 3),
                                     'secondsPerClick': round(elapsed / clicks, 3), 'identical': True})
                    print(json.dumps({'delayMs': [low, high], **products[-1]}), flush=True)
                report = {'variant': variant, 'delayMs': [low, high], 'products': products,
                          'secondsPerClick': round(sum(p['seconds'] for p in products) / sum(p['clicks'] for p in products), 3)}
                reports.append(report)
                output.write_text(json.dumps(reports, indent=2), encoding='utf-8')
                print(json.dumps({'stageComplete': report}), flush=True)
    finally:
        await robots.close()


if __name__ == '__main__':
    asyncio.run(main())
