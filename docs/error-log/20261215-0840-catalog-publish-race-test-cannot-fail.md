# PublishRaceIT first-publication assertion passes without the guard

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock ticket 04
- **Found by:** code-review Spec axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`PublishRaceIT.firstPublicationIsSetOnce` (line 70) asserts `select count(distinct first_published_at) from products where first_published_at is not null` equals 1. The test `Clock` is fixed, so every racer stamps the same instant, and the count is 1 with or without the `first_published_at IS NULL` guard. The query also covers every Product, not `where id = ?`. The test cannot fail for the defect it names, so it does not prove the ticket's "set once" requirement (testing.md, test integrity).

## Root cause
A race on a timestamp was asserted through the timestamp's value, which a fixed clock makes identical across racers.

## Fix
The race could never reach the guard: `publish` returns early when the Product is already `ACTIVE`, so after the first racer the rest stamp nothing, guard or not. `firstPublicationIsSetOnce` now publishes, hides, advances the clock one minute, then races 5 re-publishes, and asserts every response and the stored row hold `TestInfrastructure.NOW`. With the `IS NULL` guard removed from `stampFirstPublication` the test failed, and with it restored the test passed. The spec's NFR row names the re-publish case.

## Lesson
Before trusting a race test, ask whether it would fail with the guard removed. Under a fixed clock, never use a timestamp's value to detect a second write.
