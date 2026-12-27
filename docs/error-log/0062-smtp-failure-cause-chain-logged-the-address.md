# 0062 — A failed SMTP send logged the recipient's address through the exception's cause

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** notification / email sending
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/02-register-sends-verification-code.md`
- **Related commits:**
  - Introduced by: `e047bcb` feat(user): send a Verification code at register and verify it
  - Fixed by: the commit that carries this entry, `fix(notification): keep addresses out of failed-send logs`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`SmtpMailSender` wrapped the mail server's exception as the cause of `MailDeliveryException`. SMTP errors such as a rejected recipient name the address, and a failed listener logs the whole cause chain. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
spec.md: Codes and tokens never appear in logs, including listener failures (story 37).
VerificationAndResetLoggingIT against the old sender: MailSendException: The mail server rejected <address>
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** With the old `SmtpMailSender` restored, `VerificationAndResetLoggingIT.noSecretsInLogs` failed: the captured output held `MailSendException: The mail server rejected <address>` (address redacted here). `SmtpMailSenderTest.failedSendChainHasNoSecrets` also failed on the printed stack trace.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The redaction covered only the outer message; the cause was kept for diagnostics without checking what it carries.

## Risks it brings
Medium: every delivery failure for a rejected address writes that address to the logs, against ticket 02 and ADR-0026.

## How we solved it
`MailDeliveryException` no longer takes a cause; the message names only the failure's class. Two tests guard it: the unit test checks the whole printed stack trace, and the log-capture IT drives a failing send through the real listener.

## Code before
```java
// file: notification/internal/integration/SmtpMailSender.java
throw new MailDeliveryException(
        "The email could not be sent: " + e.getClass().getSimpleName(), e);
```

## Code after
```java
// file: notification/internal/integration/SmtpMailSender.java
throw new MailDeliveryException("The email could not be sent: " + e.getClass().getName());
```

## Prevention / lessons
A redaction test checks the full printed stack trace, not only `getMessage()`.

## Verification
`./mvnw -Dtest=SmtpMailSenderTest test` and `-Dit.test=VerificationAndResetLoggingIT verify` red before, green after; `./mvnw verify` green on `fix/email-verification-review`.
