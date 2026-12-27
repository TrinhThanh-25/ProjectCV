# 0020 — The Admin bootstrap failed at startup: no transaction on the listener's own call

- **Date/time found:** 2026-12-01 09:30 (+07:00)
- **Date/time resolved:** 2026-12-01 09:32 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / Admin bootstrap
- **Related issue / spec:** `.scratch/admin-user-management/issues/02-admins-from-configuration.md`
- **Related commits:**
  - Introduced by: none (found before the first commit of ticket 02)
  - Fixed by: the commit that adds `AdminBootstrapService`
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The first run of `AdminBootstrapServiceIT` failed in all 7 tests: the Spring context did not start. The `ApplicationReadyEvent` listener `grantAtStartup()` called `grantAll()` on `this`, so the `@Transactional` on `grantAll()` was never applied, and the `@Modifying` query (which flushes first) ran without a transaction.

```text
Caused by: jakarta.persistence.TransactionRequiredException: No EntityManager with actual transaction available for current thread - cannot reliably process 'flush' call
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=AdminBootstrapServiceIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false verify`: `Tests run: 7, Failures: 0, Errors: 7`.
- **Stack trace:** `InvalidDataAccessApiUsageException` from `UserRepository.grantAdminToVerified`, called from `AdminBootstrapService.grantAll`, called from `grantAtStartup`.
- **Database state:** n/a
- **Request / response:** n/a

## Root cause
Spring applies `@Transactional` through a proxy. A call from one method of a bean to another method of the same bean does not pass through the proxy, so the annotation on the callee is ignored. The listener had no annotation of its own.

## Risks it brings
The application would not start at all whenever the list was non-empty and any User matched, so a configuration change could take the whole service down at deploy time. Likelihood was certain; impact was high but caught by the first test run.

## How we solved it
The listener and `grantAll()` are each `@Transactional` entry points that call a private, unannotated helper, so no `@Transactional` method is called on `this` (transactions.md#boundaries).

## Code before
```java
@EventListener(ApplicationReadyEvent.class)
public void grantAtStartup() {
    grantAll();
}
```

## Code after
```java
@EventListener(ApplicationReadyEvent.class)
@Transactional // here and not only on grantAll: the call below is on this, so it never meets the proxy
public void grantAtStartup() {
    grantListed(); // private, not transactional: the entry point is
}
```

## Prevention / lessons
Any `@EventListener` that does a write needs its own `@Transactional`; the context-start test caught it, and `AdminBootstrapServiceIT` calls `grantAtStartup()` directly through the proxy.

## Verification
`./mvnw -Dit.test=AdminBootstrapServiceIT ... verify`: 7 tests green. `./mvnw verify`: green (207 unit, 185 integration).
