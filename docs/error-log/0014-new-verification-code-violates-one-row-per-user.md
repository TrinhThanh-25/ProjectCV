# 0014 — Asking for a new Verification code failed with a duplicate key (500)

- **Date/time found:** 2026-12-01 07:20 (+07:00)
- **Date/time resolved:** 2026-12-01 07:25 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / email verification
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/03-verification-code-rules.md`
- **Related commits:**
  - Introduced by: `e047bcb` feat(user): send a Verification code at register and verify it (`issue` only ever inserted)
  - Fixed by: the ticket 03 commit (`feat(user): ask for a new Verification code, with send limits`)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The first run of the new `POST /api/v1/me/email-verification/code` tests answered 500 instead of 202 for every second code of a User. Register had already stored the User's first code, and the table keeps one row per User.

```text
DataIntegrityViolationException: could not execute batch [Batch entry 0 insert into identity.email_verification_code ...]
Caused by: PSQLException: ERROR: duplicate key value violates unique constraint "uk_email_verification_code_user_id"
```

## Evidence
- **Failing test or command:** `VerificationCodeRulesIT` (4 tests) and `VerificationSendRateLimitIT` (2 tests): `Status expected:<202> but was:<500>`. 6 failures of 25 run.
- **Database state:** one row per User, unique key `uk_email_verification_code_user_id`.
- **Request / response:** `POST /api/v1/me/email-verification/code` → 500.

## Root cause
Ticket 02 only needed the first code, so `VerificationCodeService.issue` always inserted. Ticket 03 issues a second code for the same User, which the one-row-per-User key forbids.

## Risks it brings
Every code request after register would fail, so a User with an expired code could never verify. A delete-then-insert fix would still race on the unique key under parallel requests.

## How we solved it
`issue` now replaces the row with one atomic UPDATE (`replaceCode`: new hash, new expiry, attempts back to 0) and inserts only when the User has no code yet, which happens at register for a brand-new User. Delete-then-insert was rejected because two parallel requests could both insert. Guarded by `VerificationCodeRulesIT`.

## Code before
```java
// file: user/internal/service/VerificationCodeService.java
codes.save(EmailVerificationCode.issue(userId.value(), verificationCodes.hash(code), expiresAt));
```

## Code after
```java
// file: user/internal/service/VerificationCodeService.java
String hash = verificationCodes.hash(code);
if (codes.replaceCode(userId.value(), hash, expiresAt, clock.instant()) == 0) {
    codes.save(EmailVerificationCode.issue(userId.value(), hash, expiresAt));
}
```

## Prevention / lessons
A table with one row per owner needs a replace path (or an upsert) from the start, even when the first ticket only creates. Ticket 04 (reset tokens) has the same shape, so it should use the same approach.

## Verification
`./mvnw verify` green, 153 integration tests, 0 failures.
