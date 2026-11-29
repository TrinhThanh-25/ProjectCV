from unittest.mock import patch

import pytest

from collector.config import load_settings
from collector.sources.marketplace import MarketplaceSource
from collector.sources.tiki.equivalence import comparable, verify_snapshot
from collector.sources.tiki.parsers import parse_catalog
from collector.sources.tiki.reviews import parse_review_page
from collector.sources.tiki.source import TikiSource
from collector.util.errors import CollectorPaused, ParseFailure
from test_runner import ROOT
from test_tiki import catalog_page
from test_tiki_reviews import URL, review_html


def make_source():
    settings = load_settings(ROOT / 'config/tiki.yaml')
    return TikiSource(settings.sources['tiki'], ROOT / 'config/selectors/tiki.yaml')


@pytest.mark.parametrize('html', [catalog_page(), review_html(), catalog_page(999),
    (ROOT / 'tests/fixtures/tiki_product.html').read_text(encoding='utf-8'),
    catalog_page() + '<a href="/other-p123.html">Related</a>',
    '<h1>Product</h1><meta property="product:price:amount" content="25000">' +
    '<script type="application/ld+json">{"@type":"Product","name":"Fallback product","image":"https://salt.tikicdn.com/ts/product/a.jpg","offers":{"price":"25000","priceCurrency":"VND"}}</script>'])
def test_shared_catalog_reviews_and_links_equal_independent_parse(html):
    source = make_source()
    expected = parse_catalog(html, URL, '500', source.settings, source.selectors)
    expected_reviews = parse_review_page(html, URL, '500', source.settings, source.selectors)
    expected_links = [(url, kind) for url, kind in MarketplaceSource.discover_links(source, html, URL)
                      if kind in {'product', 'discovery'}]
    assert comparable(source.fetch_catalog(html, URL)) == comparable(expected)
    assert comparable(source.review_page(html, URL)) == comparable(expected_reviews)
    assert list(source.discover_links(html, URL)) == expected_links


def test_one_dom_per_exact_html_snapshot_and_cache_invalidation():
    from bs4 import BeautifulSoup
    source = make_source()
    html = review_html()
    with patch('collector.sources.tiki.page.BeautifulSoup', wraps=BeautifulSoup) as parse:
        source.prepare_html(html, URL)
        source.review_page(html, URL)
        source.fetch_catalog(html, URL)
        list(source.discover_links(html, URL))
        assert parse.call_count == 1
        changed = html + '<a href="/new-p123.html">Related</a>'
        assert ('https://tiki.vn/new-p123.html', 'product') in list(source.discover_links(changed, URL))
        assert parse.call_count == 2
        with pytest.raises(ParseFailure):
            source.fetch_catalog(changed, 'https://tiki.vn/other-p999.html')
        assert parse.call_count == 3


def test_review_cache_is_not_mutated_by_persistence():
    source = make_source()
    first = source.review_page(review_html(), URL)
    first.entries[0][1]['syntheticUserId'] = 123
    first.entries[0][1]['images'].clear()
    first.entries[0][0]['reviewerDisplayName'] = None
    second = source.review_page(review_html(), URL)
    assert 'syntheticUserId' not in second.entries[0][1]
    assert second.entries[0][1]['images']
    assert second.entries[0][0]['reviewerDisplayName'] == 'Public Label'


def test_empty_breadcrumbs_and_json_ld_do_not_mutate_shared_payload():
    source = make_source()
    html = catalog_page()
    import json
    from bs4 import BeautifulSoup
    soup = BeautifulSoup(html, 'html.parser')
    node = soup.select_one('#__NEXT_DATA__')
    data = json.loads(node.get_text())
    data['props']['initialState']['productv2']['productData']['response']['breadcrumbs'] = []
    node.string = json.dumps(data)
    html = str(soup) + '<script type="application/ld+json">{"@type":"BreadcrumbList","itemListElement":[{"item":{"name":"Cameras","url":"/cameras/c101"}}]}</script>'
    first = source.fetch_catalog(html, URL)
    second = source.fetch_catalog(html, URL)
    assert comparable(first) == comparable(second)
    assert source.prepare_html(html, URL).state['props']['initialState']['productv2']['productData']['response']['breadcrumbs'] == []


def test_live_equivalence_guard_catches_dropped_fields_and_reviews():
    source = make_source()
    html = review_html()
    links = list(source.discover_links(html, URL))
    links.sort(key=lambda item: item[1] != 'product')
    records = source.fetch_catalog(html, URL)
    summary = verify_snapshot(source, html, URL, records, links, 500, 500)
    assert summary['products'] == 1 and summary['reviews'] == 1 and summary['review_images'] == 1
    records[0][2]['images'] = []
    with pytest.raises(CollectorPaused, match='CATALOG_MISMATCH'):
        verify_snapshot(source, html, URL, records, links, 500, 500)
    source.prepare_html(html, URL).reviews.entries.clear()
    with pytest.raises(CollectorPaused, match='REVIEW_MISMATCH'):
        verify_snapshot(source, html, URL, source.fetch_catalog(html, URL), links, 500, 500)
