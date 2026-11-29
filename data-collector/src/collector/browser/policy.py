import asyncio
import time
from urllib.parse import urlsplit

import httpx
from protego import Protego

from collector.util.errors import CollectorPaused, SourceLimited


class RobotsPolicy:
    def __init__(self, events):
        self.cache = {}
        self.events = events
        self.last_request = {}
        self.client = httpx.AsyncClient(timeout=20, follow_redirects=False, trust_env=False)

    async def close(self):
        await self.client.aclose()

    async def rules(self, url):
        parsed = urlsplit(url)
        origin = f"{parsed.scheme}://{parsed.netloc}"
        if origin not in self.cache:
            for attempt in range(3):
                try:
                    response = await self.client.get(origin + "/robots.txt")
                except httpx.HTTPError:
                    raise CollectorPaused("ROBOTS_UNAVAILABLE: policy check failed, no exhaustion inferred") from None
                if response.status_code in {401, 403, 429}:
                    raise SourceLimited("ROBOTS_ACCESS_LIMIT")
                if response.status_code != 200 or len(response.content) > 2_000_000:
                    # Includes 404: require a retrievable policy.
                    raise CollectorPaused("ROBOTS_UNAVAILABLE: retrieve/review platform policy before crawling")
                text = response.text
                if "<html" not in text.lower() and "user-agent" in text.lower():
                    break
                if attempt == 2:
                    raise CollectorPaused("ROBOTS_INVALID_RESPONSE")
                delay = 5 * 2 ** attempt
                self.events.emit('ROBOTS_RESPONSE_RETRY', attempt=attempt + 1, backoffSeconds=delay)
                await asyncio.sleep(delay)
            rules = Protego.parse(text)
            self.cache[origin] = rules
        return origin, self.cache[origin]

    async def allowed(self, url):
        _, rules = await self.rules(url)
        return rules.can_fetch(url, "ProjectCVCollector")

    async def pace(self, url, delay):
        origin, rules = await self.rules(url)
        required = max(delay, rules.crawl_delay("ProjectCVCollector") or rules.crawl_delay("*") or 0)
        rate = rules.request_rate("ProjectCVCollector") or rules.request_rate("*")
        if rate:
            required = max(required, rate.seconds / rate.requests)
        last = self.last_request.get(origin, 0)
        await asyncio.sleep(max(0, required - (time.monotonic() - last)))
        self.last_request[origin] = time.monotonic()
