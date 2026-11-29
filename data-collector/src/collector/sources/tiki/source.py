from collector.sources.marketplace import MarketplaceSource
from copy import deepcopy
from urllib.parse import urlsplit

from collector.sources.parsers import first_text
from collector.sources.tiki.parsers import envelope, parse_catalog, provenance
from collector.sources.tiki.privacy import catalog_text, product_image
from collector.sources.tiki.reviews import parse_review_page
from collector.sources.tiki.page import ParsedPage
from collector.util.errors import ParseFailure
from collector.util.events import utc_now


class TikiSource(MarketplaceSource):
    name = "tiki"

    def prepare_html(self, html, page_url):
        previous = getattr(self, '_prepared', None)
        if previous is None or previous.url != page_url or previous.html != html:
            self._prepared = ParsedPage(html, page_url)
        return self._prepared

    @staticmethod
    def is_catalog_host(url):
        # Corporate/career/seller portals are not public shopping catalog pages.
        return urlsplit(url).hostname in {"tiki.vn", "www.tiki.vn"}

    def classify(self, url, hinted_kind=None):
        if not self.is_catalog_host(url):
            return None
        return super().classify(url, hinted_kind)

    def fetch_catalog(self, html, page_url):
        return parse_catalog(html, page_url, self.product_identity(page_url)[0], self.settings, self.selectors,
                             prepared=self.prepare_html(html, page_url))

    def fetch_product(self, html, page_url):
        _, raw, record = self.fetch_catalog(html, page_url)[0]
        return raw, record

    def fetch_variants(self, html, page_url):
        return [(raw, record) for kind, raw, record in self.fetch_catalog(html, page_url) if kind == "variants"]

    def fetch_categories(self, html, page_url):
        return [(raw, record) for kind, raw, record in self.fetch_catalog(html, page_url) if kind == "categories"]

    def fetch_reviews(self, html, page_url):
        return self.review_page(html, page_url).entries

    def review_page(self, html, page_url):
        prepared = self.prepare_html(html, page_url)
        if prepared.reviews is None:
            prepared.reviews = parse_review_page(html, page_url, self.product_identity(page_url)[0],
                                                self.settings, self.selectors, prepared=prepared)
        # Persistence attaches local image metadata and synthetic users. Never
        # mutate the cached allowlisted projection used by readiness checks.
        return deepcopy(prepared.reviews)

    def fetch_shop(self, html, page_url, source_shop_id=None):
        name = catalog_text(first_text(self.prepare_html(html, page_url).soup, self.selectors.get("shop", {}).get("name")))
        if not name or not source_shop_id or not self.shop_identity(page_url):
            raise ParseFailure("Public seller name/identity missing")
        record = {**provenance(source_shop_id, page_url, utc_now()), "sourceShopId": source_shop_id, "name": name}
        _, raw, record = envelope("shops", record)
        return raw, record

    def discover_links(self, html, page_url):
        # Shop records come from the observed seller block of the PDP. Do not
        # harvest the site's global Organization JSON-LD as a product seller.
        for url, kind in super().discover_links(html, page_url, soup=self.prepare_html(html, page_url).soup):
            if kind in {"product", "discovery"}:
                yield url, kind

    def collect_images(self, record):
        return [url for item in record.get("images", [])
                if (url := product_image(item.get("sourceUrl"), record["sourceUrl"], self.settings.image_hosts))]
