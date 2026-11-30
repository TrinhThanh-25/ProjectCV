# 0068 — Deleting a handled publication was untested for the verification and reset events

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / email verification and reset
- **Related issue / spec:** `.scratch/email-verification-and-reset/spec.md`
- **Related commits:**
  - Introduced by: `e047bcb` feat(user): send a Verification code at register and verify it
  - Fixed by: the commit that carries this entry, `fix(notification): keep addresses out of failed-send logs`
- **Related branch / PR:** fix/email-verification-review

## What occurred
The spec requires that a handled publication is deleted. Only `RecipientDirectoryModuleIT` waited for that, for a different event. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
spec.md P1 row: The event publication is deleted once handled.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The deletion is a global setting (`completion-mode: delete`), so it was assumed rather than tested per event.

## Risks it brings
Low: a config change could keep publications (with plaintext codes, ADR-0026) without any test failing.

## How we solved it
`PasswordResetEmailServiceIT` and `VerificationEmailServiceIT` now each assert that no publication carrying the address is left once the email is sent.

## Code before
```java
// no assertion
```

## Code after
```java
// file: notification/internal/service/PasswordResetEmailServiceIT.java
Awaitility.await().until(() -> publicationsFor(email) == 0);
```

## Prevention / lessons
A spec retention requirement gets a test per event type that carries a secret.

## Verification
`./mvnw -Dit.test=PasswordResetEmailServiceIT,VerificationEmailServiceIT verify` green; `./mvnw verify` green on `fix/email-verification-review`.
