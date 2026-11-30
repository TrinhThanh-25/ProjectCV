# 0071 — A Reset request for an unknown email returns early instead of doing comparable work

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** n/a (open)
- **Status:** open
- **Severity:** low
- **Module / feature:** user / password reset
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: `f2e1bfc` feat(user): reset a password with a Reset link
  - Fixed by: n/a (open)
- **Related branch / PR:** fix/email-verification-review

## What occurred
`issueFor` returns before any write for an unknown email, so a known email is measurably slower. The Javadoc accepts that, but the spec does not. 0031 is the same gap for a suspended User. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
spec.md: An unknown email does comparable work and publishes nothing, so known and unknown emails look the same.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only; the body-comparison test passes.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The Javadoc chose to accept the gap without the spec being changed to match.

## Risks it brings
Low: a timing side channel can tell a registered email from an unknown one.

## How we solved it
Not fixed yet. Fix together with 0031. Options: (a) do a comparable write for an unknown or suspended email; (b) change the spec sentence to match the accepted behaviour. The choice belongs to the user.

## Code before
```java
// file: user/internal/service/PasswordResetTokenService.java
if (user.isEmpty()) {
    return;
}
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
As 0031: timing statements in a spec get an explicit decision next to the code.

## Verification
Pending the fix.
