import json
from pathlib import Path

import pytest

from collector.config import load_settings
from collector.reports import audit_tiki_privacy
from collector.sources.tiki.source import TikiSource
from collector.sources.tiki.privacy import catalog_text, product_image


ROOT = Path(__file__).resolve().parents[1]
URL = "https://tiki.vn/camera-p500.html"


@pytest.fixture
def source():
    settings = load_settings(ROOT / "config/tiki.yaml")
    return TikiSource(settings.sources["tiki"], ROOT / "config/selectors/tiki.yaml")


def catalog_page(product_id=500):
    product = {
        "id": product_id, "name": "Camera", "price": 350000, "original_price": 400000,
        "description": '<p>Camera 4MP</p><p>Địa chỉ: 123 PRIVATE STREET</p><p>Email: private@example.test</p><img src="https://salt.tikicdn.com/ts/review/private.jpg">',
        "rating_average": 4.8, "review_count": 35, "quantity_sold": {"value": 120},
        "brand": {"name": "Camera Brand", "owner_email": "PRIVATE_EMAIL"},
        "images": [{"large_url": "https://salt.tikicdn.com/ts/product/camera.jpg"},
                   {"large_url": "https://salt.tikicdn.com/ts/review/private.jpg"}],
        "breadcrumbs": [{"name": "Electronics", "url": "/electronics/c100", "category_id": 100},
                        {"name": "Cameras", "url": "/cameras/c101", "category_id": 101}],
        "current_seller": {"id": 12, "name": "Camera Store", "link": "/cua-hang/camera-store",
                           "email": "PRIVATE_SELLER", "address": "PRIVATE_SELLER_ADDRESS",
                           "logo": "https://salt.tikicdn.com/ts/avatar/private.jpg"},
        "specifications": [{"attributes": [{"name": "Resolution", "value": "4MP"},
                                           {"name": "Địa chỉ", "value": "PRIVATE_ADDRESS"}]}],
        "configurable_options": [{"position": 1, "name": "Model", "values": [{"label": "4MP"}]}],
        "configurable_products": [{"id": 501, "name": "Camera 4MP", "option1": "4MP",
                                   "price": 350000, "inventory_status": "available",
                                   "thumbnail_url": "https://salt.tikicdn.com/ts/product/variant.jpg",
                                   "customer": {"address": "PRIVATE_VARIANT"}}],
        "review_text": "PRIVATE_REVIEW",
    }
    data = {"props": {"initialState": {
        "user": {"password": "PRIVATE_AUTH", "address": "PRIVATE_DELIVERY"},
        "cartv3": {"payment": "PRIVATE_PAYMENT"},
        "productv2": {"productData": {"response": product, "request": {"access_token": "PRIVATE_TOKEN"}},
                      "reviewData": {"author": "PRIVATE_AUTHOR", "avatar": "PRIVATE_AVATAR"}}
    }}}
    return '<h1>Camera</h1><meta property="product:price:currency" content="VND"><script id="__NEXT_DATA__" type="application/json">' + json.dumps(data) + '</script><script type="application/ld+json">{"@type":"Store","name":"WRONG_GLOBAL_STORE","address":"PRIVATE_GLOBAL"}</script>'


def test_catalog_projection_excludes_account_contact_and_reviewer_data(source):
    entries = source.fetch_catalog(catalog_page(), URL)
    serialized = json.dumps(entries)
    assert "PRIVATE" not in serialized
    assert "WRONG_GLOBAL_STORE" not in serialized
    assert "/ts/review/" not in serialized and "/ts/avatar/" not in serialized
    product = entries[0][2]
    assert product["price"] == "350000" and product["rating"] == 4.8
    assert product["reviewCount"] == 35 and product["soldCount"] == 120
    assert product["description"] == "Camera 4MP"
    assert product["attributes"] == {"Resolution": "4MP"}
    assert product["sourceShopId"] == "12"
    assert product["category"]["sourceCategoryId"] == "101"
    assert len(product["images"]) == 1
    variant = next(record for kind, _, record in entries if kind == "variants")
    assert variant["sourceId"] == "500:501" and variant["sourceProductId"] == "500"
    assert variant["options"] == {"Model": "4MP"}
    assert variant["images"][0]["sourceUrl"].endswith("/variant.jpg")
    assert source.fetch_reviews(catalog_page(), URL) == []


