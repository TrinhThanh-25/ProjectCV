# 0072 — The movable test clock commit used the platform scope for test-support code

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** n/a (open)
- **Status:** open
- **Severity:** low
- **Module / feature:** repository / git history
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/01-movable-test-clock.md`
- **Related commits:**
  - Introduced by: `d286d1e` test(platform): add a movable test clock and Awaitility
  - Fixed by: n/a (open)
- **Related branch / PR:** fix/email-verification-review

## What occurred
`d286d1e` touches only `src/test/.../testsupport` and `pom.xml`, not the `platform` module. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
git.md, Scope: Leave it out when it belongs to none (build, CI, tooling, repository docs). (ADR-0023)
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
Shared test support was filed under the module that owns the clock in main code.

## Risks it brings
Low: the changelog files the entry under `platform`.

## How we solved it
Cannot be fixed in place: the commit is on `main` through PR #7, and main forbids force-push. Left open as a record; future test-support commits use `test:` with no scope.

## Code before
```java
test(platform): add a movable test clock and Awaitility
```

## Code after
```java
test: add a movable test clock and Awaitility
```

## Prevention / lessons
Commit scope is checked against the files touched before committing.

## Verification
n/a; history is not rewritten.
