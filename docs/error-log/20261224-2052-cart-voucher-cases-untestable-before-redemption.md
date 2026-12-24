# Ticket 05 tests ineligibility cases that need Redemptions, which arrive in ticket 06

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** cart / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
Story 26 includes "usage limit reached" (`PROMOTION_USAGE_EXHAUSTED`) and "already used by me" (`PROMOTION_ALREADY_REDEEMED`). Ticket 05's `CartVoucherIT.ineligibleApplyIs422` lists usage exhausted. `used_count` only rises through `redeem` (ticket 06), and the spec forbids SQL setup, so neither case can be arranged in ticket 05. `PROMOTION_ALREADY_REDEEMED` is not tested by any ticket at apply time.

## Root cause
The ticket split moved Redemption to ticket 06 without moving the tests that depend on it.

## Fix
The usage-exhausted and already-redeemed apply cases moved, unweakened, from ticket 05 to ticket 06 as `CartVoucherIT.exhaustedApplyIs422` and `alreadyRedeemedApplyIs422` (user decision, 2026-12-24).

## Lesson
After a split, check that each ticket's tests can arrange their state through what is built by then.
