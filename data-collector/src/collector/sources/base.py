from abc import ABC, abstractmethod


class EcommerceSource(ABC):
    name: str

    @abstractmethod
    def discover_products(self, html: str, page_url: str): ...

    @abstractmethod
    def discover_shops(self, html: str, page_url: str): ...

    @abstractmethod
    def discover_categories(self, html: str, page_url: str): ...

    @abstractmethod
    def fetch_product(self, html: str, page_url: str): ...

    @abstractmethod
    def fetch_shop(self, html: str, page_url: str): ...

    @abstractmethod
    def fetch_variants(self, html: str, page_url: str): ...

    @abstractmethod
    def fetch_reviews(self, html: str, page_url: str): ...

    @abstractmethod
    def collect_images(self, record: dict): ...
