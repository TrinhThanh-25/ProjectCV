# 0054 — Story 9 of Google sign-in has no test, and its deferral is not recorded

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / Google sign-in (returning User)
- **Related issue / spec:** `.scratch/google-sign-in/spec.md` story 9; `.scratch/google-sign-in/issues/01-google-sign-in-new-and-returning.md`
- **Related commits:**
  - Introduced by: `36cf272` feat(user): sign in with a Google ID token
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Spec axis of the `code-review` skill. Ticket 01 asks for a test that a returning Google User is still recognised after changing their email through the profile API (story 9). No such test exists. The email-change feature (roadmap step 5) does not exist yet either: there is no `/me/email` endpoint, and `User.email` is `updatable = false`. So the story cannot be tested yet. But neither the spec, the ticket nor a commit message records that it was deferred.

```text
spec.md:47  9. [P2] As a Google User who changed my email here (step 5), I want Google sign-in to keep working, so that the two emails needn't match.
spec.md:6   Blocked by: … step 5 (email change, for story 9).
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none. `GoogleSignInIT` has `returningUserIsTheSameUser` and `changedGoogleEmailKeepsTheUser` (story 8), but nothing for story 9.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
grep -rn "/me/email" src/ → no matches
```

## Root cause
The ticket was implemented before its blocker (step 5) existed. The part that could not be done was skipped silently, not written down.

## Risks it brings
Story 9 could be forgotten once step 5 lands. The code matches on `sub` only (`GoogleAccountService.signIn`), so it should already behave correctly, but nothing proves it. Low risk.

## How we solved it
Not solved yet. Record the deferral in the spec's Comments section or as a follow-up ticket tied to step 5. Add the test when the email-change endpoint exists.

## Code before
```java
// n/a: missing test.
```

## Code after
```java
// pending
```

## Prevention / lessons
When part of a ticket is blocked, write the deferral into the ticket or spec in the same commit, and keep the ticket open for that part.

## Verification
Pending: a `GoogleSignInIT` test that changes the User's email through the profile API, then signs in with Google.