def test_embedded_product_must_match_current_pdp_identity(source):
    entries = source.fetch_catalog(catalog_page(999), URL)
    assert entries[0][2]["sourceProductId"] == "500"
    assert entries[0][2]["price"] is None
    assert not any(kind in ("shops", "variants") for kind, _, _ in entries)


def test_category_parent_links(source):
    categories = source.fetch_categories(catalog_page(), URL)
    assert categories[0][1]["parentSourceCategoryId"] is None
    assert categories[1][1]["parentSourceCategoryId"] == "100"


@pytest.mark.parametrize("text", ["private@example.test", "Hotline: 0901 234 567", "Địa chỉ: 12 Private Street"])
def test_contact_lines_removed(text):
    assert catalog_text(f"<p>Safe catalog</p><p>{text}</p>") == "Safe catalog"


def test_address_label_and_value_in_separate_inline_nodes():
    assert catalog_text('<p>Safe catalog</p><p><b>Địa chỉ:</b><span>123 PRIVATE STREET</span></p>') == "Safe catalog"


def test_currency_comes_from_public_product_offer(source):
    html = catalog_page().replace('<meta property="product:price:currency" content="VND">', '')
    html += '<script type="application/ld+json">{"@type":"Product","offers":{"priceCurrency":"VND"}}</script>'
    entries = source.fetch_catalog(html, URL)
    assert entries[0][2]["currency"] == "VND"
    assert next(record for kind, _, record in entries if kind == "variants")["currency"] == "VND"


def test_image_policy_accepts_legacy_catalog_and_rejects_user_assets():
    assert product_image("https://salt.tikicdn.com/cache/w1200/media/catalog/product/book.jpg", URL, ["tikicdn.com"])
    for path in ("/ts/review/person.jpg", "/ts/avatar/person.jpg", "/ts/upload/person.jpg"):
        assert product_image("https://salt.tikicdn.com" + path, URL, ["tikicdn.com"]) is None


def test_discovery_excludes_non_catalog_subdomains(source):
    html = '<a href="https://tuyendung.tiki.vn/">Careers</a><a href="https://sellercenter.tiki.vn/">Seller</a><a href="/camera-p500.html">Product</a>'
    assert list(source.discover_links(html, "https://tiki.vn/")) == [("https://tiki.vn/camera-p500.html", "product")]
    assert source.classify("https://tuyendung.tiki.vn/") is None
    assert source.classify("https://www.tiki.vn/cameras/c101") == "discovery"


def test_audit_both_raw_and_normalized_exports_and_no_values_in_report(tmp_path, source):
    records = source.fetch_catalog(catalog_page(), URL)
    for kind, raw, normalized in records:
        for layer, item in (("raw", raw), ("normalized", normalized)):
            folder = tmp_path / "real/tiki" / layer / kind
            folder.mkdir(parents=True, exist_ok=True)
            with (folder / "records.jsonl").open("a", encoding="utf-8") as stream:
                stream.write(json.dumps(item) + "\n")
    assert audit_tiki_privacy(tmp_path)["valid"]
    path = tmp_path / "real/tiki/raw/users/leak.jsonl"
    path.parent.mkdir(parents=True)
    path.write_text(json.dumps({"sourceUrl": URL, "email": "PRIVATE@example.test"}) + "\n")
    report = audit_tiki_privacy(tmp_path)
    assert not report["valid"]
    assert "NON_CATALOG_RECORD" in report["errors"]
    assert "PRIVATE" not in json.dumps(report)
