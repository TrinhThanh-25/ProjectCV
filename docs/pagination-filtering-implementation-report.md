# Pagination, sorting and filtering — implementation and verification report

Date: 2026-11-24. Backend implementation authorized and performed. All search features and category filters remain deferred. No deployment or production data changes were performed.

## Outcome and work packages

P0–P5 are implemented: strict domain filter binding, Specifications and custom SQL queries, publication lifecycle, computed product/wishlist ranking, reviews/statistics, order tabs/counts, and database-side cart voucher evaluation. P6 focused feature verification passes (130 executed test invocations, including 36 in five newly added test classes); the primary full-suite release gate remains blocked. This is not a full-suite or production-readiness approval.

| Package | Status |
| --- | --- |
| P0 | Approved decisions consolidated, latest-payment selection/checkout calculations inspected, search deferral preserved |
| P1 | Domain DTOs, strict parameter allowlists, dates, sort aliases, mandatory ordering and ApiError validation implemented |
| P2 | Forward migrations, persisted historical marker, SQL-import lifecycle trigger and pure database voucher calculations implemented |
| P3 | Product and wishlist filters/ranking before paging; unavailable wishlist DTO implemented |
| P4 | Review filters/statistics and variantId; order tabs and filtered counts implemented; followed-shop listing retained |
| P5 | Cart-context voucher filters, replacement, stacking and exact net savings in PostgreSQL implemented and compared to real checkout |
| P6 | Focused test gate and measured payment index complete; primary full-suite build and broader existing catalog regressions remain blocked |

## Architecture and API changes

Controllers bind validated domain DTOs separately from Pageable. Services establish parent access/ownership and orchestrate conversion; domain repositories own query construction. ReviewSpecifications and OrderSpecifications supply composable predicates. ProductQueryRepository uses independent correlated source aggregates so variant/review/order joins cannot multiply roots or totals. ReviewQueryRepository owns variant-parent checks and whole-product statistics. VoucherQueryRepository applies candidate evaluation before LIMIT/OFFSET and matching counts. Collections are hydrated for the selected page only; voucher entities/allocations and usage statistics are batch loaded.

The existing page envelope, defaults, owner restrictions and ApiError remain. Added public sort aliases are mapped to fixed query expressions, never interpolated user SQL. Missing price/unrated/publication values sort last as approved. Wishlist adds purchasable and unavailabilityReasons; review cards add variantId. New endpoints:

- GET /api/products/{productId}/reviews/statistics
- GET /api/me/orders/tab-counts

Cart-aware voucher results add optional cartEvaluation {applicable,savings,currency}; ordinary listings omit it. A contextual result can have zero or signed negative net savings; no clamping is performed. Currency is VND, consistent with existing product monetary contracts. Current checkout discount bases, caps, HALF_UP percentage rounding, per-shop shipping, quota/allocation requirements, retained-selection rejection and slot replacement are preserved. Preview calls never consume allocations, reserve stock, create redemptions or change saved selections. Expiry now excludes the exact end instant consistently in listings, previews and checkout.

See [API guide](pagination.md) for parameters, examples, tabs and response semantics, and [ADR](pagination-filtering-adr.md) for the decision log.

## Migrations and dependencies

| Migration | Change |
| --- | --- |
| V11 | Nullable first_published_at, persisted publication_history_unknown marker, lifecycle trigger covering ORM and direct SQL imports/updates. Historical dates are not fabricated; reactivation preserves first publication. |
| V12 | STABLE read-only voucher_read_total and immutable numeric voucher_read_discount functions; no extensions or external infrastructure |
| V13 | payments(order_id,id DESC) index for latest-payment status/tab predicates |

No existing migration was edited. No runtime dependency, Querydsl, unaccent, pg_trgm, cache or search engine was added. The standalone formatter was downloaded only into disposable target tooling, not added to the POM.

## Executed verification

