# 0019 — The platform Flyway history gained a "<< Flyway Baseline >>" row once media had a migration

- **Date/time found:** 2026-12-01 10:05 (+07:00)
- **Date/time resolved:** 2026-12-01 10:10 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform / Flyway, found with media / request an upload slot
- **Related issue / spec:** `.scratch/media-upload/issues/02-request-an-upload-slot.md`
- **Related commits:**
  - Introduced by: the commit of media-upload issue 02 (the first `media` migration)
  - Fixed by: the same commit
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`./mvnw verify` failed `PlatformSchemaIT.migrationsAreApplied`. The platform history held an extra first row.

```text
Expecting actual:
  ["<< Flyway Baseline >>", "create event publication", "create shedlock"]
to contain exactly (and in same order):
  ["create event publication", "create shedlock"]
```

## Evidence
- **Failing test or command:** `./mvnw verify`, failsafe: `PlatformSchemaIT.migrationsAreApplied`, 195 run, 1 failure.

## Root cause
Modulith migrates each module on the default schema with its own history table in `public`. `media` depends only on `shared`, like `platform`, and migrates first. Its history table makes `public` non-empty, so Flyway baselines the platform history at version 1 before the platform migrations (versions 2026.x) run. Until now `platform` was always first, because every other module with a migration depends on it.

## Risks it brings
None for data: the baseline version 1 skips no migration. The row only changes what the history lists, and the order of module migrations is by dependency, not guaranteed.

## How we solved it
`PlatformSchemaIT.migrationsAreApplied` ignores the baseline marker, since it is not a migration. The test still asserts both platform migrations, in order, as applied and successful. No other test or migration changed. Forcing platform first would have made `media` depend on `platform`, which the spec and architecture.md rule out.

## Code before
```java
"select description from public.flyway_schema_history_platform where success order by installed_rank"
```

## Code after
```java
"select description from public.flyway_schema_history_platform"
        + " where success and description <> '<< Flyway Baseline >>' order by installed_rank"
```

## Prevention / lessons
A module's history table in `public` can precede another module's. Do not assert the exact rows of a module history.

## Verification
`./mvnw verify` green (see the commit).
