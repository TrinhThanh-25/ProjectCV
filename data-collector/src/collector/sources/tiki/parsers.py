"""Allowlisted projection of the catalog payload used to render Tiki's PDP."""
import json
import re

from bs4 import BeautifulSoup

from collector.models import Product
from collector.sources.parsers import first_text, image_candidates, integer, number, parse_product, structured_objects
from collector.sources.tiki.privacy import catalog_text, product_image, violations
from collector.util.errors import ParseFailure
from collector.util.events import utc_now
from collector.util.urls import public_url


def identity(value):
    return str(value) if isinstance(value, (int, str)) and not isinstance(value, bool) and re.fullmatch(r"[1-9]\d*", str(value)) else None


def product_payload(soup, expected_id, *, state=None):
    node = soup.select_one("script#__NEXT_DATA__[type='application/json']")
    if not node:
        return {}
    try:
        data = json.loads(node.get_text()) if state is None else state
        # Read one exact catalog branch. Never recursively search application
        # state: sibling user/cart/reviewData/request branches can be private.
        payload = data["props"]["initialState"]["productv2"]["productData"]["response"]
        if isinstance(payload, dict) and isinstance(payload.get("data"), dict):
            payload = payload["data"]
        return payload if isinstance(payload, dict) and identity(payload.get("id")) == expected_id else {}
    except (KeyError, TypeError, json.JSONDecodeError):
        return {}


def gallery(items, page_url, settings):
    result = []
    if not isinstance(items, list):
        return result
    for item in items[:100]:
        if not isinstance(item, dict):
            continue
        # Only URLs actually supplied in gallery data; don't transform CDN paths.
        url = next((url for key in ("large_url", "base_url", "medium_url", "thumbnail_url")
                    if (url := product_image(item.get(key), page_url, settings.image_hosts))), None)
        if url and url not in result:
            result.append(url)
    return result


def envelope(kind, record):
    raw = {key: record[key] for key in ("source", "sourceId", "sourceUrl", "dataOrigin", "collectedAt")}
    raw["extraction"] = "PUBLIC_TIKI_CATALOG_ALLOWLIST"
    raw["observed"] = {key: value for key, value in record.items() if key not in raw}
    if violations(raw) or violations(record):
        raise ParseFailure("Catalog privacy validation failed")
    return kind, raw, record


def provenance(source_id, url, timestamp):
    return {"source": "TIKI", "sourceId": source_id, "sourceUrl": url, "collectedAt": timestamp, "dataOrigin": "REAL"}


def published_currency(soup, fields):
    for item in structured_objects(soup):
        types = item.get("@type")
        if types != "Product" and not (isinstance(types, list) and "Product" in types):
            continue
        offers = item.get("offers", [])
        if isinstance(offers, dict):
            offers = [offers]
        if isinstance(offers, list):
            for offer in offers:
                if isinstance(offer, dict) and (value := catalog_text(offer.get("priceCurrency"))):
                    return value
    return catalog_text(first_text(soup, fields.get("currency")))


def categories(soup, payload, page_url, settings, timestamp):
    candidates = list(payload.get("breadcrumbs")) if isinstance(payload.get("breadcrumbs"), list) else []
    if not candidates:
        for item in structured_objects(soup):
            if item.get("@type") == "BreadcrumbList":
                for crumb in item.get("itemListElement", []):
                    if isinstance(crumb, dict):
                        entry = crumb.get("item")
                        if isinstance(entry, dict):
                            candidates.append({"name": entry.get("name"), "url": entry.get("@id") or entry.get("url")})
    result = []
    parent = None
    seen = set()
    for item in candidates[:30]:
        if not isinstance(item, dict):
            continue
        url = public_url(item.get("url", ""), page_url, settings.product_hosts)
        match = re.search(r"/c(\d+)/?$", url.split("?", 1)[0]) if url else None
        category_id = match.group(1) if match else None
        name = catalog_text(item.get("name"))
        if not category_id or not name or category_id in seen:
            continue
        seen.add(category_id)
        record = {**provenance(category_id, url, timestamp), "sourceCategoryId": category_id, "name": name, "parentSourceCategoryId": parent}
        result.append(envelope("categories", record))
        parent = category_id
    return result


