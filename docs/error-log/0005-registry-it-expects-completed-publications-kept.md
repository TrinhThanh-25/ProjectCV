# 0005 — Event registry test still expected completed publications to be kept

- **Date/time found:** 2026-11-30 23:51 (+07:00)
- **Date/time resolved:** 2026-12-01 00:05 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / event publication registry
- **Related issue / spec:** `.scratch/email-verification-and-reset/spec.md`, [ADR-0026](../adr/0026-email-secrets-travel-in-events.md)
- **Related commits:**
  - Introduced by: `1b098a9` docs(user): add email verification, reset and Google sign-in specs. That commit is on the old `wip/linux-handoff` branch; on `feat/accounts-and-auth` it is `feat(platform): delete completed event publications`.
  - Fixed by: `62aedbd` fix(platform): expect completed event publications to be deleted
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
`./mvnw verify` on the reordered branch failed in one integration test. The old `wip/linux-handoff` head had the same failure. Nobody saw it because the change came in a `docs(user)` commit, and `verify` was not run after it. The code review had already flagged that commit for changing runtime behaviour with no test.

```text
[ERROR] PlatformSchemaIT.eventPublicationRegistryWorks:124 » ConditionTimeout
org.awaitility.core.ConditionTimeoutException:
Expecting actual:
  0
to be greater than:
  0
 within 10 seconds.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw verify` gave 186 unit tests green and 89 integration tests with 1 error, in `PlatformSchemaIT.eventPublicationRegistryWorks`.
- **Stack trace:** `ConditionFactory.untilAsserted` → `PlatformSchemaIT.java:124`, caused by `AssertionError` at `PlatformSchemaIT.java:128`.
- **Database state:** `select count(*) from platform.event_publication where completion_date is not null` returned `0`, because the completed row had been deleted.
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
- **Trigger:** `spring.modulith.events.completion-mode: delete` was added to `application.yml` (ADR-0026), so the registry deletes a publication once its listener completes.
- **Underlying cause:** `PlatformSchemaIT` showed that the registry worked by waiting for a row with `completion_date is not null`. That is exactly the row the new mode deletes. The behaviour change and the test that encodes the old behaviour were never run together, because a commit labelled as docs changed runtime configuration.

## Risks it brings
- The full gate was red at the branch head, so CI on a PR would fail.
- While red, it hides any other failure in that test class.
- If someone "fixed" it by dropping the setting, Verification codes and reset tokens would stay in plaintext in `event_publication` (ADR-0026).

## How we solved it
- The test now checks the new contract, at the same strength as before:
  - While the listener runs, it records how many incomplete publications of its event the registry holds. The test expects 1, which proves the event was recorded.
  - Once the listener is done, no row for the event remains, which proves it was deleted on completion.
- Checked both ways: with `completion-mode: delete` removed, the new test fails; with it in place, it passes.
- You chose this over two alternatives:
  - Moving the setting to the email feature.
  - Leaving the test red.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/platform/internal/config/PlatformSchemaIT.java
Integer completed = jdbc.queryForObject(
        "select count(*) from platform.event_publication where completion_date is not null", Integer.class);
assertThat(completed).isPositive();
```

## Code after
```java
// file: src/test/java/com/trinhthanh/marketplace/platform/internal/config/PlatformSchemaIT.java
// in the listener, while it runs:
INCOMPLETE_WHILE_RUNNING.set(Objects.requireNonNull(jdbc.queryForObject(
        "select count(*) from platform.event_publication"
                + " where completion_date is null and serialized_event like ?",
        Integer.class,
        "%\"" + event.id() + "\"%")));
// in the test:
assertThat(Listening.INCOMPLETE_WHILE_RUNNING.get()).isEqualTo(1);
Integer remaining = jdbc.queryForObject(
        "select count(*) from platform.event_publication where serialized_event like ?",
        Integer.class,
        "%\"ping-1\"%");
assertThat(remaining).isZero();
```

## Prevention / lessons
- A commit that touches `src/` or `application*.yml` is not a `docs` commit, and it runs `./mvnw verify` like any other change. The commit type already says this (git.md, Conventional Commits). This entry is the reminder.
- A configuration change that alters runtime behaviour ships with the test that shows the new behaviour.

## Verification
- Before: `./mvnw verify` failed with the error above.
- After: `./mvnw -Dit.test=PlatformSchemaIT verify` passes 5 tests. With the setting removed, `eventPublicationRegistryWorks` fails, so the test depends on deletion.
- `./mvnw verify` on the branch head: green (186 unit tests, 89 integration tests).
