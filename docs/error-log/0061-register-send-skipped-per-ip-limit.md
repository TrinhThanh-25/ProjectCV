# 0061 — The Verification code sent at register did not count toward the per-IP send limit

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / email verification
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/03-verification-code-rules.md`
- **Related commits:**
  - Introduced by: `302698f` feat(user): ask for a new Verification code, with send limits
  - Fixed by: the commit that carries this entry, `fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`AccountService.register` checked only the per-User send limits, so the code sent at register never used the client address's 20/hour send allowance. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
security.md, Abuse protection: send Verification code (including the one sent at register) | 20 / hour | 1 / minute and 5 / hour per User
VerificationSendRateLimitIT.registerCountsPerIp: Status expected:<429> but was:<201>
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** New `VerificationSendRateLimitIT.registerCountsPerIp` failed with `Status expected:<429> but was:<201>` before the fix.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
Ticket 03 only listed the per-User part, so the per-IP clause of security.md and the spec was missed.

## Risks it brings
Low: the register endpoint's own 5/hour per-IP limit is stricter, so the gap was masked; but the send limit as written was not enforced.

## How we solved it
`AuthService.register` calls `VerificationSendLimits.checkIp` right after the register limit, before the account exists, so a refused register creates nothing. The test class now registers each User from its own address so its existing tests keep their meaning.

## Code before
```java
// file: user/internal/service/AuthService.java
rateLimits.check(AuthRateLimit.REGISTER_IP.configName(), clientIp);
String hash = passwordEncoder.encode(password);
```

## Code after
```java
// file: user/internal/service/AuthService.java
rateLimits.check(AuthRateLimit.REGISTER_IP.configName(), clientIp);
sendLimits.checkIp(clientIp);
String hash = passwordEncoder.encode(password);
```

## Prevention / lessons
Ticket acceptance criteria copy every column of a rate-limit row from security.md, per IP and per account.

## Verification
`./mvnw -Dit.test=VerificationSendRateLimitIT verify` red before, green after; `./mvnw verify` green on `fix/email-verification-review`.
