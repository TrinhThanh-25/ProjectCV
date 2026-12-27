# Voucher release on Cancellation would lock rows in the opposite order to checkout

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** order, promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
Ticket 06 fixes checkout's lock order: User row, platform voucher, shop vouchers by id, then Stock. Today `BuyerOrderTransitionService.cancel` calls `inventory.release(orderId)` (Stock rows) and then `payments.voidLine`. Ticket 07 adds `releaseShop` and `releasePlatform` to Cancellation without saying where. Appended after the Stock release, a cancel holds a Stock row and waits for a voucher row while a checkout of the same voucher and Variant holds the voucher row and waits for the Stock row: a deadlock. No ticket races cancel against checkout, so no test would show it. Ticket 08 (expiry) has the same gap.

## Root cause
The checkout lock order was set in ticket 06 without checking the other writers of the same rows.

## Fix
One lock order for every writer of voucher rows: platform vouchers, then shop vouchers by id, then Stock (user decision, 2026-12-24). Cancellation locks the Checkout row, releases the platform voucher, then the shop voucher, all before `InventoryApi.release`. The second inversion found while fixing it, shop voucher before platform voucher on cancel, is closed by the same order. Checkout expiry releases platform, then shop vouchers by id, before Reservations. The spec and tickets 07 and 08 are updated. `VoucherReleaseRaceIT.cancelAgainstCheckoutOfSameVouchersDoesNotDeadlock` guards it.

## Lesson
A lock order is a property of every writer of the rows, not of one flow; list the writers when fixing it.
