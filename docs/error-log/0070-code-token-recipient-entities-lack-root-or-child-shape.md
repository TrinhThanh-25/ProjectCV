# 0070 — Verification code, Reset link and Recipient have their own repositories but no aggregate-root columns

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** n/a (open)
- **Status:** open
- **Severity:** low
- **Module / feature:** user, notification / persistence
- **Related issue / spec:** `.scratch/email-verification-and-reset/spec.md`
- **Related commits:**
  - Introduced by: `e047bcb`, `f2e1bfc`, `8dec544`
  - Fixed by: n/a (open)
- **Related branch / PR:** fix/email-verification-review

## What occurred
`EmailVerificationCode`, `PasswordResetToken` and `Recipient` each have a repository, which makes them aggregate roots, but they carry no `version`, `created_by` or `updated_by`. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
persistence.md: Aggregate roots carry created_at, updated_at, created_by, updated_by and version. One Spring Data repository per aggregate root. Child entities are reached through their root.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
They are written by atomic native statements and look like child rows of a User, but were given their own repositories for those statements.

## Risks it brings
Low: optimistic locking and audit columns are missing if they are roots; the repository rule is broken if they are children.

## How we solved it
Not fixed yet. Options: (a) treat them as roots and add the columns through an expand migration; (b) record in an ADR that single-row, atomically-updated security records are exempt. The choice belongs to the user.

## Code before
```java
// file: user/internal/entity/EmailVerificationCode.java
// no version, created_by, updated_by
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
A ticket that adds a repository states whether the entity is a root.

## Verification
Pending the fix.
