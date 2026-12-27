# 0065 — VerificationCodeService.request called its own @Transactional issue method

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
`request()` called `issue(userId)` on `this`. The call skipped the proxy, so `issue`'s annotation did nothing there. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
transactions.md: A class never calls its own @Transactional method.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only; it worked because both methods use the default propagation.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
`issue` was public for `AccountService` and reused internally.

## Risks it brings
Low today; a change to `issue`'s propagation would silently not apply on this path. 0020 was the same mistake.

## How we solved it
Both paths now call a private `storeAndPublish`. The public entry for register became `send(userId, email)`, which also publishes the event, so the event is built in one place instead of two.

## Code before
```java
// file: user/internal/service/VerificationCodeService.java
IssuedCode code = issue(userId);
events.publishEvent(new EmailVerificationRequestedEvent(userId, user.getEmail(), code.code(), code.expiresAt()));
```

## Code after
```java
// file: user/internal/service/VerificationCodeService.java
return storeAndPublish(userId, user.getEmail());
```

## Prevention / lessons
Review checks every `this.`-style call to a method carrying `@Transactional`.

## Verification
`./mvnw -Dit.test=EmailVerificationIT,RegisterAndLoginIT verify` green; `./mvnw verify` green on `fix/email-verification-review`.
