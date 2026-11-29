"""One in-memory DOM and application-state decode for an exact HTML snapshot."""
import json

from bs4 import BeautifulSoup


class ParsedPage:
    def __init__(self, html, url):
        self.html = html
        self.url = url
        self.soup = BeautifulSoup(html, 'html.parser')
        self.state = {}
        self.reviews = None
        node = self.soup.select_one('script#__NEXT_DATA__[type="application/json"]')
        if node:
            try:
                self.state = json.loads(node.get_text())
            except (TypeError, json.JSONDecodeError):
                pass
