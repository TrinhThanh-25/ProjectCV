# Timestamp architecture

Absolute events use Java `Instant`, PostgreSQL `TIMESTAMPTZ`, and ISO-8601 UTC (`Z`)
in API responses. The initial schema defines these types directly; no historical
conversion migration, timezone acknowledgment or Flyway placeholder is required.

V1 defines the 21 absolute timestamp columns for users, social accounts, shops,
cart items, wishlist, follows, reviews, checkouts, orders, payments, vouchers,
redemptions and shipment events. V3 defines image upload timestamps as TIMESTAMPTZ.
The migration sequence is V1 through V5. Hibernate validates the resulting schema.
No global JDBC timezone override is needed: Instant keeps its UTC semantics, while
local birthday values must not be shifted through an absolute-time calendar setting.

Birthday retains the established `LocalDateTime` / `TIMESTAMP(6)` HTTP and database
contract. Moving it to `LocalDate` / `DATE` requires a separate explicit API decision.
Vietnam time is a presentation or known-source interpretation concern, not a storage type.

## Test and import values

Use explicit `Instant.parse` values in tests. JDBC parameters use OffsetDateTime
when required by the PostgreSQL driver; ORM-facing code uses Instant. Repository
coverage verifies the same instant across offsets/session timezones, while existing
controller/converter tests verify UTC JSON and expiration behavior.

Prepared crawler output now includes an explicit UTC offset. Previously prepared
naive timestamps require checking their producer's timezone policy before reimport;
do not append Z to unverified Vietnam wall-clock values. No crawler files are regenerated
or database contents changed by this source cleanup.

## Existing development databases

The original migration checksum changed and the conversion migration was removed.
Existing Flyway histories are not compatible with this fresh-schema sequence.
Do not use Flyway repair to conceal the history/schema mismatch.

For an existing database, preserve a backup and its matching source revision first.
Prefer a new empty database or a new disposable Compose project/volume, run migrations,
then import data from a verified source using timezone-aware values. Validate counts,
relationships and representative timestamps before switching the backend connection.
Do not delete the existing crawler database, backups or S3 objects automatically.

## Verification of this cleanup

Fresh PostgreSQL Testcontainers initialized all five migrations and Hibernate schema
validation succeeded. Full verification passed 1,185 unit/slice invocations and 422
of 423 integration/API/E2E invocations. That run's single failure was the pre-existing
OrderRepositoryIT.findByCheckoutUserId_shouldSortNewestFirstThenHighestId expectation
for descending IDs, unrelated to timestamp cleanup. UserRepositoryIT passed all eight
invocations, including offset/session-timezone and birthday preservation checks.
Both Compose files passed `docker compose config --quiet`.
Execution log: `target/timestamp-simplification-final.log` (ignored build artifact).

Subsequent source cleanup synchronized the ordering test with id ASC. A clean verify
then passed 1,179 unit/slice and all 423 integration/API/E2E invocations with zero
failures, errors or skips (target/cleanup-verify.log).
