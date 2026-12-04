# 0064 — The code and token cleanup batches had @Transactional on repository methods

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / cleanup of codes and tokens
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/06-code-and-token-cleanup.md`
- **Related commits:**
  - Introduced by: `c9785df` feat(user): clean up expired Verification codes and Reset tokens daily
  - Fixed by: the commit that carries this entry, `fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`EmailVerificationCodeRepository.deleteExpiredBatch` and `PasswordResetTokenRepository.deleteExpiredBatch` were annotated `@Transactional`. Media made the same mistake (0036). Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
transactions.md, Boundaries: Never on controllers, repositories
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only; `./mvnw verify` was green with the violation.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The job needs one transaction per batch, and the repository method was the nearest place to put it.

## Risks it brings
Low: behaviour was right; the boundary rule was broken and invites more repository-level transactions.

## How we solved it
Each service got a `@Transactional deleteExpiredBatch` that calls its repository; `SessionCleanupService` calls those services, and the repositories lost the annotation. The session batch loop now uses the same `deleteInBatches` helper. `SessionCleanupIT` still covers it.

## Code before
```java
// file: user/internal/repository/EmailVerificationCodeRepository.java
@Transactional
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query(value = "delete from identity.email_verification_code ...", nativeQuery = true)
int deleteExpiredBatch(Instant cutoff, int batchSize);
```

## Code after
```java
// file: user/internal/service/VerificationCodeService.java
@Transactional
public int deleteExpiredBatch(Instant cutoff, int batchSize) {
    return codes.deleteExpiredBatch(cutoff, batchSize);
}
```

## Prevention / lessons
Same as 0036: a repeated finding; an ArchUnit rule banning `@Transactional` in `..repository..` would catch both.

## Verification
`./mvnw -Dit.test=SessionCleanupIT verify` green; `./mvnw verify` green on `fix/email-verification-review`.
