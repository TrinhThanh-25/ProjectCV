from types import SimpleNamespace

import httpx
import pytest

from collector.browser.policy import RobotsPolicy
from collector.browser.verification import page_obstacle, wait_for_manual_action
from collector.util.errors import CollectorPaused
from collector.util.events import Events


class Locator:
    def __init__(self, page, selector):
        self.page = page
        self.selector = selector

    async def count(self):
        return int(self.selector == "body" or self.selector in self.page.visible)

    def nth(self, index):
        return self

    async def is_visible(self):
        return self.selector in self.page.visible

    async def inner_text(self):
        return self.page.text


class Page:
    url = "https://shopee.vn/"
    text = "Products"

    def __init__(self):
        self.visible = set()

    def locator(self, selector):
        return Locator(self, selector)


async def test_challenge_login_detection_requires_visible_ui():
    page = Page()
    selectors = {"login_form": ['input[type="password"]'], "challenge_visible": ["#captcha"], "login_url_patterns": ["/buyer/login"]}
    assert await page_obstacle(page, selectors) is None
    page.visible.add("#captcha")
    assert await page_obstacle(page, selectors) == "MANUAL_ACTION_REQUIRED"
    page.visible.clear()
    page.url = "https://shopee.vn/buyer/login"
    assert await page_obstacle(page, selectors) == "LOGIN_REQUIRED"


async def test_login_does_not_resume_just_because_password_form_disappeared(tmp_path):
    page = Page()
    settings = SimpleNamespace(headless=False, manual_action_timeout_seconds=0.002, poll_seconds=0.001)
    with pytest.raises(CollectorPaused):
        await wait_for_manual_action(page, "shopee", {"login_success": [".account-menu"]}, settings, Events(tmp_path), "LOGIN_REQUIRED")
    page.visible.add(".account-menu")
    await wait_for_manual_action(page, "shopee", {"login_success": [".account-menu"]}, settings, Events(tmp_path), "LOGIN_REQUIRED")


async def test_robots_disallow_and_delay(tmp_path):
    policy = RobotsPolicy(Events(tmp_path))
    await policy.client.aclose()
    policy.client = httpx.AsyncClient(transport=httpx.MockTransport(lambda request: httpx.Response(200, text="User-agent: *\nDisallow: /private\nDisallow: /search*\nAllow: /search/help$\nCrawl-delay: 3\n")))
    assert await policy.allowed("https://shopee.vn/product/1/2")
    assert not await policy.allowed("https://shopee.vn/private")
    assert not await policy.allowed("https://shopee.vn/search?keyword=bag")
    assert await policy.allowed("https://shopee.vn/search/help")
    assert policy.cache["https://shopee.vn"].crawl_delay("*") == 3
    await policy.close()


async def test_robots_network_failure_is_pause_not_exhaustion(tmp_path):
    def fail(request):
        raise httpx.ConnectError("mock network error")
    policy = RobotsPolicy(Events(tmp_path))
    await policy.client.aclose()
    policy.client = httpx.AsyncClient(transport=httpx.MockTransport(fail))
    with pytest.raises(CollectorPaused, match="ROBOTS_UNAVAILABLE"):
        await policy.allowed("https://shopee.vn/")
    assert policy.cache == {}
    await policy.close()
