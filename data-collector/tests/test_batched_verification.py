import pytest
from playwright.async_api import async_playwright

from collector.browser.verification import page_obstacle, page_obstacle_legacy


async def test_batched_obstacle_scan_matches_existing_visibility_behavior():
    selectors = {'challenge_visible': ['#captcha', '.g-recaptcha', 'iframe[src*="captcha"]'],
                 'login_form': ['input[type="password"]']}
    cases = [
        ('<p>Products</p>', None),
        ('<div id="captcha" style="display:none">Hidden</div>', None),
        ('<div id="captcha" style="visibility:hidden">Hidden</div>', None),
        ('<div id="captcha" style="width:0;height:0;overflow:hidden"></div>', None),
        ('<div id="captcha" style="opacity:0">Verify</div>', 'MANUAL_ACTION_REQUIRED'),
        ('<div id="captcha" style="position:absolute;left:-9999px">Verify</div>', 'MANUAL_ACTION_REQUIRED'),
        ('<div class="g-recaptcha" style="display:contents"><span>Verify</span></div>', 'MANUAL_ACTION_REQUIRED'),
        ('<input type="password" style="display:none">', None),
        ('<input type="password">', 'LOGIN_REQUIRED'),
        ('<input type="password"><div id="captcha">Verify</div>', 'MANUAL_ACTION_REQUIRED'),
        ('<p>Verify you are human</p>', 'MANUAL_ACTION_REQUIRED'),
        ('<div style="display:none">Verify you are human</div>', None),
        ('<div>' + 'x' * 12001 + 'verify you are human</div>', None),
        ('<div class="g-recaptcha" style="display:none"></div>' * 3 + '<div class="g-recaptcha">Verify</div>', None),
        ('<div id="shadow"></div><script>document.querySelector("#shadow").attachShadow({mode:"open"}).innerHTML=\'<input type="password">\';</script>', 'LOGIN_REQUIRED'),
        ('<iframe src="about:blank#captcha"></iframe>', 'MANUAL_ACTION_REQUIRED'),
        ('<details><summary>Closed</summary><div id="captcha">Verify</div></details>', None)
    ]
    async with async_playwright() as playwright:
        browser = await playwright.chromium.launch(channel='chrome', headless=True)
        try:
            page = await browser.new_page()
            for html, expected in cases:
                await page.set_content(html)
                assert await page_obstacle_legacy(page, selectors) == expected, html
                assert await page_obstacle(page, selectors) == expected, html
            await page.set_content('<button>Verify</button>')
            extended = {'challenge_visible': ['button:has-text("Verify")']}
            assert await page_obstacle(page, extended) == await page_obstacle_legacy(page, extended)
        finally:
            await browser.close()
