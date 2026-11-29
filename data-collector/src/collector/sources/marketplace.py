import re
from pathlib import Path
from urllib.parse import urljoin, urlsplit

import yaml
from bs4 import BeautifulSoup

from collector.config import SourceSettings
from collector.sources.base import EcommerceSource
from collector.sources.parsers import parse_product, parse_shop
from collector.util.urls import public_url


class MarketplaceSource(EcommerceSource):
    """DOM/JSON-LD adapter shared by three public marketplaces.

    Site selectors are examples verified against fixtures, not a claim that
    every current live page supports those selectors. Missing data stays null.
    """
    def __init__(self, settings: SourceSettings, selector_path: Path):
        self.settings = settings
        self.selectors = yaml.safe_load(selector_path.read_text(encoding="utf-8"))

    def product_identity(self, url: str):
        path = urlsplit(url).path
        for pattern in self.selectors.get("product_patterns", []):
            match = re.search(pattern, path)
            if match:
                return match.groupdict().get("product"), match.groupdict().get("shop")
        return None, None

    def shop_identity(self, url: str):
        path = urlsplit(url).path
        for pattern in self.selectors.get("shop_patterns", []):
            match = re.search(pattern, path)
            if match:
                return match.group("shop")
        return None

    def classify(self, url: str, hinted_kind: str | None = None):
        if self.product_identity(url)[0]:
            return "product"
        if hinted_kind == "shop" or self.shop_identity(url):
            return "shop"
        if any(re.search(pattern, urlsplit(url).path) for pattern in self.selectors.get("discovery_patterns", [])):
            return "discovery"
        if urlsplit(url).path in ("/", ""):
            return "discovery"
        return None

    def discover_products(self, html: str, page_url: str):
        return [item for item in self.discover_links(html, page_url) if item[1] == "product"]

    def discover_shops(self, html: str, page_url: str):
        return [item for item in self.discover_links(html, page_url) if item[1] == "shop"]

    def discover_categories(self, html: str, page_url: str):
        return [item for item in self.discover_links(html, page_url) if item[1] == "discovery"]

    def discover_links(self, html: str, page_url: str, *, soup=None):
        soup = soup if soup is not None else BeautifulSoup(html, "html.parser")
        seen = set()
        for node in soup.select("a[href]"):
            url = public_url(node["href"], page_url, self.settings.product_hosts)
            kind = self.classify(url) if url else None
            if url and kind and url not in seen:
                seen.add(url)
                yield url, kind
        for selector in self.selectors.get("next_page", []):
            node = soup.select_one(selector)
            url = public_url(node.get("href", ""), page_url, self.settings.product_hosts) if node else None
            if url and url not in seen:
                seen.add(url)
                yield url, "discovery"

    def fetch_product(self, html: str, page_url: str):
        return parse_product(html, page_url, self.name, self.product_identity(page_url), self.settings, self.selectors)

    def fetch_catalog(self, html: str, page_url: str):
        raw, product = self.fetch_product(html, page_url)
        return [("products", raw, product)]

    def fetch_shop(self, html: str, page_url: str, source_shop_id: str | None = None):
        identity = source_shop_id or self.shop_identity(page_url) or urlsplit(page_url).path.strip("/")
        return parse_shop(html, page_url, self.name, identity, self.settings, self.selectors)

    def fetch_variants(self, html: str, page_url: str):
        raise NotImplementedError("Variant selection/public option parsing belongs to Phase 2")

    def fetch_reviews(self, html: str, page_url: str):
        raise NotImplementedError("Review pagination/public media parsing belongs to Phase 2")

    def collect_images(self, record: dict):
        return [item["sourceUrl"] for item in record.get("images", []) if item.get("sourceUrl")]
