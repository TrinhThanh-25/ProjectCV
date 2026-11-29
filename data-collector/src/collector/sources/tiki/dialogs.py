"""Acknowledge only Tiki's observed public product-information notice."""
import re
from urllib.parse import urlsplit

from collector.util.errors import CollectorPaused
from playwright.async_api import TimeoutError as PlaywrightTimeout


NOTICE = (
    'Thông tin chỉ hỗ trợ bạn hiểu rõ hơn về sản phẩm, không nhằm mục đích quảng cáo. '
    'Vui lòng xác nhận nếu bạn có nhu cầu tìm hiểu về sản phẩm.'
)


async def acknowledge_product_information(page):
    url = urlsplit(page.url)
    if url.scheme != 'https' or url.hostname != 'tiki.vn' or not re.search(r'-p\d+\.html$', url.path):
        return False
    dialog = page.locator('[role="dialog"]').filter(has_text=NOTICE).filter(has_text='Xác nhận thông tin')
    if await dialog.count() != 1 or not await dialog.is_visible():
        return False
    # Ordinary UI click; never dismiss generic dialogs, consent prompts,
    # login forms or verification controls, and never bypass actionability.
    button = dialog.get_by_role('button', name='Xác Nhận', exact=True)
    if await button.count() != 1:
        return False
    try:
        await button.click(timeout=5000)
        await dialog.wait_for(state='hidden', timeout=5000)
    except PlaywrightTimeout:
        raise CollectorPaused('PRODUCT_INFORMATION_NOTICE_TIMEOUT: checkpoint preserved') from None
    return True
