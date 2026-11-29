"""Click the public review pager and read only its observed review response."""
import re
from urllib.parse import parse_qs, urlsplit

from playwright.async_api import Error, TimeoutError as PlaywrightTimeout

from collector.sources.tiki.reviews import parse_review_response
from collector.util.errors import CollectorPaused, SourceLimited, ReviewResponseError


async def invalid_response_error(response):
    diagnostic = {'httpStatus': response.status,
                  'contentType': response.headers.get('content-type'), 'bodyUnavailable': False}
    try:
        body = await response.body()
    except Error:
        diagnostic['bodyUnavailable'] = True
        return ReviewResponseError('REVIEW_UI_INVALID_JSON', diagnostic)
    lower = body.lower()
    html = lower.lstrip().startswith((b'<!doctype html', b'<html'))
    diagnostic.update(bodyBytes=len(body), htmlResponse=html, productHtml=b'__next_data__' in lower)
    if html and any(marker in lower for marker in (b'captcha', b'cf-chl-', b'verify you are human',
                    b'access denied', b'too many requests', b'unusual traffic')):
        return SourceLimited('REVIEW_UI_VERIFICATION_RESPONSE: checkpoint preserved')
    return ReviewResponseError('REVIEW_UI_INVALID_JSON', diagnostic)


def matches_review_response(response, source, product_id, target):
    parsed = urlsplit(response.url)
    query = parse_qs(parsed.query)
    return (parsed.scheme == 'https' and source.is_catalog_host(response.url) and parsed.path == '/api/v2/reviews'
            and query.get('product_id') == [product_id] and query.get('page') == [str(target)])


async def click_review_page(page, source, current, before_click, after_click):
    if current.page is None or current.last_page is None or current.page >= current.last_page:
        return None
    options = source.selectors.get('reviews', {})
    selector = options.get('page_buttons')
    if not selector:
        return None
    product_id = source.product_identity(page.url)[0]
    if not product_id or not source.is_catalog_host(page.url):
        raise CollectorPaused('NON_PUBLIC_REVIEW_PAGE')
    target = current.page + 1
    try:
        # Initialize the lazily rendered review section once. Later clicks
        # scroll their own pagination button into view through auto-waiting.
        if current.page == 1:
            widget = page.locator(options.get('widget', '.customer-reviews'))
            if await widget.count():
                await widget.first.scroll_into_view_if_needed()
        button = page.locator(selector).filter(has_text=re.compile(rf'^\s*{target}\s*$')).first
        try:
            await button.wait_for(state='visible', timeout=5000)
        except PlaywrightTimeout:
            # Some visits lazily render the pager again. Restore the old scroll
            # only when auto-waiting cannot find the next public UI control.
            if current.page == 1:
                return None
            widget = page.locator(options.get('widget', '.customer-reviews'))
            if not await widget.count():
                return None
            await widget.first.scroll_into_view_if_needed()
            await button.wait_for(state='visible', timeout=5000)
    except PlaywrightTimeout:
        return None
    try:
        if not await button.is_enabled(timeout=5000) or await button.get_attribute('aria-disabled', timeout=5000) == 'true':
            return None
    except PlaywrightTimeout:
        # Hydration can replace the pager after wait_for succeeded. Preserve
        # challenge checks and let the runner defer this product's review job.
        await after_click()
        raise CollectorPaused('REVIEW_UI_TIMEOUT: checkpoint preserved') from None
    await before_click()
    try:
        # The site makes this request in response to the real UI click. Never
        # construct a URL, fetch an endpoint ourselves, or persist its raw JSON.
        async with page.expect_response(
                lambda response: matches_review_response(response, source, product_id, target),
                timeout=45000) as observed:
            await button.click()
        response = await observed.value
    except PlaywrightTimeout:
        await after_click()
        raise CollectorPaused('REVIEW_UI_TIMEOUT: checkpoint preserved') from None
    if response.status in (401, 403, 429):
        raise SourceLimited('REVIEW_UI_ACCESS_LIMIT')
    if response.status != 200:
        raise CollectorPaused('REVIEW_UI_RESPONSE_FAILED: checkpoint preserved')
    try:
        payload = await response.json()
    except Error:
        await after_click()
        raise CollectorPaused('REVIEW_UI_BODY_UNAVAILABLE') from None
    except (ValueError, TypeError):
        # A non-JSON response must not skip challenge/ownership checks.
        await after_click()
        error = await invalid_response_error(response)
        raise error from None
    await after_click()
    if not source.is_catalog_host(page.url) or source.product_identity(page.url)[0] != product_id:
        raise CollectorPaused('REVIEW_UI_PRODUCT_CHANGED')
    result = parse_review_response(payload, page.url, product_id, source.settings)
    if not result.available or result.page != target or not result.entries:
        raise CollectorPaused('REVIEW_UI_PAGE_MISMATCH: checkpoint preserved')
    return result
