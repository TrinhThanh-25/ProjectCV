# 0016 — Another cached test context exhausted Postgres connections and failed 78 tests

- **Date/time found:** 2026-12-01 08:30 (+07:00)
- **Date/time resolved:** 2026-12-01 08:45 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / test infrastructure (found in user / Password reset)
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: none; the suite was already near the limit, and `PasswordResetRateLimitIT` (a new `@TestPropertySource`, so a new cached context) crossed it
  - Fixed by: the ticket 04 commit (`feat(user): reset a password with a Reset link`)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`./mvnw verify` failed with 10 failures and 68 errors in unrelated ITs (register, addresses, suspension). Each test waited 30 s and then got a 500. The new ITs passed alone.

```text
FATAL: sorry, too many clients already
HikariPool-6 - Connection is not available, request timed out after 30000ms (total=0, active=0, idle=0, waiting=0)
Tests run: 172, Failures: 10, Errors: 68
```

## Evidence
- **Failing command:** `./mvnw verify`; `target/failsafe-reports` of `RegisterAndLoginIT`, `AddressesIT`, `AdminSuspensionIT` and others.
- **Database state:** one shared Postgres container (default `max_connections` 100); every distinct context configuration keeps its own Hikari pool (default 10) alive for the JVM.

## Root cause
Trigger: one more `@TestPropertySource` class, so one more cached context. Cause: contexts are never closed during the run, each pool holds up to 10 connections, and the total reached the server limit.

## Risks it brings
A green run depended on the number of distinct test configurations; any new limit IT could break unrelated tests with a misleading 500.

## How we solved it
Capped the pool in the `test` profile: `spring.datasource.hikari.maximum-pool-size: 4`. No test was changed, skipped or weakened.

## Code before
```yaml
# src/test/resources/application-test.yml: no datasource settings
```

## Code after
```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 4
```

## Prevention / lessons
Keep the test pool small. A burst of 30 s timeouts with `too many clients` means connection exhaustion, not a code bug.

## Verification
`./mvnw verify` green (see the ticket 04 commit).
