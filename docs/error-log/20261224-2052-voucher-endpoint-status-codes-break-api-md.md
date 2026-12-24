# Voucher removal and Claim answer status codes api.md does not allow

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** cart, promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
api.md § Methods and status codes: a delete returns 204 with no body, and a create returns 201. The spec's `DELETE /api/v1/me/cart/platform-voucher` and `DELETE …/shops/{shopId}/voucher` answer 200 with the Cart (story 25, ticket 05), while the existing `DELETE /api/v1/me/cart/items/{itemId}` answers 204. `POST /api/v1/me/voucher-wallet/claims` creates a Claim and answers 200 (story 17, ticket 04).

## Root cause
The responses followed the Cart's PUT pattern ("answers the Cart") without checking the delete and create rules. The spec records no deviation.

## Fix
A new Claim answers 201 and a repeat 200, per api.md (user decision, 2026-12-24). The voucher `DELETE`s keep 200 with the Cart, and the spec records the deviation from api.md with its reason (the client needs the recalculated Cart without a follow-up `GET`). The spec and tickets 04 and 05 are updated.

## Lesson
Walk api.md's status-code rules for each new endpoint, including singleton sub-resources.
