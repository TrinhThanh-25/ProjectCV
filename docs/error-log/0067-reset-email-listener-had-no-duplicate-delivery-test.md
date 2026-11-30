# 0067 — The Reset link email listener had no test that delivers one event twice

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** notification / email sending
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: `f2e1bfc` feat(user): reset a password with a Reset link
  - Fixed by: the commit that carries this entry, `fix(notification): keep addresses out of failed-send logs`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`PasswordResetEmailService.on(PasswordResetRequestedEvent)` had no duplicate-delivery test; the verification and Recipient listeners did. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
testing.md, Required tests: every event listener has a test that delivers the same event twice.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The test was written for the first listener and not repeated for the second.

## Risks it brings
Low: at-least-once delivery behaviour of this listener was unproven.

## How we solved it
Added `PasswordResetEmailServiceIT.duplicateDeliveryRepeatsTheSameLink`: two deliveries send two emails with the same link.

## Code before
```java
// no test
```

## Code after
```java
// file: notification/internal/service/PasswordResetEmailServiceIT.java
assertThat(sent).extracting(CapturedMail::resetToken).containsOnly(TOKEN);
```

## Prevention / lessons
When a listener is added, its IT is copied from an existing listener's IT, including the duplicate test.

## Verification
`./mvnw -Dit.test=PasswordResetEmailServiceIT verify` green; `./mvnw verify` green on `fix/email-verification-review`.
