import json
from pathlib import Path

import pytest

from collector.config import load_settings
from collector.sources.lazada.source import LazadaSource
from collector.sources.shopee.source import ShopeeSource
from collector.sources.tiki.source import TikiSource
from collector.sources.parsers import image_candidates
from bs4 import BeautifulSoup
from collector.util.errors import ParseFailure
from collector.util.urls import public_url


ROOT = Path(__file__).resolve().parents[1]
SETTINGS = load_settings(ROOT / "config/settings.yaml")


def adapter(name, cls):
    return cls(SETTINGS.sources[name], ROOT / f"config/selectors/{name}.yaml")


def fixture(name):
    return (ROOT / "tests/fixtures" / name).read_text(encoding="utf-8")


def test_shopee_real_fields_no_auth_state():
    source = adapter("shopee", ShopeeSource)
    raw, product = source.fetch_product(fixture("shopee_product.html"), "https://shopee.vn/Tui-vai-i.100.201")
    assert product["sourceProductId"] == "201"
    assert product["sourceShopId"] == "100"
    assert product["rating"] == 4.8 and product["reviewCount"] == 120
    assert product["soldCount"] == 8300
    assert len(product["images"]) == 2
    assert product["images"][0]["isPrimary"]
    assert product["originalPrice"] is None
    assert "productStatus" not in product
    assert "PRIVATE" not in json.dumps(raw) and "access_token" not in json.dumps(raw)


def test_shop():
    _, shop = adapter("shopee", ShopeeSource).fetch_shop(fixture("shopee_shop.html"), "https://shopee.vn/shop/100")
    assert shop["sourceShopId"] == "100"
    assert shop["followerCount"] == 12500
    assert shop["rating"] == 4.9
    assert shop["avatar"] and shop["banner"]
    assert "address" not in shop


@pytest.mark.parametrize("name,cls,url,price", [
    ("lazada", LazadaSource, "https://www.lazada.vn/products/den-i300-s400.html", "350000"),
    ("tiki", TikiSource, "https://tiki.vn/lap-trinh-java-p500.html", "125000"),
])
def test_platforms(name, cls, url, price):
    _, product = adapter(name, cls).fetch_product(fixture(f"{name}_product.html"), url)
    assert product["price"] == price
    assert product["rating"] is None
    assert product["images"]


def test_discovery_pagination_and_tracking_dedup():
    source = adapter("shopee", ShopeeSource)
    links = list(source.discover_links(fixture("shopee_product.html"), "https://shopee.vn/"))
    assert ("https://shopee.vn/product/100/202", "product") in links
    assert ("https://shopee.vn/search?keyword=tui&page=2", "discovery") in links
    assert not any("utm_" in url for url, _ in links)


def test_missing_title_is_parser_failure_not_fake_record():
    with pytest.raises(ParseFailure):
        adapter("shopee", ShopeeSource).fetch_product("<html><body>No product data</body></html>", "https://shopee.vn/product/100/201")


@pytest.mark.parametrize("url", ["http://shopee.vn/", "https://127.0.0.1/image.png", "https://shopee.vn.evil.test/x", "https://user:password@shopee.vn/x", "https://shopee.vn/x?access_token=secret"])
def test_reject_non_public_urls(url):
    assert public_url(url, hosts=["shopee.vn"]) is None


def test_srcset_uses_largest_public_candidate_even_if_out_of_order():
    soup = BeautifulSoup('<img srcset="https://cdn.susercontent.com/large.jpg 1200w, https://cdn.susercontent.com/small.jpg 200w">', "html.parser")
    assert image_candidates(soup, ["img"], "https://shopee.vn/", ["susercontent.com"]) == ["https://cdn.susercontent.com/large.jpg"]


def test_public_shop_jsonld_logo_and_rating():
    content = '<script type="application/ld+json">{"@type":"Store","name":"Cotton Store","logo":{"url":"https://cdn.susercontent.com/logo.png"},"aggregateRating":{"ratingValue":"4.6"}}</script>'
    _, shop = adapter("shopee", ShopeeSource).fetch_shop(content, "https://shopee.vn/shop/100")
    assert shop["rating"] == 4.6
    assert shop["avatar"]["sourceUrl"].endswith("/logo.png")


def test_non_text_description_cannot_export_nested_auth_state():
    content = '<script type="application/ld+json">{"@type":"Product","name":"Bag","description":{"access_token":"DO_NOT_EXPORT"},"offers":{"price":0}}</script>'
    raw, product = adapter("shopee", ShopeeSource).fetch_product(content, "https://shopee.vn/product/100/201")
    assert product["description"] is None
    assert "DO_NOT_EXPORT" not in json.dumps(raw)
    assert raw["observed"]["price"] == 0
    assert product["price"] == "0"
