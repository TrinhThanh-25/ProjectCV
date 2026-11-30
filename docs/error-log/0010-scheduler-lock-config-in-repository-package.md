# 0010 — Scheduler lock `@Configuration` placed in `internal.repository`

- **Date/time found:** 2026-11-30 23:05 (+07:00)
- **Date/time resolved:** 2026-11-30 23:49 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform / scheduled jobs (ShedLock)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/09-session-cleanup-job.md`
- **Related commits:**
  - Introduced by: `b5322e5` feat(user): add accounts and auth
  - Fixed by: `67d72ae` refactor(platform): move the scheduler lock configuration to config
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
Found by the Standards axis of the code review. `SchedulerLockConfiguration` sat in `platform/internal/repository`. It is a `@Configuration` class carrying `@EnableScheduling` and `@EnableSchedulerLock`. architecture.md#module-structure puts configuration in `internal.config`. Its Javadoc justified the placement by rule 17 ("only `internal.repository` may use `DataSource`/`JdbcTemplate`"). But rule 18 says any exception to rules 17 and 18 needs your approval and an ADR, and there was neither.

```text
platform/internal/repository/SchedulerLockConfiguration.java
  @Configuration @EnableScheduling @EnableSchedulerLock
  @Bean LockProvider lockProvider(DataSource dataSource) { … new JdbcTemplate(dataSource) … }
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** none. ArchUnit passed, because rule 17 only checks *where* low-level DB APIs are used, and the class was where rule 17 allows them.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
- **Trigger:** the lock provider needs the `DataSource`.
- **Underlying cause:** two rules pulled in different directions, and the class satisfied the automated one (rule 17) by breaking the one that is only checked in review (the layer table). The real conflict was mixing two jobs in one class: switching scheduling on (config) and touching the database (repository). Moving the whole class to `config` would just have broken rule 17 instead.

## Risks it brings
- Low: it runs correctly.
- Precedent: other modules copying the pattern would put configuration in repository packages. And an unrecorded exception to rule 17/18 weakens the "exceptions need an ADR" rule.

## How we solved it
Split by job:
- `platform/internal/config/SchedulerLockConfiguration` has only `@EnableScheduling` and `@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")`, with no beans and no DB types.
- `platform/internal/repository/PostgresLockProvider` is a `@Component` implementing `LockProvider`. It wraps `JdbcTemplateLockProvider` on `platform.shedlock` with `usingDbTime()`. It is the only class that touches the `DataSource`, as rule 17 requires.

Behaviour is unchanged. ShedLock finds the one `LockProvider` bean, and `SessionCleanupIT` and `PlatformSchemaIT` still pass.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/platform/internal/repository/SchedulerLockConfiguration.java
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
class SchedulerLockConfiguration {
    @Bean
    LockProvider lockProvider(DataSource dataSource) { /* JdbcTemplateLockProvider on platform.shedlock */ }
}
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/platform/internal/config/SchedulerLockConfiguration.java
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
class SchedulerLockConfiguration {}

// file: src/main/java/com/trinhthanh/marketplace/platform/internal/repository/PostgresLockProvider.java
@Component
class PostgresLockProvider implements LockProvider {
    PostgresLockProvider(DataSource dataSource) { /* JdbcTemplateLockProvider on platform.shedlock, usingDbTime() */ }
    public Optional<SimpleLock> lock(LockConfiguration c) { return delegate.lock(c); }
}
```

## Prevention / lessons
- When two placement rules seem to conflict, split the class by job before asking for an exception.
- Option to consider: an ArchUnit rule that `@Configuration` classes live in `..internal.config..`. That turns this review-only rule into an automated one and needs a decision.

## Verification
- `./mvnw test` (architecture rules included): 186 tests pass.
- `./mvnw verify` on the branch head passes: 186 unit tests and 89 integration tests, including `SessionCleanupIT` and `PlatformSchemaIT`.
