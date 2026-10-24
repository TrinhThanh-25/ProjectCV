# Convention adoption report

Date: 2026-10-23. Maximum three review/correction rounds completed.

## Changes delivered

- Removed wildcard static imports and normalized import ordering across main/test sources.
  Structural scans found no wildcard imports, var declarations, or entity @Data usages.
- Renamed public collection getters to getProductVariantEntities and
  getSelectedCartItemEntitiesForShop; updated callers and corresponding tests.
- Converted absolute timestamps to Instant throughout entities, DTOs, services, voucher
  queries/utilities, fixtures, and tests. Existing birthday LocalDateTime contract remains.
- The development schema now defines all absolute timestamp columns directly as TIMESTAMPTZ.
  The prior conversion-only migration and its acknowledgment configuration have been removed.
- Marked creation/event-origin timestamps updatable=false to preserve them during ordinary
  ORM updates. Existing service integration coverage now also verifies preserved user joinedAt.
- Fixed cart merge arithmetic to use long before stock validation, avoiding int overflow;
  added a regression scenario verifying rejection leaves both items unchanged.
- Allowed the exact Google GET initiation/callback routes to ignore stale app-token cookies;
  retained token processing elsewhere and added positive/negative resolver scenarios.
- Corrected JDBC integration fixtures to bind UTC OffsetDateTime, updated timestamp JSON and
  parameterized data, and made admin fixtures reuse seeded roles and initialize before persist.
- Added historical migration tests for Vietnam-time conversion, retained birthday values,
  and refusal/rollback with unverified populated data.

## Validation evidence

Baseline: 909 unit/slice invocations passed.

Latest unit/slice run: 916 passed, no failures/errors/skips.
Latest integration reports: 406 passed across 76 classes, no failures/errors/skips,
including repository, service, API, E2E, and migration cases.

Commands used with the configured Maven 3.9.16 and JDK 25:

```text
mvn -B test
mvn -B test-compile failsafe:integration-test failsafe:verify
mvn -B verify
mvn -B test-compile -Dit.test=Admin*ControllerIT failsafe:integration-test failsafe:verify
```

The full verify run packaged target/app.jar and passed unit/slice tests, but initially
failed twenty admin invocations due to fixture initialization. After correction, all 38
invocations of the four affected admin classes passed. The 406 total is the latest aggregate
of reports, not a claim that the earlier full verify command succeeded without correction.
Only ApiAuthFixtures.admin changed after that full run; its callers are those admin classes.

Ignored local logs retain the execution details:
- target/convention-round1-tests.log
- target/convention-round1-compile.log
- target/convention-round1-tests-updated.log
- target/convention-round2-tests.log
- target/convention-round2-integration.log
- target/convention-round3-verify.log
- target/convention-round3-admin-confirmation.log

Integration databases were created by PostgreSQL Testcontainers. No application was started
against local/dev/prod databases, no crawler database was migrated, and no existing LocalStack
service was restarted. No concurrency tests, push, or deployment was performed.
Timestamp cleanup now uses the initial schema directly; see absolute-timestamps.md.

## Remaining gaps and limits

Follow-up on 2026-10-24: the statistics callback gap, address-create/cart-delete status
contracts, and profile/isDefault null semantics listed below were subsequently addressed
with explicit owner authorization. See convention-followup.md for the new behavior and
validation. The original run results and remaining unrelated limitations remain historical.

1. ProductServiceImpl.getProductCards and ShopServiceImpl.getShopSummaries supply statistics
   callbacks that invoke domain services during converter mapping. Repositories remain owned
   by their domains, but this still permits hidden queries and per-item statistics queries.
   A follow-up should prepare statistics before conversion and use batch reads where justified,
   preserving response order, defaults, and fields. This is not marked fixed after the round limit.
2. Some existing resource-creating endpoints, including AddressController.createAddress,
   return 200 rather than the new preferred 201 contract. Status changes need separate approval.
   Pagination is not introduced automatically, and existing paths/DTO fields are preserved.
3. Ambiguous or specification/code-conflicting update/null, address-default, token invalidation,
   and avatar-removal rules are not silently redefined. They require reconciled authority and,
   where observable behavior changes, separately approved HTTP-contract work.
4. dateOfBirth currently uses LocalDateTime rather than LocalDate. It was explicitly excluded
   from absolute-time conversion; calendar-type normalization needs a separate decision.
5. Existing development database histories require recreation/reimport into a new verified
   disposable database before using the revised initial migrations. No existing database
   was changed by the timestamp cleanup.
6. No Docker image build, deployed AWS/S3 validation, query-count benchmark, or concurrency
   verification is claimed. Admin placeholders, simulated payment, and static shipment scope remain.
7. Static boundary checks and passing existing tests do not establish exhaustive business-rule
   completeness, all fetch-plan optimality, or freedom from every defect.

See absolute-timestamps.md for the time contract and guarded migration rollout requirements.
