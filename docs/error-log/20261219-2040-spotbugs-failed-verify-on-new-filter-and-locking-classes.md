# SpotBugs failed the build on the idempotency filter and two locking classes

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform and identity / build
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `./mvnw verify`: `SERVLET_HEADER` and `UNVALIDATED_REDIRECT` in `IdempotentExecutionFilter`; `UNSAFE_HASH_EQUALS` in `LockedUser`; `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` in `EmailChangeWriter.discard`
- **Fixed by:** uncommitted

## What
`spotbugs:check` failed with four findings. `verify` had never reached SpotBugs before, because an earlier phase failed first (see the entry on `@Idempotent`).

## Root cause
New code was written without running the analyser that `verify` runs last.

## Fix
Two exclusions in `spotbugs-exclude.xml`, each with its reason (the key is parsed as a UUID; the replayed `Location` is the one our own controller wrote). `LockedUser.passwordHashIs` uses `MessageDigest.isEqual`; `EmailChangeWriter.discard` reads each accessor once into a local.

## Lesson
Run `./mvnw verify`, not only the tests, before reporting a change done (CLAUDE.md, feedback loop).
