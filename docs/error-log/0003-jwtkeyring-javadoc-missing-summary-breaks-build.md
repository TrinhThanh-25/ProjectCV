# 0003 — JwtKeyRing Javadoc without a summary line fails the clean build

- **Date/time found:** 2026-11-30 20:34 (+07:00)
- **Date/time resolved:** 2026-11-30 (same session)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / auth plumbing (`JwtKeyRing`)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/01-platform-auth-plumbing.md`
- **Related commits:**
  - Introduced by: `b5322e5` feat(user): add accounts and auth
  - Fixed by: `5f497c7` fix(platform): add summary line to JwtKeyRing Javadoc
- **Related branch / PR:** `feat/accounts-and-auth` (no PR yet)

## What occurred
`./mvnw verify` failed at `compile` with `warnings found and -Werror specified`. It was noticed when `target/` had been cleaned, forcing a full recompile. Earlier runs had compiled incrementally, so the warning was hidden. A clean checkout would have failed the same way. Reproduce with `./mvnw clean compile`.

```text
[WARNING] .../platform/internal/security/JwtKeyRing.java:[47,8] [MissingSummary] A summary line is required on public/protected Javadocs.
[ERROR] warnings found and -Werror specified
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.16.0:compile (default-compile) on project marketplace: Compilation failure
```

## Evidence
- **Logs:** `target/verify5.log`, lines 23 to 42.
- **Failing command:** `./mvnw verify` (output above).
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
[WARNING] COMPILATION WARNING :
[WARNING] .../JwtKeyRing.java:[47,8] [MissingSummary] A summary line is required on public/protected Javadocs.
[INFO] 1 warning
[ERROR] warnings found and -Werror specified
```

## Root cause
Trigger: a full recompile. Underlying cause: the Javadoc on `JwtKeyRing.create` began with `@param` tags and no summary sentence, which the Error Prone `MissingSummary` check reports, and the build treats warnings as errors. Incremental builds had skipped the file, so the warning went unseen after commit `b5322e5`.

## Risks it brings
A clean build, CI, or a fresh clone fails at compile, which blocks every merge. Likelihood was certain on any clean build. No data or security impact.

## How we solved it
Added a one-line summary sentence above the `@param` tags. `./mvnw -q -DskipTests compile` then ran with no warnings.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/platform/internal/security/JwtKeyRing.java
    /**
     * @param publicKeys kid to X.509 PEM, inline or a resource location
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/platform/internal/security/JwtKeyRing.java
    /**
     * Builds the key ring from the configured public and private keys.
     *
     * @param publicKeys kid to X.509 PEM, inline or a resource location
```

## Prevention / lessons
Run `./mvnw clean verify` (or let CI do it) before reporting a ticket done, so incremental compilation cannot hide analyser warnings.

## Verification
`./mvnw -q -DskipTests compile` produced no warnings or errors. Full `./mvnw verify` still blocked by error 0002.
