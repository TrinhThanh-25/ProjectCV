"""Diagnose only public UI review responses; never save response bodies."""
import asyncio
import argparse
import json
import re
import sqlite3
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

from protego import Protego

from collector.browser.chrome import ChromeBrowser
from collector.config import load_settings
from collector.runner import Runner
from collector.sources.tiki.pagination import click_review_page
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused

ROOT = Path(__file__).resolve().parents[1]


async def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('product_id')
    parser.add_argument('--delay-ms', type=int, default=0)
    args = parser.parse_args()
    settings = load_settings(ROOT / 'config/tiki.yaml')
    production = settings.storage.dataset_dir
    with sqlite3.connect((production / 'indexes/crawl_state.sqlite').as_uri() + '?mode=ro', uri=True) as db:
        url = db.execute('SELECT url FROM review_jobs WHERE product_id=?', (args.product_id,)).fetchone()[0]
    settings.storage.dataset_dir = ROOT / '.test-runs/review-response-diagnostic'
    runner = Runner(settings, ROOT / 'config/selectors')
    source = TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')
    last = None
    try:
        async with ChromeBrowser(settings.browser, runner.events) as chrome:
            page = await chrome.context.new_page()
            try:
                await runner.robots.allowed(url)
            except CollectorPaused as exc:
                if str(exc) != 'ROBOTS_INVALID_RESPONSE':
                    raise
                response = await page.goto('https://tiki.vn/robots.txt', wait_until='domcontentloaded')
                text = await page.locator('body').inner_text()
                if response.status != 200 or '<html' in text.lower() or 'user-agent' not in text.lower():
                    raise
                runner.robots.cache['https://tiki.vn'] = Protego.parse(text)

            def observe(response):
                nonlocal last
                parsed = urlsplit(response.url)
                if source.is_catalog_host(response.url) and parsed.path == '/api/v2/reviews':
                    last = response
            page.on('response', observe)
            content, reason = await runner._navigate(page, url, source)
            if reason:
                raise CollectorPaused(reason)
            result = source.review_page(content, page.url)
            print(json.dumps({'initialPage': result.page, 'lastPage': result.last_page, 'total': result.total}), flush=True)

            async def check():
                if await runner._obstacle(page, source.selectors):
                    raise CollectorPaused('MANUAL_ACTION_REQUIRED')

            async def pace():
                await runner.robots.pace(page.url, args.delay_ms / 1000)
                await check()

            while result.page < result.last_page:
                target = result.page + 1
                try:
                    following = await click_review_page(page, source, result, pace, check)
                    if following is None:
                        raise CollectorPaused('PAGINATION_UI_UNAVAILABLE')
                    result = following
                    if result.page % 10 == 0:
                        print(json.dumps({'page': result.page}), flush=True)
                except CollectorPaused as exc:
                    report = {'failure': str(exc), 'targetPage': target, 'lastGoodPage': result.page}
                    if last is not None:
                        query = parse_qs(urlsplit(last.url).query)
                        report.update(status=last.status, productId=query.get('product_id'),
                                      page=query.get('page'), contentType=last.headers.get('content-type'))
                        body = await last.body()
                        report['bodyBytes'] = len(body)
                        report['html'] = body.lstrip().lower().startswith((b'<!doctype html', b'<html'))
                        report['challengeMarkers'] = any(marker in body.lower() for marker in
                            (b'cf-chl-', b'verify you are human', b'too many requests', b'unusual traffic', b'access denied'))
                        title = re.search(rb'<title[^>]*>(.*?)</title>', body, re.I | re.S)
                        report['errorTitle'] = title[1].decode('utf-8', errors='replace')[:120] if title else None
                    print(json.dumps(report), flush=True)
                    return
            print(json.dumps({'complete': True, 'lastPage': result.page, 'total': result.total}), flush=True)
    finally:
        await runner.close()


if __name__ == '__main__':
    asyncio.run(main())
