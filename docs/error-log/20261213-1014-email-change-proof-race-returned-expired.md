# Two proofs of one Email change code: the second returned 422 instead of 200

- **Date/time found:** 2026-12-13 10:14 (+07:00)
- **Date/time resolved:** 2026-12-13 10:24 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / profile-and-avatar ticket 04 (hardening of ticket 03)
- **Related issue / spec:** `.scratch/profile-and-avatar/issues/04-email-change-hardening.md` (story 19)
- **Related commits:**
  - Introduced by: `2fc7c8a` feat(identity): start and prove an Email change, with its refusals
  - Fixed by: uncommitted
- **Related branch / PR:** `feat/profile-and-avatar`

## What occurred
`EmailChangeProveRaceIT.sameCodeProvedTwiceSwitchesOnce` (written first, ticket 04) released two proofs of the same right code together. One returned 200; the other returned 422 `IDENTITY_VERIFICATION_CODE_EXPIRED`, where the spec says both return 200 with the same body.

```text
"422 {... "code":"IDENTITY_VERIFICATION_CODE_EXPIRED"}", "200 {"id":"...","emailVerified":true,"pendingEmail":null,...}"
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=EmailChangeProveRaceIT verify`, failed before the fix.
- **Database state:** the User's email was the new address and the row was gone, so exactly one switch happened. Only the answer to the loser was wrong.

## Root cause
`EmailChangeCodeService.check` counted the guess (`claimAttempt`) before anything else. Both proofs update the one row, so the loser waits on the winner's row lock. The winner's transaction deletes the row and switches the email, then commits. The loser's `claimAttempt` re-checks its condition on the deleted row, matches nothing, and the method returned `EXPIRED` at once. The "already switched" re-read existed only on the later `deleteIfUnexpired` path, which this interleaving never reached.

## Risks it brings
A client retrying a proof (a double tap, a retry after a lost response) is told the code expired although the email switched. Likelihood is low, impact is a confusing error on a successful change.

## How we solved it
`check` now reads the row's Pending email before counting the guess. When the guess matches no row, or the row vanishes, it re-reads the User, and if their email already equals the Pending email that was read, it returns `SWITCHED` (200). A User whose row is simply gone still gets `EXPIRED`. Guarded by `EmailChangeProveRaceIT.sameCodeProvedTwiceSwitchesOnce`.

## Code before
```java
// file: identity/internal/service/verification/EmailChangeCodeService.java
if (codes.claimAttempt(userId.value(), VerificationCodeService.MAX_ATTEMPTS, now) == 0) {
    return Check.EXPIRED;
}
```

## Code after
```java
Optional<EmailChangeCode> seen = codes.findByUserId(userId.value());
if (seen.isEmpty()) { return Check.EXPIRED; }
String seenPending = seen.get().getPendingEmail();
if (codes.claimAttempt(userId.value(), VerificationCodeService.MAX_ATTEMPTS, now) == 0) {
    return alreadySwitchedTo(userId, seenPending) ? Check.SWITCHED : Check.EXPIRED;
}
```

## Prevention / lessons
Ticket 03 had no race test for this story. Every conditional-update loser path needs its own contended test, as concurrency.md asks.

## Verification
`./mvnw -Dit.test='EmailChange*IT' verify` green.
