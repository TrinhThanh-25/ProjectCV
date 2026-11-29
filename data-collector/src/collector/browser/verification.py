import asyncio
import time
from urllib.parse import urlsplit

from playwright.async_api import Error

from collector.util.errors import CollectorPaused


async def any_visible(page, selectors):
    for selector in selectors:
        locator = page.locator(selector)
        # is_visible does not wait, so polling remains interruptible.
        for index in range(min(await locator.count(), 3)):
            if await locator.nth(index).is_visible():
                return True
    return False


async def page_obstacle_legacy(page, selectors) -> str | None:
    path = urlsplit(page.url).path.lower()
    if any(marker in path for marker in selectors.get("challenge_url_patterns", [])):
        return "MANUAL_ACTION_REQUIRED"
    if await any_visible(page, selectors.get("challenge_visible", [])):
        return "MANUAL_ACTION_REQUIRED"
    if any(marker in path for marker in selectors.get("login_url_patterns", [])):
        return "LOGIN_REQUIRED"
    if await any_visible(page, selectors.get("login_form", [])):
        return "LOGIN_REQUIRED"
    # Visible challenge copy only; an invisible CAPTCHA library script is not evidence.
    text = (await page.locator("body").inner_text()).lower() if await page.locator("body").count() else ""
    if any(marker in text[:12000] for marker in ("verify you are human", "xác minh bạn là con người", "unusual traffic", "access denied", "too many requests")):
        return "MANUAL_ACTION_REQUIRED"
    return None


VISIBLE_SCAN = r"""(elements, groups) => {
    const visible = element => {
        const style = getComputedStyle(element);
        if (style.display === 'contents') {
            return [...element.childNodes].some(child => {
                if (child.nodeType === Node.ELEMENT_NODE) return visible(child);
                if (child.nodeType !== Node.TEXT_NODE) return false;
                const range = document.createRange();
                range.selectNode(child);
                const rect = range.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
            });
        }
        if (element.checkVisibility && !element.checkVisibility()) return false;
        if (style.visibility !== 'visible') return false;
        const rect = element.getBoundingClientRect();
        return rect.width > 0 && rect.height > 0;
    };
    const anyVisible = selectors => selectors.some(selector =>
        elements.filter(element => element.matches(selector)).slice(0, 3).some(visible));
    try {
        const body = elements.find(element => element.tagName === 'BODY');
        const text = (body?.innerText || '').toLowerCase().slice(0, 12000);
        return {
            challenge: anyVisible(groups.challenge),
            login: anyVisible(groups.login),
            textChallenge: ['verify you are human', 'xác minh bạn là con người',
                'unusual traffic', 'access denied', 'too many requests'].some(marker => text.includes(marker))
        };
    } catch (_) { return {fallback: true}; }
}"""


async def page_obstacle(page, selectors) -> str | None:
    path = urlsplit(page.url).path.lower()
    if any(marker in path for marker in selectors.get('challenge_url_patterns', [])):
        return 'MANUAL_ACTION_REQUIRED'
    groups = {'challenge': selectors.get('challenge_visible', []), 'login': selectors.get('login_form', [])}
    combined = ', '.join(dict.fromkeys([*groups['challenge'], *groups['login'], 'body']))
    locator = page.locator(combined)
    if not hasattr(locator, 'evaluate_all'):
        return await page_obstacle_legacy(page, selectors)
    try:
        # Playwright resolves the selector union, including open shadow roots.
        # Only booleans return from the page; no body text is persisted/logged.
        result = await locator.evaluate_all(VISIBLE_SCAN, groups)
    except Error:
        return await page_obstacle_legacy(page, selectors)
    if result.get('fallback'):
        return await page_obstacle_legacy(page, selectors)
    if result['challenge']:
        return 'MANUAL_ACTION_REQUIRED'
    if any(marker in path for marker in selectors.get('login_url_patterns', [])) or result['login']:
        return 'LOGIN_REQUIRED'
    if result['textChallenge']:
        return 'MANUAL_ACTION_REQUIRED'
    return None


async def wait_for_manual_action(page, source, selectors, settings, events, reason):
    events.emit(reason, source=source.upper())
    print("Google Chrome is open. Please log in or complete verification manually in Chrome. No password is requested in this terminal.", flush=True)
    if settings.headless:
        raise CollectorPaused(reason)
    deadline = time.monotonic() + settings.manual_action_timeout_seconds
    while time.monotonic() < deadline:
        await asyncio.sleep(settings.poll_seconds)
        if not await page_obstacle(page, selectors):
            # Session is inferred from public UI only; no cookie inspection/export.
            if reason == "LOGIN_REQUIRED":
                if not await any_visible(page, selectors.get("login_success", [])):
                    continue
            events.emit("MANUAL_ACTION_COMPLETED", source=source.upper())
            return
    raise CollectorPaused(f"{reason}: manual action timeout; queue saved, rerun after verification")