def parse_catalog(html, page_url, product_id, settings, selectors, *, prepared=None):
    if not product_id:
        raise ParseFailure("Product identity missing")
    soup = prepared.soup if prepared is not None else BeautifulSoup(html, "html.parser")
    payload = product_payload(soup, product_id, state=prepared.state if prepared is not None else None)
    timestamp = utc_now()
    fields = selectors.get("product", {})
    related = categories(soup, payload, page_url, settings, timestamp)
    if payload:
        title = catalog_text(payload.get("name"))
        if not title:
            raise ParseFailure("Catalog product name missing")
        brand = payload.get("brand")
        brand = catalog_text(brand.get("name") if isinstance(brand, dict) else brand)
        sold = payload.get("quantity_sold")
        sold = sold.get("value") if isinstance(sold, dict) else sold
        images = gallery(payload.get("images"), page_url, settings)
        if not images:
            url = product_image(payload.get("thumbnail_url"), page_url, settings.image_hosts)
            images = [url] if url else []
        product = Product(
            **provenance(product_id, page_url, timestamp), sourceProductId=product_id,
            name=title, description=catalog_text(payload.get("description") or payload.get("short_description")),
            brand=brand, price=number(payload.get("price"), money=True, structured=True),
            originalPrice=number(payload.get("original_price"), money=True, structured=True),
            currency=published_currency(soup, fields),
            rating=number(payload.get("rating_average"), structured=True),
            reviewCount=integer(payload.get("review_count"), structured=True),
            soldCount=integer(sold, structured=True),
        ).model_dump()
    else:
        _, product = parse_product(html, page_url, "tiki", (product_id, None), settings, selectors, soup=soup)
        for key in ("name", "description", "brand", "currency"):
            product[key] = catalog_text(product.get(key))
        images = [url for image in product["images"] if (url := product_image(image["sourceUrl"], page_url, settings.image_hosts))]
        product["collectedAt"] = timestamp
        if not product["name"]:
            raise ParseFailure("No safe public title")
    for url in image_candidates(soup, fields.get("images"), page_url, settings.image_hosts):
        url = product_image(url, page_url, settings.image_hosts)
        if url and url not in images:
            images.append(url)
    product["images"] = [{"sourceUrl": url, "imagePosition": index, "isPrimary": index == 0} for index, url in enumerate(images)]
    product["category"] = {"sourceCategoryId": related[-1][2]["sourceId"], "name": related[-1][2]["name"]} if related else None
    product["sourceShopId"] = None
    product["shopUrl"] = None
    attributes = {}
    for group in payload.get("specifications", []) if isinstance(payload.get("specifications"), list) else []:
        if not isinstance(group, dict):
            continue
        for item in group.get("attributes", []) if isinstance(group.get("attributes"), list) else []:
            if not isinstance(item, dict):
                continue
            key, value = catalog_text(item.get("name")), catalog_text(item.get("value"))
            if key and value and not re.search(r"địa chỉ|address|phone|email|contact|điện thoại", key, re.I):
                attributes[key] = value
    product["attributes"] = attributes
    seller = payload.get("current_seller")
    if isinstance(seller, dict):
        seller_id = identity(seller.get("id"))
        seller_name = catalog_text(seller.get("name"))
        seller_url = public_url(seller.get("link", ""), page_url, settings.product_hosts)
        if seller_id and seller_name and seller_url and "/cua-hang/" in seller_url:
            product["sourceShopId"], product["shopUrl"] = seller_id, seller_url
            shop = {**provenance(seller_id, seller_url, timestamp), "sourceShopId": seller_id, "name": seller_name}
            # Seller logos and banners are deliberately excluded in strict mode.
            related.append(envelope("shops", shop))
    variants = payload.get("configurable_products")
    options = payload.get("configurable_options")
    option_names = {}
    if isinstance(options, list):
        for item in options[:20]:
            if isinstance(item, dict):
                position = integer(item.get("position"), structured=True)
                name = catalog_text(item.get("name"))
                if position is not None and name:
                    option_names[position] = name
    if isinstance(variants, list):
        for variant in variants[:500]:
            if not isinstance(variant, dict) or not (variant_id := identity(variant.get("id"))):
                continue
            name = catalog_text(variant.get("name"))
            if not name:
                continue
            labels = {}
            for index in (1, 2):
                label = catalog_text(variant.get(f"option{index}"))
                if label:
                    labels[option_names.get(index, f"option{index}")] = label
            urls = gallery(variant.get("images"), page_url, settings)
            if not urls and (image := product_image(variant.get("thumbnail_url"), page_url, settings.image_hosts)):
                urls = [image]
            record = {**provenance(variant_id, page_url, timestamp), "sourceVariantId": variant_id,
                      "sourceProductId": product_id, "name": name, "options": labels,
                      "price": number(variant.get("price"), money=True, structured=True),
                      "originalPrice": number(variant.get("original_price"), money=True, structured=True),
                      "currency": product["currency"],
                      "availability": catalog_text(variant.get("inventory_status")),
                      "images": [{"sourceUrl": url, "imagePosition": i, "isPrimary": i == 0} for i, url in enumerate(urls)]}
            # Namespace a configuration by parent product: the same child can
            # be displayed on several PDPs without losing the parent reference.
            record["sourceId"] = f"{product_id}:{variant_id}"
            related.append(envelope("variants", record))
    return [envelope("products", product), *related]
