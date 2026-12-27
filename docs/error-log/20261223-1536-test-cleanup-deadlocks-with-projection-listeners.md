# Test cleanup deadlocked with the storefront listeners' writes

- **Date/time found:** 2026-12-23 15:36 (+07:00)
- **Date/time resolved:** 2026-12-23 15:50 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** storefront / storefront-browse ticket 02 (test infrastructure)
- **Related issue / spec:** `.scratch/storefront-browse/issues/02-projection-and-product-page.md`
- **Related commits:**
  - Introduced by: uncommitted (ticket 02 branch `feat/storefront-product-page`)
  - Fixed by: uncommitted (same branch)
- **Related branch / PR:** `feat/storefront-product-page`

## What occurred
In the first full `./mvnw verify` with the storefront listeners, `VariantLimitRaceIT.oneWinnerPerCombination` and `ProductVariantIT.repeatedCombinationIs409` errored in `DatabaseCleanupListener.beforeTestMethod`, before their own code ran.

```text
PessimisticLockingFailureException: StatementCallback; SQL [truncate table public.stocks, public.storefront_shops, ...
Caused by: org.postgresql.util.PSQLException: ERROR: deadlock detected
  Detail: Process 82 waits for AccessExclusiveLock on relation 16925 ...; blocked by process 83.
Process 83 waits for RowExclusiveLock on relation 16402 ...; blocked by process 82.
```

## Evidence
- **Failing test:** the two ITs above, in the full run only; each passes alone.
- **Database state:** n/a (test database, recreated per run).

## Root cause
Catalog and shop writes now publish snapshot events, and `@ApplicationModuleListener` runs them asynchronously after commit. A test ends before its listener has written `storefront_*`. The next test's `truncate ... cascade` then takes AccessExclusive locks in one order while the late listener holds row locks in another, so Postgres reports a deadlock. The trigger is the overlap; the cause is that the cleanup never waited for pending events.

## Risks it brings
Flaky test suite (random failures of unrelated tests), which tempts people to retry or weaken tests. No production impact: production never truncates.

## How we solved it
`DatabaseCleanupListener` waits (at most 5 s, polling `event_publication`) until completed publications are gone before it truncates. Rejected: retrying the truncate (hides real deadlocks), and making each storefront IT wait (the late writer is whichever test ran before).

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/testsupport/DatabaseCleanupListener.java
JdbcTemplate jdbc = testContext.getApplicationContext().getBean(JdbcTemplate.class);
List<String> tables = ...
```

## Code after
```java
// file: src/test/java/com/trinhthanh/marketplace/testsupport/DatabaseCleanupListener.java
// Waits for in-flight event listeners (bounded to 5 s), then truncates.
```

## Prevention / lessons
Any module that adds an asynchronous listener writing its own tables shares this hazard; the cleanup listener now covers it for all of them.

## Verification
See the ticket 02 verification: the full `./mvnw verify` run after the fix.
