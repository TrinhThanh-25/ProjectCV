# A refresh of a token that a reissue deleted revokes the live Session

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / refresh tokens, Seller registration
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`SellerRegistrationTokenRaceIT.registrationRacingRefreshKeepsTheSessionAlive`)
- **Fixed by:** `uncommitted`

## What
`SessionService.rotate` treated `markUsed == 0` as reuse and revoked the Session. When Seller registration's `reissue` deleted the unused token while the refresh waited, the 0 meant 'replaced', and the refresh revoked a Session the User was using (401 on the next call).

## Root cause
One result, zero rows, for two different cases: token used, token gone.

## Fix
On 0 rows, `rotate` revokes only if `tokens.existsById(tokenId)`, meaning the token is still there and used. A replaced token just answers 401 for that request.

## Lesson
Tell 'already used' from 'gone' before treating a zero row count as an attack.
