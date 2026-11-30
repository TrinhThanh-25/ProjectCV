# 0008 — NullAway rejects nullable Spring results in two new tests

- **Date/time found:** 2026-11-30 23:42 (+07:00), and again at 23:57
- **Date/time resolved:** 2026-11-30 23:58 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user and platform / tests (compile step)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/08-auth-rate-limits.md`; ADR-0026
- **Related commits:**
  - Introduced by: never committed. Both were caught by the local compile before commit.
  - Fixed by: `8e30aed` refactor(user): tidy the auth services after review (`AuthRateLimitTest`); `62aedbd` fix(platform): expect completed event publications to be deleted (`PlatformSchemaIT`)
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
The test compile failed twice while writing new tests. Each time, a Spring method annotated `@Nullable` was used where a non-null value was required.

```text
[ERROR] .../user/internal/service/AuthRateLimitTest.java:[21,9] [NullAway] returning @Nullable expression
        from method with @NonNull return type
[ERROR] .../platform/internal/config/PlatformSchemaIT.java:[57,65] [NullAway] passing @Nullable parameter
        'jdbc.queryForObject("select count(*) from platform.event_publication" ...' where @NonNull is required
```

## Evidence
- **Logs:** see above.
- **Failing test or command:**
  - `./mvnw -Dit.test=LoginAttemptServiceIT -Dtest=AuthRateLimitTest,DomainExceptionTest -Djacoco.skip=true verify` stopped at `default-testCompile`.
  - `./mvnw -q -Djacoco.skip=true test-compile` stopped the same way after the `PlatformSchemaIT` rewrite.
- **Stack trace:** n/a (compile error)
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
- **Trigger:** two Spring results are annotated `@Nullable`:
  - `YamlPropertiesFactoryBean.getObject()`
  - `JdbcTemplate.queryForObject(...)`
- **Underlying cause:** the test code relied on the AssertJ habit (`assertThat(x).isNotNull()`) and on an `AtomicReference<Integer>`. NullAway can't see that an assertion narrows the type, and it treats a non-`@Nullable` type argument as non-null. code-quality.md applies NullAway to test code too, so tests must make null-handling explicit just like production code.

## Risks it brings
- None at runtime: the compiler stopped it.
- The pull is to silence NullAway with `@SuppressWarnings` or a wide `@Nullable`, which would hide real null bugs in tests.

## How we solved it
- `AuthRateLimitTest`: `Objects.requireNonNull(yaml.getObject(), "application.yml did not load")`, which fails loudly if the file is missing.
- `PlatformSchemaIT`: an `AtomicInteger` (starting at -1, meaning the listener never ran) holding `Objects.requireNonNull(jdbc.queryForObject(...))`.
- No suppressions were added.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/service/AuthRateLimitTest.java
Properties properties = yaml.getObject();
assertThat(properties).isNotNull();
return properties;
// file: src/test/java/com/trinhthanh/marketplace/platform/internal/config/PlatformSchemaIT.java
static final AtomicReference<Integer> INCOMPLETE_WHILE_RUNNING = new AtomicReference<>();
INCOMPLETE_WHILE_RUNNING.set(jdbc.queryForObject(/* … */));
```

## Code after
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/service/AuthRateLimitTest.java
return Objects.requireNonNull(yaml.getObject(), "application.yml did not load");
// file: src/test/java/com/trinhthanh/marketplace/platform/internal/config/PlatformSchemaIT.java
static final AtomicInteger INCOMPLETE_WHILE_RUNNING = new AtomicInteger(-1);
INCOMPLETE_WHILE_RUNNING.set(Objects.requireNonNull(jdbc.queryForObject(/* … */)));
```

## Prevention / lessons
- In tests, unwrap a Spring `@Nullable` result with `Objects.requireNonNull(value, "why it must exist")`, not an AssertJ `isNotNull()`.
- Prefer primitive atomics (`AtomicInteger`) over `AtomicReference<Integer>` for counters a listener fills in.

## Verification
- `./mvnw -Dtest=AuthRateLimitTest test`: 5 tests pass.
- `./mvnw -Dit.test=PlatformSchemaIT verify`: 5 tests pass.
- `./mvnw verify` on the branch head passes: 186 unit tests and 89 integration tests.
