# Public voucher lists use offset paging where api.md requires keyset

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
api.md § Pagination: offset pagination is for back-office (seller and admin) lists, and "Buyer-facing feeds use keyset pagination". Spec NFR 5 and the Endpoints table make `GET /api/v1/vouchers` and `GET /api/v1/shops/{slug}/vouchers` offset pages, and ticket 03 builds them that way.

## Root cause
Grilling Q16 chose offset pages for every list without separating public from back-office lists.

## Fix
The public lists are keyset feeds on `(validUntil, id)` with `cursor` and `size` (user decision, 2026-12-24). The Admin and Seller lists stay offset pages. The spec NFR 5, the Endpoints table and ticket 03 are updated, guarded by `PublicVoucherListIT.cursorWalksAllPages` and `badCursorIs400`.

## Lesson
Check each list's audience against api.md § Pagination.
