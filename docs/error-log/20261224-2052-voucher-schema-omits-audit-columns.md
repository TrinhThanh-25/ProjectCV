# The voucher schema omits the audit columns and FK indexes persistence.md requires

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
persistence.md § Tables and columns:
- an aggregate root carries `created_at`, `updated_at`, `created_by`, `updated_by` and `version`, and a child row carries `created_at` and `updated_at`;
- every foreign-key column has an index unless a key covers it.

The spec's `vouchers` has `created_at` and `version` only. `voucher_claims` and `voucher_redemptions` carry `claimed_at` and `redeemed_at` with no `created_at`/`updated_at`. No index is named for `voucher_claims.user_id`, `voucher_redemptions.checkout_id` or `voucher_redemptions.order_id`. The order-lifecycle review found the same gap (`20261224-0958-order-schema-omits-audit-columns`).

## Root cause
The schema was written from the domain fields without walking persistence.md's column rules.

## Fix
The spec's Schema now gives the aggregate roots (`vouchers`, `carts`) the full audit columns and `version`, and the child rows (`voucher_claims`, `voucher_redemptions`, `cart_shop_vouchers`) `created_at` and `updated_at`. Every table has an `id` primary key, which replaces `carts(user_id PK)` and `voucher_claims`' composite key, and names an index for each uncovered foreign key (user decision, 2026-12-24). Tickets 04, 05 and 06 point to it.

## Lesson
Same lesson as the order-lifecycle entry: walk persistence.md's column and index rules for every table a spec lists.
