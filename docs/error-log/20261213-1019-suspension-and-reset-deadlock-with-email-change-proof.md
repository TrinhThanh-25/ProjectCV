# A Suspension raced against an Email change proof deadlocked and returned 500

- **Date/time found:** 2026-12-13 10:19 (+07:00)
- **Date/time resolved:** 2026-12-13 10:24 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / profile-and-avatar ticket 04
- **Related issue / spec:** `.scratch/profile-and-avatar/issues/04-email-change-hardening.md` (story 22, contended)
- **Related commits:**
  - Introduced by: uncommitted (the first version of the clearing, in this ticket)
  - Fixed by: uncommitted
- **Related branch / PR:** `feat/profile-and-avatar`

## What occurred
`EmailChangeClearedRaceIT.suspensionAgainstProof` returned 500 for the proof in 5 of 5 repetitions after the Suspension was first made to delete the Pending email row after its conditional update.

```text
WARN  org.hibernate.orm.jdbc.error : ERROR: deadlock detected
ERROR ProblemDetailsAdvice : Unhandled exception on POST /api/v1/admin/users/{id}/suspend
org.springframework.dao.CannotAcquireLockException: JDBC exception executing SQL [ERROR: deadlock detected
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=EmailChangeClearedRaceIT verify`; the test log in `target/failsafe-reports` shows the Postgres deadlock above.

## Root cause
Opposite lock order. A proof locks the `email_change_codes` row (the guess is counted) and then the `users` row (the switch). The first version of the Suspension, and of the Password reset, locked `users` (the conditional update) and then deleted the `email_change_codes` row.

## Risks it brings
An Admin's Suspension, or a User's Password reset, fails with 500 whenever it meets a proof by the same User. A failed Suspension leaves a User active that an Admin meant to stop.

## How we solved it
`AdminUserService.suspend` and `PasswordResetTokenService.complete` now delete the Pending email row first, in their own transaction, and then take the `users` lock, the same order as a proof. A refusal after that point rolls the deletion back. Alternative rejected: catching the deadlock and retrying, which hides the bug.

## Code before
```java
users.suspend(...); sessions.revokeAll(target); emailChangeCodes.discard(target);
```

## Code after
```java
emailChangeCodes.discard(target);   // first, same lock order as a proof
users.lockById(...); ... users.suspend(...); sessions.revokeAll(target);
```

## Prevention / lessons
When a new table joins a write that already locks `users`, state the lock order next to it. Contended tests found this in minutes; keep them.

## Verification
`./mvnw -Dit.test='EmailChange*IT,PasswordReset*IT,AdminSuspensionIT' verify` green.
