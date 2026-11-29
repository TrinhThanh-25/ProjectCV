from unittest.mock import AsyncMock

import httpx
import pytest

from collector.browser.policy import RobotsPolicy
from collector.util.errors import CollectorPaused, SourceLimited
from collector.util.events import Events


async def setup_policy(tmp_path, responses):
    policy = RobotsPolicy(Events(tmp_path))
    await policy.client.aclose()
    iterator = iter(responses)
    policy.client = httpx.AsyncClient(transport=httpx.MockTransport(lambda _: next(iterator)))
    return policy


async def test_invalid_html_then_valid_robots_is_retried_with_backoff(tmp_path, monkeypatch):
    sleep = AsyncMock()
    monkeypatch.setattr('collector.browser.policy.asyncio.sleep', sleep)
    policy = await setup_policy(tmp_path, [httpx.Response(200, text='<html>Error</html>'),
                                         httpx.Response(200, text='User-agent: *\nDisallow: /private')])
    try:
        assert await policy.allowed('https://tiki.vn/product-p1.html')
        assert not await policy.allowed('https://tiki.vn/private')
        sleep.assert_awaited_once_with(5)
    finally:
        await policy.close()


async def test_invalid_robots_never_becomes_allow_all(tmp_path, monkeypatch):
    sleep = AsyncMock()
    monkeypatch.setattr('collector.browser.policy.asyncio.sleep', sleep)
    policy = await setup_policy(tmp_path, [httpx.Response(200, text='<html>Error</html>') for _ in range(3)])
    try:
        with pytest.raises(CollectorPaused, match='ROBOTS_INVALID_RESPONSE'):
            await policy.allowed('https://tiki.vn/product-p1.html')
        assert policy.cache == {}
        assert [call.args[0] for call in sleep.await_args_list] == [5, 10]
    finally:
        await policy.close()


@pytest.mark.parametrize('status', [401, 403, 429])
async def test_robots_access_limit_is_not_retried(tmp_path, monkeypatch, status):
    sleep = AsyncMock()
    monkeypatch.setattr('collector.browser.policy.asyncio.sleep', sleep)
    policy = await setup_policy(tmp_path, [httpx.Response(status)])
    try:
        with pytest.raises(SourceLimited):
            await policy.allowed('https://tiki.vn/product-p1.html')
        sleep.assert_not_awaited()
        assert policy.cache == {}
    finally:
        await policy.close()
