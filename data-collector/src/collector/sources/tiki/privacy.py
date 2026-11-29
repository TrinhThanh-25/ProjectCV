"""Conservative catalog-only policy. No account or individual review exports."""
import re
from urllib.parse import urlsplit

from bs4 import BeautifulSoup

from collector.util.urls import public_url


CONTACT = re.compile(
    r"[\w.+-]+@[\w.-]+\.[a-z]{2,}|"
    r"(?<!\w)(?:\+?84|0)(?:[\s().-]*\d){8,10}(?!\w)|"
    r"(?:địa\s*chỉ|dia\s*chi|address|điện\s*thoại|dien\s*thoai|hotline|zalo|số\s*tài\s*khoản)\s*[:：]",
    re.IGNORECASE,
)
FORBIDDEN_KEYS = {
    "user", "users", "user_id", "userid", "customer", "customer_id", "reviewer",
    "author", "avatar", "email", "phone", "telephone", "address", "geo",
    "access_token", "refresh_token", "password", "session", "cookie", "cookies",
    "authorization", "reviewdata", "review_text", "delivery_address", "tracking_info",
}


def catalog_text(value):
    if not isinstance(value, str):
        return None
    soup = BeautifulSoup(value, "html.parser")
    for node in soup.select("script, style, iframe, img, video, form, input"):
        node.decompose()
    # A label and address/phone can live in different inline nodes. Remove
    # their whole paragraph/list item/table row before splitting text lines.
    for node in list(soup.select("p, li, tr")):
        if node.name and CONTACT.search(node.get_text(" ", strip=True)):
            node.decompose()
    # Drop the whole contact line instead of exporting partly redacted addresses.
    lines = [line.strip() for line in soup.get_text("\n", strip=True).splitlines()]
    lines = [line for line in lines if line and not CONTACT.search(line)]
    return "\n".join(lines) or None


def product_image(value, page_url, hosts):
    url = public_url(value, page_url, hosts, image=True) if isinstance(value, str) else None
    # No broad CDN harvesting: product/variant gallery paths only. Exclude
    # avatars, uploads, review/customer photos, icons, ads and description media.
    if not url or not any(prefix in urlsplit(url).path.lower() for prefix in ("/ts/product/", "/media/catalog/product/")):
        return None
    return url


def review_image(value, page_url, hosts):
    url = public_url(value, page_url, hosts, image=True) if isinstance(value, str) else None
    # Only media explicitly attached to a public review; never author avatars.
    if not url or "/ts/review/" not in urlsplit(url).path.lower():
        return None
    return url


def violations(value):
    """Return codes only; never echo suspected personal values in logs."""
    errors = set()
    if isinstance(value, dict):
        for key, item in value.items():
            if str(key).lower() in FORBIDDEN_KEYS and item not in (None, [], {}):
                errors.add("FORBIDDEN_PERSONAL_FIELD")
            if key not in {"sourceId", "sourceProductId", "sourceVariantId", "sourceShopId", "sourceCategoryId", "parentSourceCategoryId", "price", "originalPrice", "sha256", "localPath", "collectedAt"}:
                errors.update(violations(item))
    elif isinstance(value, list):
        for item in value:
            errors.update(violations(item))
    elif isinstance(value, str) and not value.startswith("https://") and CONTACT.search(value):
        errors.add("CONTACT_TEXT")
    return errors
