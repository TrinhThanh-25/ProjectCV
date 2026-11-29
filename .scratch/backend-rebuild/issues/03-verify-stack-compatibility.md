# Verify the approved stack works together

Type: research
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

Which current released versions of the approved toolchain work together on Java 25 and Spring Boot 4.x, and what known incompatibilities or required workarounds exist?

Covers: Spring Boot 4.x, Spring Modulith (incl. Event Publication Registry on JDBC/Postgres), Hibernate/JPA, Flyway on PostgreSQL, Error Prone + NullAway + JSpecify with `-Werror`, Lombok + MapStruct annotation processing together, Spotless + Palantir Java Format on Java 25, SpotBugs + FindSecBugs, ArchUnit, ShedLock, Bucket4j, springdoc-openapi (and OpenAPI drift check approach), Testcontainers, JaCoCo, PIT, Micrometer Tracing (OTel), Argon2id via Spring Security, AWS SDK v2 S3.

Context: research subagent dispatched 2026-11-29; findings expected at `docs/research/stack-compatibility.md` on branch `research/stack-compatibility`.

Primary sources only (release notes, compatibility matrices, issue trackers). Output: a findings file on a throwaway `research/stack-compatibility` branch, linked from the answer.

## Answer

Findings: `docs/research/stack-compatibility.md` on branch `research/stack-compatibility` (commit `a1e6dbe`, not pushed, not merged).

- **No hard conflict.** Every approved tool has a release that supports Java 25 and Boot 4.x. Best-aligned set: Boot 4.2.0 + Spring Modulith 2.2.0 + springdoc 3.2.1. Boot 4.1.1 + Modulith 2.1.x + springdoc 3.1.0 is also valid.
- **Need a spike before CI:**
  - FindSecBugs 1.14.0 against SpotBugs 4.10.x (fallback: pin SpotBugs 4.9.8).
  - MapStruct 1.6.3 on JDK 25.
  - PIT with JUnit 6 (open issue; workaround is declaring `junit-platform-launcher` explicitly). PIT runs nightly, so this can't block merges.
- **Bootstrap must handle:**
  - Error Prone `.mvn/jvm.config` exports, with all processors listed in `annotationProcessorPaths`.
  - `-Xlint:all -Werror` also fails on `this-escape`, `dangling-doc-comments` and deprecations (e.g. `TestRestTemplate` in Boot 4.2).
  - Palantir has JDK 25 syntax gaps: avoid long `///` Javadoc and `import module`.
  - BouncyCastle must be added explicitly for Argon2id, plus a custom `DelegatingPasswordEncoder`.
  - Event registry tables come from a Flyway migration.
  - ShedLock's documented `TIMESTAMP` must become `timestamptz` per the standards.
- **Modulith + schema-per-module:**
  - Modulith's per-module Flyway layout matches `persistence.md`, but its docs don't cover combining it with one schema per module.
  - Bug #1962: module ids containing a dot get their migrations skipped. Workaround: explicit module ids.
- **Repository fact:** `.gitignore:117` `/docs/` ignores the whole `docs/` folder, including `docs/standards/` and `docs/adr/`. The source-of-truth docs can't be committed until that rule changes. This is routed to [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md).
