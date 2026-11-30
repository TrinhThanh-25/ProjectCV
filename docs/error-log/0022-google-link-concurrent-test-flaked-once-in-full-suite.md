# 0022 — `concurrentLinkingGivesOneLink` returned 409 once in a full run

- **Date/time found:** 2026-12-01 14:00 (+07:00)
- **Date/time resolved:** 2026-12-01 14:30 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / Google sign-in linking (ticket 02)
- **Related issue / spec:** `.scratch/google-sign-in/issues/02-link-existing-user.md`
- **Related commits:**
  - Introduced by: `a1d5f5e` feat(user): link a Google sign-in to the User with the same email
  - Fixed by: the commit "fix(user): a parallel sign-in of the same Google account is not a conflict" (see `git log` for 0022)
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
Found by reading the code; the failure itself was **not reproduced** (the original test 1 failure in about 5 runs, then 25 rounds x 8 callers and 4 runs x 12 callers all green). `GoogleAccountService.linkExisting` answered 409 whenever the User already had any link (`existsByUserId`). A caller whose lookup by `sub` ran before a parallel caller committed its link then reached `linkExisting` after the commit, saw the User linked, and got `USER_GOOGLE_ACCOUNT_CONFLICT`, although the link was to its own `sub`. The retry in `GoogleSignInService` never ran, because this path throws a `DomainException`, not a constraint violation. The trigger is the timing between the two lookups; the cause is that the conflict check ignored which `sub` holds the link.

## Risks it brings
A client that signs in twice at once (a double tap) could see a spurious 409 and have to try again. Low likelihood, low impact, and no data is wrong.

## How we solved it
`linkExisting` now reads the User's link (`findByUserId`) instead of asking whether one exists. The same `sub` signs the User in as a returning User; a different `sub` is still 409. Added `staggeredLinkingNeverConflictsWithItself` (25 rounds x 8 callers) as a guard; because the race did not reproduce, it was green before the fix too and does not prove the fix. The existing different-sub conflict tests keep the 409 rule covered.

## Code before
```java
// file: user/internal/service/GoogleAccountService.java
if (googleAccounts.existsByUserId(user.getId())) {
    throw accountConflict();
}
```

## Code after
```java
// file: user/internal/service/GoogleAccountService.java
Optional<GoogleAccount> existing = googleAccounts.findByUserId(id);
if (existing.isPresent()) {
    if (existing.get().getGoogleSub().equals(googleSub)) {
        return sessions.open(userId, roles, userAgent);
    }
    throw accountConflict();
}
```

## Prevention / lessons
Concurrency tests with more than two racers need a retry that is safe for every loser, not only the first.

## Verification
`./mvnw verify` green after the fix (see the commit). Not provable by a red-then-green test, because the race did not reproduce.
