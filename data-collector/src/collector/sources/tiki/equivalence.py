"""Compare shared parsing against independent parsing of the same HTML."""
from dataclasses import asdict, is_dataclass

from collector.sources.marketplace import MarketplaceSource
from collector.sources.tiki.parsers import parse_catalog
from collector.sources.tiki.reviews import parse_review_page
from collector.util.errors import CollectorPaused


def comparable(value):
    if is_dataclass(value):
        return comparable(asdict(value))
    if isinstance(value, dict):
        return {key: comparable(item) for key, item in value.items() if key != 'collectedAt'}
    if isinstance(value, (list, tuple)):
        return [comparable(item) for item in value]
    return value


def verify_snapshot(source, html, url, records, links, max_links, queue_batch_size, *, collect_reviews=True):
    identity = source.product_identity(url)[0]
    expected = parse_catalog(html, url, identity, source.settings, source.selectors)
    if comparable(records) != comparable(expected):
        raise CollectorPaused('OPTIMIZATION_CATALOG_MISMATCH: checkpoint preserved')
    from itertools import islice
    # Match the existing bounded discovery order before sorting by kind.
    expected_links = list(islice(((url, kind) for url, kind in MarketplaceSource.discover_links(source, html, url)
                                 if kind in {'product', 'discovery'}), max_links))
    expected_links.sort(key=lambda item: item[1] != 'product')
    if links[:queue_batch_size] != expected_links[:queue_batch_size]:
        raise CollectorPaused('OPTIMIZATION_DISCOVERY_MISMATCH: checkpoint preserved')
    reviews = source.review_page(html, url) if collect_reviews else None
    if collect_reviews:
        baseline_reviews = parse_review_page(html, url, identity, source.settings, source.selectors)
        if comparable(reviews) != comparable(baseline_reviews):
            raise CollectorPaused('OPTIMIZATION_REVIEW_MISMATCH: checkpoint preserved')
    by_kind = {}
    for kind, _, record in records:
        by_kind.setdefault(kind, []).append(record)
    return {
        'pages': 1,
        'products': len(by_kind.get('products', [])),
        'variants': len(by_kind.get('variants', [])),
        'categories': len(by_kind.get('categories', [])),
        'shops': len(by_kind.get('shops', [])),
        'reviews': len(reviews.entries) if reviews else 0,
        'product_images': sum(len(row.get('images', [])) for row in by_kind.get('products', [])),
        'variant_images': sum(len(row.get('images', [])) for row in by_kind.get('variants', [])),
        'review_images': sum(len(row.get('images', [])) for _, row in reviews.entries) if reviews else 0,
        'discovery_links': len(expected_links[:queue_batch_size])
    }
