# 0031 — A Reset request for a suspended User returns early instead of doing comparable work

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / password reset while suspended
- **Related issue / spec:** `.scratch/admin-user-management/issues/05-password-reset-while-suspended.md (and spec.md story 18)`
- **Related commits:**
  - Introduced by: `65c8954` feat(user): refuse Password reset for a suspended User
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that the spec says the request "skips publishing for a suspended User but does comparable work, so its timing matches". `PasswordResetTokenService.issueFor` returns before the token upsert for a suspended User, as it does for an unknown email. An active User gets an extra DB write. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
PasswordResetTokenService.java:64-68
  if (user.get().isSuspended()) { return; }
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
The method's javadoc (lines 48-52) states that response time is not equalised.
```

## Root cause
The suspended branch reused the unknown-email shortcut. The existing javadoc accepted the timing gap for unknown emails, and the stricter spec sentence for suspended Users was not applied.

## Risks it brings
Low. A timing side channel could tell an active User from a suspended or unknown one by the extra row write. The difference is small and the mail goes out asynchronously.

## How we solved it
Not fixed yet. Pick one: (a) do the same token-hash work and a comparable write (for example an upsert that is rolled back or a no-op UPDATE) for a suspended User; or (b) change the spec sentence to match the accepted behaviour, recorded in the spec's decisions. This choice belongs to the user.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordResetTokenService.java
if (user.get().isSuspended()) {
    return;
}
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Timing statements in a spec get an explicit decision (equalise or not) recorded next to the code's javadoc, so the two cannot disagree.

## Verification
Pending the fix. Found by reading the code at HEAD `3e7753f`; no test fails today.
