# The voucher edit endpoint uses PATCH, which api.md forbids

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
api.md § Methods and status codes: "`PUT` replaces the whole editable resource. `PATCH` is not used until a real partial-update need appears." No endpoint in the codebase maps `PATCH`. The vouchers spec (Endpoints table, stories 7 and 8) and tickets 01, 02 and 06 edit a voucher with `PATCH /api/v1/admin/platform-vouchers/{id}` and `PATCH /api/v1/seller/vouchers/{id}`.

## Root cause
The grilling answer (Q17) said "edit" and the spec picked a method without walking api.md's method rules.

## Fix
Edit is a full `PUT` with every editable field (user decision, 2026-12-24). A locked field is refused only when its value changes. The spec, tickets 01, 02 and 06 are updated, guarded by `AdminVoucherIT.editsUnusedVoucher` and `AdminVoucherIT.unchangedLockedTermsAreAccepted`.

## Lesson
When a spec names an HTTP method, check it against api.md § Methods before writing it down.
