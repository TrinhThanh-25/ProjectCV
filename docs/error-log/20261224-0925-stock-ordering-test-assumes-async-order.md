# 20261224-0925 — `StockProjectionOrderingIT.sameSnapshotTwiceChangesNothing` assumed async listeners run in order

- **Date/time found:** 2026-12-24 09:15 (+07:00)
- **Date/time resolved:** 2026-12-24 09:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** storefront / Stock projection tests
- **Related issue / spec:** none (found running `./mvnw verify` on `feat/wishlist-and-follows`)
- **Related commits:**
  - Introduced by: `ff0a197` feat(storefront): show each Variant's stock on the Product page
  - Fixed by: `4cd1853` fix(storefront): serialise projection upserts and await each Stock delivery in test
- **Related branch / PR:** `feat/wishlist-and-follows`

## What occurred
The test failed intermittently in `./mvnw verify`: the quantity of the second same-version snapshot (99) was kept instead of the first (20).

```text
StockProjectionOrderingIT.sameSnapshotTwiceChangesNothing:64
expected: 20
 but was: 99
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `StockProjectionOrderingIT.sameSnapshotTwiceChangesNothing` in `./mvnw verify` (also failed once on the ticket 01 commit).
- **Stack trace:** assertion at `StockProjectionOrderingIT.java:64`.
- **Database state:** `storefront_stocks.available = 99` for the variant.
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
`StockProjectionService.on` is an `@ApplicationModuleListener`, so it runs asynchronously. The test published both snapshots (same version 2) back to back and only then waited, so the two listeners ran on different threads in either order. `StockProjectionRepository.upsert` is correct: with equal versions the first to commit wins, and which that is was not fixed. The test, not production code, was wrong.

## Risks it brings
A flaky gate hides real failures and trains people to ignore red builds. No production impact.

## How we solved it
The test now publishes the first snapshot and waits until it is handled, then publishes the second, so "the same version delivered twice" is a second delivery as the test name says. The assertion is unchanged, so the test is not weakened.

## Code before
```java
Snapshots.publish(
        publisher, tx, jdbc, new StockChangedEvent(variant, 2, 20), new StockChangedEvent(variant, 2, 99));
```

## Code after
```java
Snapshots.publish(publisher, tx, jdbc, new StockChangedEvent(variant, 2, 20));
Snapshots.publish(publisher, tx, jdbc, new StockChangedEvent(variant, 2, 99));
```

## Prevention / lessons
`Snapshots.publish` with several events does not order their handling; use one call per event when order matters.

## Verification
`StockProjectionOrderingIT` run 8 times, all green; full `./mvnw verify` below.