Use scripts/verify-filtering.ps1 for the reproducible scoped gate, with -Scope Regression for broader API tests. Like the existing idempotency verifier, it creates a fresh target/filtering-verification/run-* output and an explicit test compilation selection without changing the primary POM or deleting tests. This deliberately distinguishes feature verification from the failing primary build. Prerequisites are JDK 25, cached Maven dependencies (script uses offline mode) and accessible local Docker. PostgreSQL used: 18.7 via postgres:18-alpine.

| Evidence | Result |
| --- | --- |
| Direct Maven main compile | Passed |
| target/filter-feature-complete.log | 89 unit/controller + 41 database/API/checkout/upgrade tests passed; zero failures/errors/skips |
| target/filter-final.log | Final source verification passed: 89 unit/controller + 41 PostgreSQL/API/checkout/upgrade tests, zero failures/errors/skips |
| target/filter-regression2.log | Earlier broader selection: 89 unit/controller passed; 64 integration/API tests ran, 61 passed and 3 existing ProductControllerIT detail/variant cases failed; zero errors/skips |
| target/filter-full-verify.log | Primary mvn verify executed; fails at 15 existing test compilation errors, before running the full suite |

The primary missing-method errors are in seven existing sources: UserPlatformVoucherControllerTest, UserPlatformVoucherServiceIT, UserPlatformVoucherServiceImplTest, MeControllerTest, RoleServiceIT, UserServiceIT and UserServiceImplTest. They reference removed user-voucher detail or getUserRoles methods. These same blockers are documented in the existing idempotency implementation report. They were not masked with production compatibility methods or deleted tests. Two tests referencing the voucher repository's renamed exclusive-expiry query were updated as part of this feature, and VoucherUtilsTest's equality expectation now reflects the explicitly approved expiry change.

Broader catalog failures concern existing getProduct detail behavior (500 for existing/missing records) and the removed variants route (404 where its older test expects 200). This implementation leaves the detail method and route set unchanged. They remain outside this feature's list-query implementation. Full-suite release verification remains incomplete.

New test sources:

- common/validation/FilterContractTest: strict parameters, deferred feature rejection, range/date and sort conflicts.
- common/controller/FilterControllerTest: binding, validation and service dispatch through real MVC slices.
- common/controller/FilteringControllerIT: authenticated real product/review/order/wishlist/voucher HTTP contracts, counts, field errors, deep empty pages and owned-voucher savings.
- common/service/FilteringServiceIT: same-variant semantics, independent aggregates, rating/unrated behavior, calendar dates, ownership, tabs, unavailable wishlist, publication history, voucher SQL/calculator parity, actual multi-shop checkout totals, slot replacement, zero net savings, retained quota errors and preview side-effect checks.
- common/service/FilteringMigrationRepositoryIT: disposable V10 upgrade, unknown historical rows, first activation and reactivation retention.

Parity exercises percentage/fixed values, fractional monetary bases, caps, minimum spend, shop/platform stacking and actual persisted checkout/payment totals across multiple shops. The numeric matrix also compares database discounts to VoucherDiscountCalculator across zero and fractional bases, values and caps. No performance SLA or production concurrency guarantee is inferred from these tests. The primary POM configures no Checkstyle, PMD, SpotBugs or Spotless gate. Scoped git whitespace checks and documentation-link/migration-text checks were executed; existing unrelated whitespace issues in the wider working tree are not attributed to this feature. The final suite manifest is target/filter-final-manifest.json.

## Performance evidence

The pre-index PostgreSQL EXPLAIN (ANALYZE, BUFFERS) probe used 10,001 payment attempts. A latest-payment lookup scanned 10,000 unrelated rows with 84 shared buffer hits; the proposed composite index changed this to an index-only lookup (4 shared hits and 2 reads). Observed execution was approximately 0.418 ms versus 0.092 ms in that disposable run. This supports V13 but is not a general latency promise. The original measurement and subsequent index verification are retained under target/filtering-verification/target/.

Other query changes preserve root-level paging, EXISTS for collection predicates, independent aggregate subqueries, to-one fetch graphs and bounded collection/DTO hydration. No arbitrary voucher candidate truncation or page-local sorting is used. Voucher evaluation deliberately prioritizes exact checkout parity; very large candidate/cart workloads still need environment-specific profiling before production sizing. No speculative index combinations were introduced.

