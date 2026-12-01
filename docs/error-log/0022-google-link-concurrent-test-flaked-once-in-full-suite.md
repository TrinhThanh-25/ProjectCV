# 0022 — `concurrentLinkingGivesOneLink` returned 409 once in a full run

- **Date/time found:** 2026-12-01 14:00 (+07:00)
- **Date/time resolved:** not resolved
- **Status:** open
- **Severity:** low
- **Module / feature:** user / Google sign-in linking (ticket 02)
- **Related issue / spec:** `.scratch/google-sign-in/issues/02-link-existing-user.md`
- **Related commits:**
  - Introduced by: `a1d5f5e` feat(user): link a Google sign-in to the User with the same email
  - Fixed by: none yet
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
While running `./mvnw verify` for ticket 04, `GoogleLinkExistingUserIT.concurrentLinkingGivesOneLink` failed once: one of four concurrent first sign-ins (same `sub`, same verified email) got 409 instead of 200. The same test passed alone 3 of 3 times and in the next full `verify` (262 ITs, 0 failures). It does not touch ticket 04's code (a different rate limit key and an untouched link path).

```text
GoogleLinkExistingUserIT.concurrentLinkingGivesOneLink:303
expected: 200
 but was: 409
```

## Evidence
- **Failing test or command:** the first full `./mvnw verify` of ticket 04; the re-run was green.
- **Request / response:** four parallel `POST /api/v1/auth/google` with one ID token; one answered 409.

## Root cause
Not established. Likely: `GoogleSignInService.signIn` retries once after a unique-constraint loss, and with four racers the retry can lose again (for example on `google_account.user_id`), which then maps to `USER_GOOGLE_ACCOUNT_CONFLICT` although the winner holds the same `sub`.

## Risks it brings
A client that signs in twice at once (a double tap) could see a spurious 409 and have to try again. Low likelihood, low impact, and no data is wrong.

## How we solved it
Not yet. Next step: loop the test to reproduce, then make the second attempt read the winner by `sub` before deciding on a conflict.

## Code before
n/a

## Code after
n/a

## Prevention / lessons
Concurrency tests with more than two racers need a retry that is safe for every loser, not only the first.

## Verification
Second full `./mvnw verify` green. Still open.
