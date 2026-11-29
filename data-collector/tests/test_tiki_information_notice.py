from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock

import pytest
from playwright.async_api import TimeoutError

from collector.sources.tiki.dialogs import acknowledge_product_information
from collector.util.errors import CollectorPaused


def fixture(count=1, visible=True):
    button = SimpleNamespace(count=AsyncMock(return_value=1), click=AsyncMock())
    dialog = MagicMock()
    dialog.filter.return_value = dialog
    dialog.count = AsyncMock(return_value=count)
    dialog.is_visible = AsyncMock(return_value=visible)
    dialog.wait_for = AsyncMock()
    dialog.get_by_role.return_value = button
    page = SimpleNamespace(url='https://tiki.vn/product-p274593234.html', locator=MagicMock(return_value=dialog))
    return page, dialog, button


async def test_acknowledges_only_known_information_notice():
    page, dialog, button = fixture()
    assert await acknowledge_product_information(page)
    dialog.get_by_role.assert_called_once_with('button', name='Xác Nhận', exact=True)
    button.click.assert_awaited_once_with(timeout=5000)
    dialog.wait_for.assert_awaited_once_with(state='hidden', timeout=5000)


@pytest.mark.parametrize('count,visible', [(0, True), (2, True), (1, False)])
async def test_unknown_ambiguous_or_hidden_dialog_is_not_clicked(count, visible):
    page, _, button = fixture(count, visible)
    assert not await acknowledge_product_information(page)
    button.click.assert_not_awaited()


@pytest.mark.parametrize('url', ['https://tiki.vn/customer/account/login', 'https://other.example/product-p1.html'])
async def test_notice_handler_stays_on_public_tiki_products(url):
    page, _, button = fixture()
    page.url = url
    assert not await acknowledge_product_information(page)
    page.locator.assert_not_called()
    button.click.assert_not_awaited()


async def test_notice_timeout_preserves_pause_instead_of_force_clicking():
    page, _, button = fixture()
    button.click.side_effect = TimeoutError('Covered')
    with pytest.raises(CollectorPaused, match='PRODUCT_INFORMATION_NOTICE_TIMEOUT'):
        await acknowledge_product_information(page)


async def test_manual_verification_takes_priority_over_information_notice(tmp_path, monkeypatch):
    from test_runner import fixture_runner
    runner, _, page = await fixture_runner(tmp_path)
    runner.obstacle_audits_remaining = 0
    notice = AsyncMock()
    monkeypatch.setattr('collector.runner.page_obstacle', AsyncMock(return_value='MANUAL_ACTION_REQUIRED'))
    monkeypatch.setattr('collector.sources.tiki.dialogs.acknowledge_product_information', notice)
    try:
        assert await runner._obstacle(page, {}) == 'MANUAL_ACTION_REQUIRED'
        notice.assert_not_awaited()
    finally:
        await runner.close()
