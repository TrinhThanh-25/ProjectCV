import json
import re
from decimal import Decimal, InvalidOperation

from bs4 import BeautifulSoup

from collector.models import Product, Shop
from collector.util.errors import ParseFailure
from collector.util.events import utc_now
from collector.util.urls import public_url


def structured_objects(soup: BeautifulSoup):
    def visit(value):
        if isinstance(value, list):
            for item in value:
                yield from visit(item)
        elif isinstance(value, dict):
            yield value
            # Only public schema.org graphs; do not harvest arbitrary application state.
            for key in ("@graph", "itemListElement", "item", "mainEntity"):
                if key in value:
                    yield from visit(value[key])
    for script in soup.select('script[type="application/ld+json"]'):
        try:
            yield from visit(json.loads(script.get_text()))
        except (json.JSONDecodeError, TypeError):
            continue


def first_text(soup, selectors) -> str | None:
    for selector in selectors or []:
        node = soup.select_one(selector)
        if node:
            value = node.get("content") if node.name == "meta" else node.get_text(" ", strip=True)
            if value:
                return str(value).strip()
    return None


def number(value, *, money=False, structured=False):
    if value is None or isinstance(value, bool):
        return None
    text = str(value).strip().lower()
    if structured:
        try:
            number_value = Decimal(text)
        except InvalidOperation:
            return None
    else:
        match = re.search(r"[\d]+(?:[.,\s][\d]+)*\s*(k|m|nghìn|triệu)?", text)
        if not match:
            return None
        token = re.sub(r"\s", "", match.group(0))
        multiplier = 1000000 if match.group(1) in {"m", "triệu"} else 1000 if match.group(1) else 1
        token = re.sub(r"(nghìn|triệu|k|m)$", "", token)
        if money and multiplier == 1:
            token = re.sub(r"[.,]", "", token)
        elif token.count(".") > 1 or token.count(",") > 1:
            token = re.sub(r"[.,]", "", token)
        else:
            token = token.replace(",", ".")
        try:
            number_value = Decimal(token) * multiplier
        except InvalidOperation:
            return None
    if not number_value.is_finite() or number_value < 0:
        return None
    return format(number_value.normalize(), "f") if money else float(number_value)


def integer(value, structured=False):
    parsed = number(value, structured=structured)
    return int(parsed) if parsed is not None else None


def image_candidates(soup, selectors, page_url, hosts):
    result = []
    for selector in selectors or []:
        for node in soup.select(selector):
            candidates = [node.get("data-zoom-image"), node.get("data-src"), node.get("content"), node.get("src")]
            srcset = node.get("srcset", "")
            if srcset:
                # Largest published srcset candidate; no guessed CDN transformations.
                choices = []
                for item in srcset.split(","):
                    parts = item.strip().split()
                    if parts:
                        descriptor = re.match(r"([\d.]+)[wx]$", parts[-1]) if len(parts) > 1 else None
                        choices.append((float(descriptor.group(1)) if descriptor else 1, parts[0]))
                if choices:
                    candidates.insert(0, max(choices)[1])
            for candidate in candidates:
                if candidate:
                    url = public_url(str(candidate), page_url, hosts, image=True)
                    if url and url not in result:
                        result.append(url)
                    if url:
                        break
    return result


