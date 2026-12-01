# 0052 — The parallel-linking fix shipped without a test that failed first

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / Google sign-in (linking)
- **Related issue / spec:** `.scratch/google-sign-in/issues/02-link-existing-user.md`; error [0022](0022-google-link-concurrent-test-flaked-once-in-full-suite.md)
- **Related commits:**
  - Introduced by: `7166071` fix(user): a parallel sign-in of the same Google account is not a conflict
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Standards axis of the `code-review` skill on the Google sign-in commits. `7166071` is a bug fix, but its guard test `staggeredLinkingNeverConflictsWithItself` passed before the fix as well. The commit message and entry 0022 both disclose this. The fix is therefore not proven by any test.

```text
testing.md: a bug fix comes with a test that fails without the fix, written first.
7166071: "The race did not reproduce, so the added stress test was green before the fix too."
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none. `GoogleLinkExistingUserIT.staggeredLinkingNeverConflictsWithItself` (25 rounds × 8 callers) is green with and without the change in `GoogleAccountService.linkExisting`.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
docs/error-log/0022-…md: "because the race did not reproduce, it was green before the fix too and does not prove the fix"
```

## Root cause
The race is too narrow to hit from HTTP. It needs a second caller's lookup by `sub` to run before a first caller commits, and its `findByUserId` to run after. Nothing in the test widens that window.

## Risks it brings
If the fix regressed, so that the same `sub` again answered 409, no test would catch it. The impact is a rare spurious 409 on a first Google sign-in. It is not a security risk.

## How we solved it
Not solved yet. Options:
- Widen the window deterministically: a test-only hook or a test `GoogleAccountRepository` wrapper that pauses between `findByGoogleSub` and `findByUserId`.
- Write a service-level test that links the account between the two lookups.

## Code before
```java
// n/a: the gap is a missing test, not wrong code.
```

## Code after
```java
// pending
```

## Prevention / lessons
When a race does not reproduce over HTTP, make it reproducible with a seam before writing the fix. Do not ship a stress test that is green on both sides as the bug's guard.

## Verification
Pending: the new test must fail with `7166071` reverted and pass with it applied.
