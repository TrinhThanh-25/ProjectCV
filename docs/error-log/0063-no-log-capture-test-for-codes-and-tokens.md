# 0063 — No log-capture test proved that codes and tokens stay out of the logs

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / email verification and reset
- **Related issue / spec:** `.scratch/email-verification-and-reset/spec.md`
- **Related commits:**
  - Introduced by: `c9785df` feat(user): clean up expired Verification codes and Reset tokens daily (the last commit of the feature)
  - Fixed by: the commit that carries this entry, `fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP`
- **Related branch / PR:** fix/email-verification-review

## What occurred
The spec asks twice for a log-capture test (story 37 and the Observability requirement). None of the feature's tests captured output. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
spec.md P1 row: A log capture holds no code or token.
spec.md NFR: Observability ... Log capture test.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only: `grep -rn CapturedOutput src/test` found only address and media tests.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The ticket test lists did not carry the spec's log-capture requirement, so it was never written.

## Risks it brings
Low on its own, but it hid error 0062: the address leak through the cause chain went unnoticed.

## How we solved it
Added `VerificationAndResetLoggingIT`: register, a wrong and a right code, a Reset request and submit, then a failing send. It asserts the captured output holds neither the code, the token nor the address. `RecordingMailSender` now fails the way a real server rejecting a recipient does, by naming the address.

## Code before
```java
// no test
```

## Code after
```java
// file: user/internal/web/buyer/VerificationAndResetLoggingIT.java
assertThat(output.getAll()).doesNotContain(code, token, email);
```

## Prevention / lessons
Every non-functional requirement row in a spec maps to a named test in some ticket.

## Verification
Shown to fail against the old sender (see 0062); `./mvnw verify` green on `fix/email-verification-review`.
