# 0060 — The 5th wrong Verification code answered INVALID although no attempt remained

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / email verification
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/03-verification-code-rules.md`
- **Related commits:**
  - Introduced by: `e047bcb` feat(user): send a Verification code at register and verify it
  - Fixed by: the commit that carries this entry, `fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`POST /api/v1/me/email-verification` with a 5th wrong code returned 422 `USER_VERIFICATION_CODE_INVALID`. The spec reserves INVALID for a wrong code while attempts remain, so the app would say "try again" for a burned code. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
spec.md: USER_VERIFICATION_CODE_INVALID: the code is wrong and attempts remain.
EmailVerificationIT.fiveWrongAttemptsBurnTheCode (tightened):
java.lang.AssertionError: JSON path "$.code" expected:<USER_VERIFICATION_CODE_EXPIRED> but was:<USER_VERIFICATION_CODE_INVALID>
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `EmailVerificationIT.fiveWrongAttemptsBurnTheCode` asserted INVALID five times, which locked the bug in. Tightened to 4 × INVALID then EXPIRED, it failed as quoted above before the fix.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
`check` counted the guess with `claimAttempt` (attempts 4 → 5) and then answered `WRONG` for any mismatch, without looking at whether that guess was the last one.

## Risks it brings
Low impact, likely: a client offers "try again" after the code is already burned, and the User's next try fails with EXPIRED. No security impact; the attempt cap held.

## How we solved it
A wrong guess now answers `EXPIRED` when the stored attempt count has reached `MAX_ATTEMPTS`. The IT asserts INVALID for guesses 1–4 and EXPIRED for the 5th and for the right code afterwards.

## Code before
```java
// file: user/internal/service/VerificationCodeService.java
if (stored.isEmpty() || !verificationCodes.matches(typed, stored.get().getCodeHash())) {
    return Check.WRONG;
}
```

## Code after
```java
// file: user/internal/service/VerificationCodeService.java
if (stored.isEmpty()) {
    return Check.EXPIRED;
}
if (!verificationCodes.matches(typed, stored.get().getCodeHash())) {
    return stored.get().getAttempts() >= MAX_ATTEMPTS ? Check.EXPIRED : Check.WRONG;
}
```

## Prevention / lessons
Boundary tests assert the error code of the attempt that crosses a limit, not only the attempts on either side of it.

## Verification
`./mvnw -Dit.test=EmailVerificationIT verify` red before, green after; `./mvnw verify` green on `fix/email-verification-review`.
