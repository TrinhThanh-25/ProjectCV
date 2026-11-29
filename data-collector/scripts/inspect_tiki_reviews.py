"""Inspect public review markup/schema without exporting account state."""
import asyncio
import json
import re
import sys
from pathlib import Path
from urllib.parse import urlsplit

from bs4 import BeautifulSoup

from collector.browser.chrome import ChromeBrowser
from collector.config import load_settings
from collector.runner import Runner
from collector.sources.tiki.source import TikiSource
from collector.storage.lock import DatasetLock


ROOT = Path(__file__).resolve().parents[1]
sys.stdout.reconfigure(encoding="utf-8")
URL = "https://tiki.vn/bo-hop-com-giu-nhiet-lock-lock-easy-carry-2l-lhc8039-co-tui-1-hop-720ml-2-hop-420ml-kem-1-bo-muong-va-nia-p53583472.html"


async def main():
    settings = load_settings(ROOT / "config/tiki.yaml")
    with DatasetLock(settings.storage.dataset_dir):
        runner = Runner(settings, ROOT / "config/selectors")
        source = TikiSource(settings.sources["tiki"], ROOT / "config/selectors/tiki.yaml")
        try:
            async with ChromeBrowser(settings.browser, runner.events) as browser:
                page = await browser.context.new_page()
                html, reason = await runner._navigate(page, URL, source)
                if reason:
                    print(reason)
                    return
                section = page.locator(".customer-reviews, [data-view-id='pdp_product_review']").first
                if await section.count():
                    await section.scroll_into_view_if_needed()
                    await asyncio.sleep(3)
                soup = BeautifulSoup(await page.content(), "html.parser")
                print('current_url', page.url)
                print('title', await page.title())
                print("review_classes", sorted({node.get('class')[0] for node in soup.select('[class]') if any('review' in name.lower() for name in node.get('class', []))})[:80])
                print("review_nodes", len(soup.select('.review-comment')))
                node = soup.select_one('script#__NEXT_DATA__')
                state = json.loads(node.get_text()).get('props', {}).get('initialState', {}).get('productv2', {}) if node else {}
                review = state.get('reviewData', {})
                print('review_state_keys', list(review) if isinstance(review, dict) else type(review).__name__)
                response = review.get('response', {}) if isinstance(review, dict) else {}
                print('response_keys', list(response) if isinstance(response, dict) else type(response).__name__)
                print('paging', {k:v for k,v in response.get('paging', {}).items() if 'url' not in k.lower()})
                print('review_count', response.get('reviews_count'))
                print('review_rows', len(response.get('data', [])))
                print('review_labels', [(str(text)[:100], [(p.name,p.get('class')) for p in list(text.parents)[:3]]) for text in soup.find_all(string=re.compile('đánh giá|nhận xét|review', re.I)) if text.parent.name not in ('script','style')][:25])
                await page.evaluate('window.scrollTo(0,document.body.scrollHeight)')
                await asyncio.sleep(4)
                soup = BeautifulSoup(await page.content(), 'html.parser')
                print('review_labels_bottom', [(str(text)[:100], [(p.name,p.get('class')) for p in list(text.parents)[:3]]) for text in soup.find_all(string=re.compile('đánh giá|nhận xét|review', re.I)) if text.parent.name not in ('script','style')][:25])
                print('document_height', await page.evaluate('document.body.scrollHeight'))
                for key in ('data', 'reviews'):
                    rows = response.get(key, []) if isinstance(response, dict) else []
                    if isinstance(rows, list) and rows and isinstance(rows[0], dict):
                        print('public_review_keys', list(rows[0]))
                        print('author_keys', list(rows[0].get('created_by', {})))
                for row in response.get('data', [])[:1]:
                    print('image_keys', [list(image) if isinstance(image, dict) else type(image).__name__ for image in row.get('images', [])[:2]])
                    print('image_paths', [urlsplit(image.get('full_path','')).path for image in row.get('images', [])[:2] if isinstance(image, dict)])
                    print('review_product_id', row.get('product_id'))
                    content = row.get('content', '')
                    text_node = soup.find(string=lambda text: isinstance(text, str) and content and content[:30] in text)
                    print('review_dom_path', [(p.name,p.get('class')) for p in list(text_node.parents)[:7]] if text_node else [])
                headings = page.get_by_text('Đánh Giá - Nhận Xét', exact=False)
                print('heading_matches', await headings.count())
                if await headings.count():
                    await headings.first.scroll_into_view_if_needed()
                    await asyncio.sleep(3)
                    soup = BeautifulSoup(await page.content(), 'html.parser')
                    print('review_classes_after_scroll', sorted({' '.join(node.get('class',[])) for node in soup.select('[class]') if any('review' in name.lower() for name in node.get('class', []))})[:60])
                    for row in response.get('data', [])[:1]:
                        content = row.get('content', '')
                        text_node = soup.find(string=lambda text: isinstance(text, str) and content and content[:30] in text)
                        print('review_dom_path_after_scroll', [(p.name,p.get('class')) for p in list(text_node.parents)[:7]] if text_node else [])
                    print('review_buttons', [(button.get_text(' ',strip=True),button.get('aria-label')) for button in soup.select('button')][-40:])
                for node in soup.select('[class*=pagination]'):
                    print('pagination', str(node)[:2500])
        finally:
            await runner.close()


asyncio.run(main())
