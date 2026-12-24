# 20261224-0925 — Concurrent first snapshots of one Product or Shop fail on the unique slug

- **Date/time found:** 2026-12-24 09:20 (+07:00)
- **Date/time resolved:** 2026-12-24 09:25 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** storefront / Product and Shop projections
- **Related issue / spec:** none (found running `./mvnw verify` on `feat/wishlist-and-follows`)
- **Related commits:**
  - Introduced by: `1912399` feat(storefront): project Products and Shops and serve the Product page
  - Fixed by: `4cd1853` fix(storefront): serialise projection upserts and await each Stock delivery in test
- **Related branch / PR:** `feat/wishlist-and-follows`

## What occurred
`ProductProjectionRaceIT.highestVersionWins` failed intermittently (about 1 run in 3 in a loop of its own): `Snapshots.awaitHandled` timed out because one `event_publication` row never completed. The listener `ProductProjectionService.on` threw `DuplicateKeyException` on `uk_storefront_products_slug`. `ShopProjectionRaceIT` failed the same way earlier in the branch's history. Reproduce: run `./mvnw -Dit.test=ProductProjectionRaceIT verify` several times.

```text
org.springframework.dao.DuplicateKeyException: PreparedStatementCallback; SQL [INSERT INTO storefront_products ... ON CONFLICT (id) DO UPDATE ... WHERE storefront_products.version < EXCLUDED.version]; ERROR: duplicate key value violates unique constraint "uk_storefront_products_slug"
  Detail: Key (slug)=(slug-cd587f98-2181-47ae-b7c0-5c695ddfdfbb) already exists.
org.awaitility.core.ConditionTimeoutException: ... expected: 0 but was: 1 within 10 seconds.
```

## Evidence
- **Logs:** `SimpleAsyncUncaughtExceptionHandler` on `task-9`, 2026-12-23T19:05:23Z, `ProductProjectionService.on(ProductChangedEvent)`.
- **Failing test or command:** `ProductProjectionRaceIT.highestVersionWins:49` in `./mvnw verify`.
- **Stack trace:** `ProductProjectionRepository.upsert(ProductProjectionRepository.java:67)`.
- **Database state:** n/a (rolled back).
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
Trigger: eight snapshots of the same new Product (same ID, same slug) are handled by concurrent listener threads. Underlying cause: `ON CONFLICT (id)` arbitrates only the `id` key. When two transactions insert the same new row at once, the second can meet the first's uncommitted row on the `slug` unique index instead, and Postgres raises a duplicate key instead of taking the update path. The listener fails, so the event stays incomplete (it is redelivered only on restart).

## Risks it brings
A Product or Shop snapshot is not applied until a restart redelivers it, so the storefront can show stale data. Likelihood: low in production (two first snapshots of one row must be handled at the same moment), but real; impact: stale or missing Product page until redelivery.

## How we solved it
`upsert` in `ProductProjectionRepository` and `ShopProjectionRepository` first takes `pg_advisory_xact_lock(hashtextextended(id, 0))`, so snapshots of one row are handled one after another and each is then decided by the existing `version <` check. Rejected: catching `DuplicateKeyException` and retrying (it aborts the transaction, and a transactional method must not swallow exceptions, transactions.md). The guard is `ProductProjectionRaceIT` and `ShopProjectionRaceIT`: 8 loop runs green after the fix.

## Code before
```java
// file: storefront/internal/repository/ProductProjectionRepository.java
public boolean upsert(ProductChangedEvent event, Instant now) {
    List<Money> prices = ...
    return jdbc.sql("INSERT INTO storefront_products ... ON CONFLICT (id) DO UPDATE ...").update() == 1;
```

## Code after
```java
// file: storefront/internal/repository/ProductProjectionRepository.java
public boolean upsert(ProductChangedEvent event, Instant now) {
    lockForUpsert(event.productId());
    ...
private void lockForUpsert(UUID id) {
    jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))").param(id.toString()).query().rowSet();
}
```

## Prevention / lessons
An upsert on a table with a second unique key needs its writers serialised: `ON CONFLICT` covers one key only. Same lock added to the Shop projection, which has the same shape.

## Verification
`./mvnw -Dit.test='ProductProjectionRaceIT,ShopProjectionRaceIT,StockProjectionOrderingIT' verify` run 8 times, all green with no `DuplicateKeyException` in the output; full `./mvnw verify` below.
