# Seller registration returned the new Refresh token in the body for every client, with no refresh cookie for browsers

- **Date/time found:** 2026-12-14 16:42 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / seller-shop spec, ticket 02
- **Found by:** ticket-review of `.scratch/seller-shop` on `refactor/module-kind-folders`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The spec's API contract and ticket 02 had `POST /api/v1/me/seller-registration` return the new `TokenResponse` in the body, and nothing more. security.md (Token delivery) requires a browser client to get the Refresh token only in the `HttpOnly` cookie scoped to `/api/v1/auth/refresh`, with `refreshToken: null` in the body. Registration also deletes the Session's unused Refresh tokens. So a browser's cookie would keep a deleted token, and its next refresh would answer 401 and sign the User out, which is the opposite of story 5.

## Root cause
The spec treated the registration response as "the same body login returns", and didn't look at how `AuthController` delivers that body (`X-Client-Type`, `RefreshCookies`).

## Fix
The spec's API contract and implementation decisions, the story 1–2 independent test and ticket 02 now require delivery through the login and refresh path. Ticket 02 adds `SellerRegistrationIT.browserGetsRefreshCookie` and `SellerRegistrationIT.mobileGetsTokensInBody`.

## Lesson
A new endpoint that issues tokens outside `/api/v1/auth/**` must follow security.md's Token delivery rules. Check the controller that already issues tokens before specifying a new one.
