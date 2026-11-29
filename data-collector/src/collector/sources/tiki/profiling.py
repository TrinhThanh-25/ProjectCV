"""Timing-only browser wrappers for an independent public pagination probe.

The running crawler does not use these wrappers. No response data, URLs,
headers, cookies or reviewer fields are exported by the profiler.
"""
import json
from contextlib import contextmanager
from time import perf_counter


class PaginationProfile:
    def __init__(self):
        self.samples = []
        self.current = None
        self.response = None

    @contextmanager
    def step(self, name):
        start = perf_counter()
        try:
            yield
        finally:
            self.current[name] = self.current.get(name, 0) + perf_counter() - start

    async def collect(self, operation):
        self.current = {}
        self.response = None
        start = perf_counter()
        result = await operation()
        self.current['total'] = perf_counter() - start
        if result is not None:
            # Resource timing is an overlapping network indicator, not another
            # exclusive stage. Retrieve it after the response body is consumed.
            timing = self.response.request.timing
            for name, first, last in (('network_ttfb', 'requestStart', 'responseStart'),
                                      ('network_body', 'responseStart', 'responseEnd')):
                low, high = timing.get(first, -1), timing.get(last, -1)
                if high >= low >= 0:
                    self.current[name] = (high - low) / 1000
            self.samples.append(self.current)
        return result


class TimedLocator:
    def __init__(self, locator, profile):
        self.locator, self.profile = locator, profile

    @property
    def first(self):
        return TimedLocator(self.locator.first, self.profile)

    def filter(self, **kwargs):
        return TimedLocator(self.locator.filter(**kwargs), self.profile)

    async def count(self):
        with self.profile.step('widget_lookup'):
            return await self.locator.count()

    async def scroll_into_view_if_needed(self):
        with self.profile.step('widget_scroll'):
            return await self.locator.scroll_into_view_if_needed()

    async def wait_for(self, **kwargs):
        with self.profile.step('button_visible'):
            return await self.locator.wait_for(**kwargs)

    async def is_enabled(self, **kwargs):
        with self.profile.step('button_enabled'):
            return await self.locator.is_enabled(**kwargs)

    async def get_attribute(self, name, **kwargs):
        with self.profile.step('button_attribute'):
            return await self.locator.get_attribute(name, **kwargs)

    async def click(self):
        with self.profile.step('button_click'):
            return await self.locator.click()


class TimedResponse:
    def __init__(self, response, profile):
        self.response, self.profile = response, profile

    @property
    def status(self):
        return self.response.status

    @property
    def headers(self):
        return getattr(self.response, 'headers', {})

    async def body(self):
        if not hasattr(self, 'cached_body'):
            self.cached_body = await self.response.body()
        return self.cached_body

    async def json(self):
        # Same implementation as Playwright Response.json()/text(), split into
        # its body read and UTF-8/JSON decode without a second body read.
        with self.profile.step('body_read'):
            body = await self.body()
        with self.profile.step('json_decode'):
            return json.loads(body.decode('utf-8'))


class TimedResponseContext:
    def __init__(self, context, profile):
        self.context, self.profile = context, profile

    async def __aenter__(self):
        with self.profile.step('response_listener_setup'):
            self.observed = await self.context.__aenter__()
        return self

    async def __aexit__(self, *args):
        with self.profile.step('response_wait_after_click'):
            return await self.context.__aexit__(*args)

    @property
    def value(self):
        async def resolve():
            with self.profile.step('response_resolve'):
                response = await self.observed.value
            self.profile.response = response
            return TimedResponse(response, self.profile)

        return resolve()


class TimedPage:
    def __init__(self, page, profile):
        self.page, self.profile = page, profile

    @property
    def url(self):
        return self.page.url

    def locator(self, selector):
        with self.profile.step('locator_setup'):
            return TimedLocator(self.page.locator(selector), self.profile)

    def expect_response(self, *args, **kwargs):
        with self.profile.step('response_listener_setup'):
            context = self.page.expect_response(*args, **kwargs)
        return TimedResponseContext(context, self.profile)
