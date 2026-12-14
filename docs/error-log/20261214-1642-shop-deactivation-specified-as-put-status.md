# Shop deactivation was specified as `PUT …/status`, not as `POST` actions

- **Date/time found:** 2026-12-14 16:42 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** shop / seller-shop spec, ticket 04
- **Found by:** ticket-review of `.scratch/seller-shop` on `refactor/module-kind-folders`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The spec and ticket 04 specified `PUT /api/v1/seller/shop/status {status}`. api.md (URL space) says a state transition is a `POST` sub-resource named after the action. No ADR records a deviation. This is the same mistake as [0073](0073-make-default-is-put-not-post-action.md).

## Root cause
The grilling recommended a status field to keep the endpoint count low, without checking the URL rules of api.md.

## Fix
The spec and ticket 04 now specify `POST /api/v1/seller/shop/deactivate` and `POST /api/v1/seller/shop/reactivate`, each returning 200 with the Shop. The test of invalid status values is replaced by `ShopStatusIT.noShopIs404`.

## Lesson
When a spec gives an endpoint for a state change, check it against api.md's state-transition rule during the grilling, not only in the ticket review.