## Requirement traceability

| Approved IDs | Implementation | Verification |
| --- | --- | --- |
| QRY-01, ARCH-01, DATA-01 | Domain Specifications and query repositories, source-table aggregates | FilteringServiceIT; existing PaginationServiceIT |
| SEM-01/02, PRICE-01 | ProductFilter and ProductQueryRepository; wishlist availability | priceSortIsGlobalAndCountsAreAccurate, priceAndStockMustMatchSameVariant, missingPriceAndUnknownTimestampSortLast; real API product/wishlist tests |
| SEM-03, RATING-01 | Unrounded minimum-rating predicate, NULLS LAST, review-count tie ordering | ratingUsesUnroundedAverageAndUnratedLast; MVC integer/range validation |
| SEM-04, PUB-01/02 | Product lifecycle and V11 persisted marker/trigger | publicationHistoryIsNotFabricated; V10 upgrade test |
| SEM-06 | Vietnam calendar conversion and filter date predicates | dateWindowIsVietnamCalendarDay; reviewPresenceAndVietnamDateBoundaries |
| ORD-01/02/03, API-04/06 | OrderSpecifications, OrderTab, order list/tab-count routes | paymentTabsUseLatestAttemptAndDistinguishCod, orderCountsKeepOwnershipAndIgnoreSelectedStatus; HTTP tabs/counts and conflict tests |
| WISH-01, RESP-03 | WishlistProductResponse and owner-scoped hydration | unavailableWishlistRemainsVisible; HTTP unavailable wishlist test |
| REVIEW-01/02/03, RESP-01/05 | ReviewFilter, review queries, statistics DTO, variantId and field error | review presence/statistics/mismatch tests; review sort policy unit test; real HTTP statistics/variant errors |
| RESP-02 | Separate owner-filtered tab counts | service counts and real HTTP counts tests |
| API-01/02/03/05, SORT-01 | FilterParameters, Pageable support, SortPolicy and endpoint alias maps | FilterContractTest, FilterControllerTest, existing PaginationSupportTest and API tests |
| VOUCH-01/02/05/06/07/08, RESP-04 | VoucherQueryRepository, V12 exact read calculations, optional contextual DTO | SQL numeric matrix; actual multi-shop checkout parity; replacement, zero savings, quota rejection, side-effect and owned/global HTTP tests |
| VOUCH-03/04 | Exclusive end date in VoucherUtils, list queries and SQL evaluation | expiryIsExclusiveInDatabaseAndJava; updated VoucherUtilsTest and existing voucher list regressions |
| TEST-01, PERF-01 | Scoped verification helper and V13 measured index | actual executed logs, PostgreSQL plans and migration tests |
| SEM-05, SEARCH-01/02/03, CAT-01 | Explicitly deferred; no search/category API parameters or extension | strict rejection tests; TODO SEARCH-FUTURE-01/02/03 and FILTER-FUTURE-01 |
| DOC-01, SCOPE-01 | ADR, guide, phased plan, this report and TODO reconciliation | documentation/link/whitespace inspection; no unrelated refactoring or deployment |

## Limitations, deviations and release criteria

No approved business rule or query technology was replaced. Class names follow existing domain conventions; focused records/maps are used rather than unnecessary generic wrappers. Publication tracking also uses a trigger because SQL imports bypass JPA callbacks. Voucher calculations remain database-side and are compared with checkout; no fallback architecture was needed.

The three broader catalog regressions and primary compilation blockers must be resolved before a full-suite release claim. No production database migration or frontend consumer rollout has been performed. URL state/page reset/clear filters/empty-state UI behavior remains the documented consumer integration checklist; this implementation is backend-only as scoped by the ADR/plan. Search, category filters, cursor paging, relevance/suggestions, summaries/cache and dedicated load-testing remain deferred or outside current scope. Further implementation questions are needed only for concrete blockers that require changing an approved rule.
