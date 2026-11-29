"""Allowlisted public review data from the current product's rendered HTML."""
import json
from dataclasses import dataclass
from datetime import datetime, timezone

from bs4 import BeautifulSoup

from collector.sources.tiki.parsers import identity, product_payload, provenance
from collector.sources.tiki.privacy import catalog_text, review_image, violations
from collector.util.errors import ParseFailure
from collector.util.events import utc_now
from collector.util.urls import public_url


@dataclass
class ReviewPage:
    entries: list
    page: int | None = None
    last_page: int | None = None
    total: int | None = None
    next_url: str | None = None
    available: bool = False


def positive(value, *, zero=False):
    return value if isinstance(value, int) and not isinstance(value, bool) and value >= (0 if zero else 1) else None


def published_time(value):
    try:
        if isinstance(value, (float, int)) and not isinstance(value, bool):
            return datetime.fromtimestamp(value, timezone.utc).isoformat()
        if isinstance(value, str):
            return datetime.fromisoformat(value.replace("Z", "+00:00")).isoformat()
    except (ValueError, OverflowError, OSError):
        pass
    return None


def parse_review_page(html, page_url, product_id, settings, selectors, *, prepared=None):
    soup = prepared.soup if prepared is not None else BeautifulSoup(html, "html.parser")
    if not product_payload(soup, product_id, state=prepared.state if prepared is not None else None):
        return ReviewPage([])
    node = soup.select_one("script#__NEXT_DATA__[type='application/json']")
    try:
        # Never traverse account/cart/request state, author IDs, region, profile
        # URLs, purchase history, comments, or review-photo aggregate galleries.
        state = json.loads(node.get_text()) if prepared is None else prepared.state
        response = state["props"]["initialState"]["productv2"]["reviewData"]["response"]
    except (KeyError, TypeError, AttributeError, json.JSONDecodeError):
        return ReviewPage([])
    if not isinstance(response, dict) or not isinstance(response.get("data"), list):
        return ReviewPage([])
    result = parse_review_response(response, page_url, product_id, settings)
    for selector in selectors.get("reviews", {}).get("next_page", []):
        element = soup.select_one(selector)
        if element and (url := public_url(element.get("href", ""), page_url, settings.product_hosts)):
            if url != page_url:
                result.next_url = url
                break
    return result


def parse_review_response(response, page_url, product_id, settings):
    """Project only public review fields from a response triggered by the UI."""
    if not isinstance(response, dict) or not isinstance(response.get('data'), list):
        return ReviewPage([])
    paging = response.get("paging") if isinstance(response.get("paging"), dict) else {}
    result = ReviewPage([], positive(paging.get("current_page")), positive(paging.get("last_page")), positive(paging.get("total"), zero=True), available=True)
    for row in response["data"]:
        if not isinstance(row, dict) or not (review_id := identity(row.get("id"))):
            continue
        if identity(row.get("product_id")) != product_id:
            continue
        if row.get("status") not in (None, "approved", "APPROVED", "published", "PUBLISHED"):
            continue
        rating = row.get("rating")
        if not isinstance(rating, (float, int)) or isinstance(rating, bool) or not 1 <= rating <= 5:
            continue
        author = row.get("created_by") if isinstance(row.get("created_by"), dict) else {}
        urls = []
        for item in row.get("images", []) if isinstance(row.get("images"), list) else []:
            if isinstance(item, dict) and item.get("status") not in (None, "approved", "APPROVED", "published", "PUBLISHED"):
                continue
            value = item.get("full_path") if isinstance(item, dict) else item
            url = review_image(value, page_url, settings.image_hosts)
            if url and url not in urls:
                urls.append(url)
        record = {**provenance(f"{product_id}:{review_id}", page_url, utc_now()),
                  "sourceReviewId": review_id, "sourceProductId": product_id,
                  "reviewerDisplayName": catalog_text(author.get("name")),
                  "title": catalog_text(row.get("title")), "comment": catalog_text(row.get("content")),
                  "rating": rating, "createdAt": published_time(row.get("created_at")),
                  "images": [{"sourceUrl": url, "imagePosition": i} for i, url in enumerate(urls)]}
        raw = {"extraction": "PUBLIC_TIKI_REVIEW_ALLOWLIST", **record}
        if violations(raw) or violations(record):
            raise ParseFailure("Review allowlist validation failed")
        result.entries.append((raw, record))
    return result