def parse_product(html, url, source, identity, settings, selectors, *, soup=None) -> tuple[dict, dict]:
    soup = soup if soup is not None else BeautifulSoup(html, "html.parser")
    product_id, shop_id = identity
    if not product_id:
        raise ParseFailure("Product ID not found in public URL")
    data = next((item for item in structured_objects(soup) if "Product" in ([item.get("@type")] if isinstance(item.get("@type"), str) else (item.get("@type") or []))), {})
    fields = selectors.get("product", {})
    title = data.get("name") or first_text(soup, fields.get("name"))
    if not isinstance(title, str) or not title.strip():
        raise ParseFailure("Product title not found")
    offers = data.get("offers") or {}
    if isinstance(offers, list):
        offers = offers[0] if offers else {}
    if not isinstance(offers, dict):
        offers = {}
    rating = data.get("aggregateRating") or {}
    if not isinstance(rating, dict):
        rating = {}
    image_data = data.get("image") or []
    if isinstance(image_data, (str, dict)):
        image_data = [image_data]
    images = []
    for item in image_data:
        candidate = item.get("url") or item.get("contentUrl") if isinstance(item, dict) else item
        if isinstance(candidate, str):
            value = public_url(candidate, url, settings.image_hosts, image=True)
            if value and value not in images:
                images.append(value)
    for value in image_candidates(soup, fields.get("images"), url, settings.image_hosts):
        if value not in images:
            images.append(value)
    price = number(offers.get("price", offers.get("lowPrice")), money=True, structured=True)
    if price is None:
        price = number(first_text(soup, fields.get("price")), money=True)
    brand = data.get("brand")
    if isinstance(brand, dict):
        brand = brand.get("name")
    category_name = data.get("category") or first_text(soup, fields.get("category"))
    category = {"sourceCategoryId": None, "name": category_name} if isinstance(category_name, str) else None
    shop_url = None
    for selector in fields.get("shop_link", []):
        node = soup.select_one(selector)
        if node:
            shop_url = public_url(node.get("href", ""), url, settings.product_hosts)
            if shop_url:
                break
    if not shop_url and isinstance(offers.get("seller"), dict):
        candidate = offers["seller"].get("url")
        if isinstance(candidate, str):
            shop_url = public_url(candidate, url, settings.product_hosts)
    observed_price = offers.get("price", offers.get("lowPrice"))
    if observed_price is None:
        observed_price = first_text(soup, fields.get("price"))
    observed_description = data.get("description")
    if not isinstance(observed_description, str):
        observed_description = first_text(soup, fields.get("description"))
    observed_currency = offers.get("priceCurrency")
    if not isinstance(observed_currency, str):
        observed_currency = first_text(soup, fields.get("currency"))
    # Raw is an allowlisted public projection, not a full HTML/app-state dump.
    raw = {
        "source": source.upper(), "sourceId": product_id, "sourceUrl": url,
        "dataOrigin": "REAL", "collectedAt": utc_now(),
        "observed": {
            "name": title.strip(),
            "description": observed_description,
            "price": observed_price,
            "currency": observed_currency,
            "images": images,
        },
        "extraction": "PUBLIC_JSON_LD_AND_DOM",
    }
    response = Product(
        source=raw["source"], sourceId=product_id, sourceProductId=product_id,
        sourceShopId=shop_id, sourceUrl=url, collectedAt=raw["collectedAt"],
        name=title.strip(), description=raw["observed"]["description"],
        category=category, brand=brand if isinstance(brand, str) else None,
        price=price, originalPrice=number(first_text(soup, fields.get("original_price")), money=True),
        currency=raw["observed"]["currency"],
        rating=number(rating.get("ratingValue"), structured=True) if rating.get("ratingValue") is not None else number(first_text(soup, fields.get("rating"))),
        reviewCount=integer(rating.get("reviewCount", rating.get("ratingCount")), structured=True) if rating.get("reviewCount", rating.get("ratingCount")) is not None else integer(first_text(soup, fields.get("review_count"))),
        soldCount=integer(first_text(soup, fields.get("sold_count"))),
        images=[{"sourceUrl": value, "imagePosition": i, "isPrimary": i == 0} for i, value in enumerate(images)],
        shopUrl=shop_url,
    ).model_dump()
    raw["observed"].update({key: response[key] for key in ("category", "brand", "originalPrice", "rating", "reviewCount", "soldCount", "sourceShopId", "shopUrl")})
    return raw, response


def parse_shop(html, url, source, shop_id, settings, selectors) -> tuple[dict, dict]:
    soup = BeautifulSoup(html, "html.parser")
    fields = selectors.get("shop", {})
    data = next((item for item in structured_objects(soup) if item.get("@type") in ("Store", "Organization", "LocalBusiness")), {})
    name = data.get("name") or first_text(soup, fields.get("name"))
    if not isinstance(name, str) or not name.strip() or not shop_id:
        raise ParseFailure("Shop identity/name not found")
    avatar = image_candidates(soup, fields.get("avatar"), url, settings.image_hosts)
    if not avatar:
        logo = data.get("logo") or data.get("image")
        if isinstance(logo, dict):
            logo = logo.get("url") or logo.get("contentUrl")
        if isinstance(logo, str):
            logo_url = public_url(logo, url, settings.image_hosts, image=True)
            if logo_url:
                avatar.append(logo_url)
    banner = image_candidates(soup, fields.get("banner"), url, settings.image_hosts)
    rating = data.get("aggregateRating") or {}
    if not isinstance(rating, dict):
        rating = {}
    description = data.get("description")
    if not isinstance(description, str):
        description = first_text(soup, fields.get("description"))
    raw = {
        "source": source.upper(), "sourceId": shop_id, "sourceUrl": url,
        "dataOrigin": "REAL", "collectedAt": utc_now(),
        "observed": {"name": name.strip(), "description": description, "avatar": avatar, "banner": banner},
        "extraction": "PUBLIC_JSON_LD_AND_DOM",
    }
    response = Shop(
        source=source.upper(), sourceId=shop_id, sourceShopId=shop_id,
        sourceUrl=url, collectedAt=raw["collectedAt"], name=name.strip(),
        description=raw["observed"]["description"], rating=number(rating.get("ratingValue"), structured=True) if rating.get("ratingValue") is not None else number(first_text(soup, fields.get("rating"))),
        productCount=integer(first_text(soup, fields.get("product_count"))),
        followerCount=integer(first_text(soup, fields.get("follower_count"))),
        joinedInformation=first_text(soup, fields.get("joined")),
        avatar={"sourceUrl": avatar[0]} if avatar else None,
        banner={"sourceUrl": banner[0]} if banner else None,
    ).model_dump()
    raw["observed"].update({key: response[key] for key in ("rating", "productCount", "followerCount", "joinedInformation")})
    return raw, response
