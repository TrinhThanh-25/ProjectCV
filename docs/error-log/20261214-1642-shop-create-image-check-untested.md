# Ticket 03 built the logo and banner check on Shop create, but no test covered it

- **Date/time found:** 2026-12-14 16:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop ticket 03
- **Found by:** ticket-review of `.scratch/seller-shop` on `refactor/module-kind-folders`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
Ticket 03 has `POST /api/v1/seller/shop` accept `logoImageId` and `bannerImageId` and check them with `MediaApi.requireUsable`. Its tests table had no row for it, and ticket 04's image tests (stories 19–21) use only `PUT`. A wrong check on create would have shipped untested.

## Root cause
The image stories are worded as edits, so their tests were attached to the edit ticket. The create path took the same field without a story of its own.

## Fix
Ticket 03 adds `SellerShopIT.createWithLogoAndBanner` and `SellerShopIT.createWithUnusableImageIs422` (another User's, `PENDING` and unknown Images).

## Lesson
When a ticket builds behaviour that a later ticket's story describes, add a test row for it in the ticket that builds it.
