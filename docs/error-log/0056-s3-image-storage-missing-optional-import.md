# 0056 — `S3ImageStorage` failed to compile after `read` began returning `Optional`

- **Date/time found:** 2026-12-04 15:28 (+07:00)
- **Date/time resolved:** 2026-12-04 15:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / object storage adapter (fix for error 0044)
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md`
- **Related commits:**
  - Introduced by: the uncommitted fix for 0044 (the `ImageStorage.read` signature changed to `Optional<byte[]>`)
  - Fixed by: committed together with the 0044 fix, `fix(media): a Confirm whose raw upload vanished while it waited answers 200 or 404`
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The first run of the media tests after the 0044 fix stopped at `compile`. The port `ImageStorage` got its `java.util.Optional` import, but the adapter `S3ImageStorage` was edited to return `Optional<byte[]>` without one. It was noticed on the first build after the edit, in the clean worktree.

```text
[ERROR] COMPILATION ERROR :
[ERROR] .../media/internal/integration/S3ImageStorage.java:[55,12] cannot find symbol
[ERROR]   symbol:   class Optional
[ERROR] .../media/internal/integration/S3ImageStorage.java:[57,20] cannot find symbol
[ERROR]   symbol:   variable Optional
[ERROR] .../media/internal/integration/S3ImageStorage.java:[61,20] cannot find symbol
[ERROR]   symbol:   variable Optional
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.16.0:compile (default-compile) on project marketplace: Compilation failure
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test='com.trinhthanh.marketplace.media.**.*IT' -Dtest='com.trinhthanh.marketplace.media.**.*Test' -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true verify`
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
S3ImageStorage.java imports (before): java.time.Duration, java.util.LinkedHashMap, java.util.Map, java.util.OptionalLong, ...
```

## Root cause
The signature change touched two files, but the import was added only to the one edited first. `OptionalLong` was already imported, which made the missing `Optional` easy to overlook. Spotless doesn't add imports.

## Risks it brings
Low. It's caught by the compiler and nothing ships. It cost one build cycle.

## How we solved it
Added `import java.util.Optional;` to `S3ImageStorage` and reran the media tests, which then compiled.

## Code before
```java
// file: media/internal/integration/S3ImageStorage.java
import java.util.Map;
import java.util.OptionalLong;
```

## Code after
```java
// file: media/internal/integration/S3ImageStorage.java
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
```

## Prevention / lessons
When changing a port's signature, edit every implementation in the same step, and compile (`./mvnw -q compile`) before starting the slower integration run.

## Verification
The next run compiled, and all 52 media tests passed. Full `./mvnw verify` in a clean worktree off `HEAD` plus this fix: BUILD SUCCESS, 308 integration tests, 0 failures.
