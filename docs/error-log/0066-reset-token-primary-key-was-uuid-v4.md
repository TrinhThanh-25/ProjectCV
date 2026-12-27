# 0066 — The Reset link row got a UUIDv4 primary key

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:38 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / password reset
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: `f2e1bfc` feat(user): reset a password with a Reset link
  - Fixed by: the commit that carries this entry, `fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP`
- **Related branch / PR:** fix/email-verification-review

## What occurred
`PasswordResetTokenService.issueFor` passed `UUID.randomUUID()` to the native upsert, so the row's key was a UUIDv4. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
persistence.md: Primary keys: UUIDv7, generated in the application
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The upsert is a native statement, so the entity's `@UuidGenerator(VERSION_7)` does not run, and the ID was made by hand with the nearest JDK call.

## Risks it brings
Low: random keys fragment the index and break the time-ordering the standard relies on.

## How we solved it
Added a package-private `UuidV7` (RFC 9562 layout) with `UuidV7Test`, and `PasswordResetIT.tokenIdIsUuidV7` checks the stored row.

## Code before
```java
// file: user/internal/service/PasswordResetTokenService.java
tokens.upsert(UUID.randomUUID(), userId, hash, expiresAt, now);
```

## Code after
```java
// file: user/internal/service/PasswordResetTokenService.java
tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
```

## Prevention / lessons
Native inserts that supply an ID use `UuidV7`; review looks for `randomUUID()` in main code.

## Verification
`./mvnw -Dtest=UuidV7Test test` and `-Dit.test=PasswordResetIT verify` green; `./mvnw verify` green on `fix/email-verification-review`.
