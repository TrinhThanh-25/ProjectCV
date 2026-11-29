# Idempotency Key implementation and verification report

2026-11-23 · Explicit P0–P7 implementation authorization. No deployment, live-database migration, commit or push was performed.

## Outcome and work-package gates

The six approved operations and cart API split are implemented. The engine uses one PostgreSQL transaction for claim, business writes and serialized success snapshot; it returns bytes only after that transaction commits. The implementation is ready for code review. **P7/full-suite release verification remains incomplete because of existing baseline failures.** This is not a production-readiness approval.

| Package | Status and evidence |
| --- | --- |
| P0 | Complete: current-file baseline saved before changes; JDK/Maven/Docker inspected; existing compilation failures remeasured; disposable DB/JPA/JDBC transaction verified; consumers inventoried. |
| P1 | Complete: strict keys, typed/versioned canonical encoding, HMAC keyring and original response bytes/header filtering; contract tests executed. |
| P2 | Complete: additive V10, immediate unique constraint, transaction-bound JDBC, separate conflict SELECT, deferred completion invariant; clean DB and V9→V10 tested on PostgreSQL 17/18. |
| P3 | Complete: TransactionTemplate executor, post-wait security, F1 rollback, serialization-before-commit, simulated confirmed-abort/lost-ack behavior; real transaction/concurrency tests executed. |
| P4 | Complete: quantity/variant split, legacy mixed PUT removal, strict DTOs, reset/merge/no-op identities, current stock checks, existing Cart locks; API and distinct-key/cross-operation concurrency checks executed. |
| P5 | Complete: six protected routes, exact replay/mismatch/failure/security checks and affected callers migrated; auth session behavior retained. |
| P6 | Complete for repository integration and migration preparation: OpenAPI, both Postman collections, shared rate-limit mappings, CORS, Compose secret requirements and API/client guide updated. External consumer rollout has not occurred. |
| P7 | Partial: feature gates, affected regressions, capacity demonstrations and compliance review executed; primary Maven verify is blocked by 15 existing test compilation errors, and the broader selected flow run retains one existing catalog 500. Full-suite/release gate is not complete. |

## Scope and implementation

Mandatory Idempotency-Key applies only to:

| Operation ID | Endpoint | Stored successful result |
| --- | --- | --- |
| cart.checkout.v1 | POST /api/me/cart/checkout | 200 CartResponse |
| orders.pay.v1 | POST /api/me/orders/{orderId}/pay | 200 empty body; DB simulation |
| addresses.create.v1 | POST /api/me/addresses | 201 AddressResponse + original Location |
| reviews.create.v1 | POST /api/me/orders/{orderId}/items/{orderItemId}/review | 200 ReviewResponse |
| auth.change-password.v1 | PUT /api/auth/password | 204 empty body |
| cart.item.change-variant.v1 | POST /api/me/cart/items/{itemId}/change-variant | 200 sourceItemId/resultingItemId/merged/cart |

The header must be a single exact case-sensitive value matching `[A-Za-z0-9._:-]{1,128}`; missing, duplicate, combined and invalid values return 400. The principal/operation/key tuple scopes durable records. Mismatch against a committed fingerprint returns 409. Null/default normalization is explicit for address isDefault and review imageIds; image order and exact strings remain significant. Path IDs are fingerprint inputs.

The new shared idempotency package contains validation, operation contracts, canonical encoding, HMAC, immutable byte snapshots, header filtering, transaction-bound repository and owning executor. Feature application adapters invoke existing domain services and serialize their DTOs inside the owning transaction. Current authorization uses fresh database queries after waiting; ownership guards do not rerun mutable business eligibility checks on replay.

V10 creates idempotency_records, its nondeferrable scope uniqueness, shape constraints and deferred completion trigger. INSERT ON CONFLICT DO NOTHING RETURNING waits on the database unique constraint. A separate READ COMMITTED SELECT reads the winner. A rolled-back owner releases the entire claim; a waiter can then execute even with different input. Failed operations leave no durable fingerprint or failure response. JDBC and existing JPA services use the same transaction manager/connection; ambient executor transactions are rejected rather than hidden through REQUIRES_NEW.

The quantity route is now PUT /api/me/cart/items/{itemId}/quantity with quantity-only input and no key. The original mixed PUT is absent and cannot mutate. Variant change is an explicit keyed command. Actual change resets quantity to one and returns the surviving identity after merge; same-target fresh requests validate eligibility and current-quantity stock then return a 200 no-op. Replay succeeds after source deletion. Existing selection/addedAt and Cart locking are preserved.

No new library/infrastructure dependency was added. The primary pom.xml and pre-existing V1–V9 migrations were compared byte-for-byte to the saved current-file baseline and are unchanged. Existing unrelated broken tests are also unchanged. Internal planned helper names were consolidated into OperationInputs, SnapshotSerializer and existing exception types; this does not change an approved contract.

## Test commands and results

All counts below refer to tests actually executed. The scoped helper is deliberately distinguished from the primary build. It generates target/idempotency-verification/pom.xml with explicit test compilation/running selections, without changing pom.xml, deleting tests or modifying baseline failures. All reported executed selections have zero skipped tests.

| Command / evidence | Result |
| --- | --- |
| `./mvnw.cmd -B test-compile` before implementation; idempotency-baseline.log | Main compilation succeeds; test compilation fails on 15 existing missing-method errors in seven files. |
| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:17-alpine`; idempotency-p7-postgres17-release.log | Final feature verification; see final recorded totals below. Actual PostgreSQL 17.12. |
| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression`; idempotency-p7-postgres18-final.log | 129 unit/slice tests pass; 139 integration/API/flow tests execute, 138 pass and one existing catalog flow fails; zero errors/skips. All 52 feature ITs present at this point pass. |
| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:18-alpine`; idempotency-p7-postgres18-release.log | Final feature verification including the additional address rollback/password-mismatch assertions; see final recorded totals below. Actual PostgreSQL 18.7. |
| `./mvnw.cmd -B verify`; idempotency-full-verify-final.log | Still fails at the same 15 baseline test compilation errors. Main compiles; the primary full test suite does not run. No full-suite pass claimed. |

The final feature selection consists of 15 unit tests and these real PostgreSQL suites:

| Suite | Tests | Principal evidence |
| --- | ---: | --- |
| IdempotencyRecordRepositoryIT | 6 | Completion constraints, case-sensitive scope, rollback, separate-statement winner visibility, empty DB and V9 upgrade |
| IdempotencyExecutorServiceIT | 9 | JPA/JDBC atomicity, checked/real serializer failure, current guard, mismatch, ambient transaction rejection, confirmed abort, lost acknowledgment, historical verifier key |
| IdempotencyConcurrencyServiceIT | 8 | Matching/differing waiters after commit/rollback, several waiters, post-wait denial, cancellation, actual deadlock victim |
| IdempotencyCapacityServiceIT | 2 | Independent-pool shared coordination and pool exhaustion while owner/waiter consume connections |
| CartIdempotencyConcurrencyServiceIT | 2 | Distinct-key variant commands and quantity-versus-variant serialize through existing Cart row lock |
| CartCommandControllerIT | 10 | Unkeyed quantity, strict DTOs, removed legacy route, key errors, merge/nonmerge IDs, no-op stock, replay after source deletion, rollback/security |
| ProtectedOperationsControllerIT | 13 | Checkout/pay/address/review/password replay, mismatch, normalization, failure rollback, CSRF/current permissions and scope isolation |
| IdempotencyOpenApiControllerIT | 1 | Generated six mandatory header contracts, success DTOs and removed mixed PUT |
| IdempotencyFlowIT | 2 | Real HTTP cookies/CSRF, address Location, merged-source replay, unkeyed quantity, multi-shop checkout/payment replay |
| **Total feature integration/API/flow** | **53** | Final runs are recorded below; no mock-only concurrency claim. |

Unit/slice regression coverage includes existing CartItem/Cart services and Cart/Order/Address/Review/Authentication controllers plus rate-limit configuration. Broader PostgreSQL regression coverage includes those API/service suites and CheckoutPaymentFlowIT. Existing auth registration/login behavior is exercised through registration/session-backed real HTTP flows and affected AuthenticationControllerIT.

### TDD evidence and corrections

Red runs were executed before production implementation of each major feature boundary. Files are retained in the repository working directory as verification evidence:

| Behavior | Red evidence | Green evidence |
| --- | --- | --- |
| Core contracts | idempotency-p1-red.log: required classes absent | idempotency-p1-green.log: 12 contract tests pass |
| Repository/migration | idempotency-p2-red.log: repository absent | idempotency-p2-green.log: 12 unit + 4 repository IT pass |
| Executor | idempotency-p3-red.log: executor absent | idempotency-p3-green.log: 12 unit + 12 repository/executor IT pass |
| Waiting timelines | Actual PostgreSQL latch/lock-state harness | idempotency-p3-concurrency.log: 12 unit + 19 IT pass |
| Cart split | idempotency-p4-red.log: new route absent, legacy mixed route still accepted | idempotency-p4-green.log: 12 unit + 10 API IT pass |
| Protected adapters | idempotency-p5-red.log: duplicate/rollback/key behavior fails against old endpoints | idempotency-p5-green-final.log: 12 unit + 22 API IT pass |
| Rate limits/CORS | idempotency-p6-red.log: two expected configuration failures | idempotency-p6-green.log: 14 unit tests pass |
| Generated API contract | idempotency-openapi-red.log: required headers absent | idempotency-openapi-green.log: 14 unit + generated-OpenAPI IT pass |
| Completion SQL NULL semantics | idempotency-null-invariant-red.log: partial row with NULL status unexpectedly accepted | Explicit non-NULL status check added to the new V10; six repository ITs pass in final version runs |

A P5 test initially expected 409 for an existing empty-selection error that is actually 400; the assertion was corrected to preserve the existing business contract. A newly added verifier environment-binding test initially used an artificial property-source name that does not receive Spring's system-environment adaptation; it was corrected to use the real systemEnvironment source, and verifies the Compose binding shape. Newly added test-container access compilation errors were corrected in the new tests. These were feature/test issues, not hidden as baseline failures. Intermediate failing logs are historical; the final version runs are authoritative.

### Concurrency, transaction and failure boundaries

Tests use independent transactions/connections, CountDownLatch/CyclicBarrier and observed PostgreSQL lock wait state. No Thread.sleep scheduling assumptions are used. Test-only deadlines and the disposable small-pool acquisition timeout prevent hanging verification and do not add production idempotency timeouts. Actual deadlock detection aborts one transaction without an automatic retry; its claim disappears. Statement cancellation does not cancel the owner or commit a failure record.

Unknown-commit tests wrap the real transaction manager: one deliberately rolls back before throwing, another really commits before throwing a synthetic lost-acknowledgment exception. A later same-key request replays the committed result. This demonstrates executor behavior at that boundary; it is not a physical network-partition/failover experiment. The two-pool coordination test uses a second real JDBC transaction manager/repository and a no-op mocked EntityManager flush for that JDBC-only actor; it is not a two-JVM deployment test. Full JPA/JDBC atomicity is independently tested with the application manager.

The HTTP flow tests deliberately repeat a command after its committed response and compare bytes; they do not sever the HTTP socket. Current permissions are verified against the database after waiting, with a separate current-permission revocation API assertion. Full production proxy/browser cancellation, failover, load percentiles and capacity sizing remain unmeasured.

## Full-suite and baseline failures

Primary verify stops on 15 references to removed getUserRoles/getPlatformVoucher methods in:

- src/test/java/com/example/demo/promotion/controller/UserPlatformVoucherControllerTest.java
- src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceIT.java
- src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceImplTest.java
- src/test/java/com/example/demo/user/controller/MeControllerTest.java
- src/test/java/com/example/demo/user/service/RoleServiceIT.java
- src/test/java/com/example/demo/user/service/UserServiceIT.java
- src/test/java/com/example/demo/user/service/UserServiceImplTest.java

These are the same failures measured before implementation (FIX-09), and those files remain unchanged. No unrelated repair, deletion, dependency change or primary-POM exclusion was introduced.

The broader selected flow failure is CheckoutPaymentFlowIT.checkoutToPayment_shouldPersistMultiShopDiscountSnapshotsAndConsumeOnlySelectedStock: GET /api/products/3 returns 500 at the product detail read, before checkout. This issue was already documented in TODOlist.md and receipt-verification.log before this feature. The test remains enabled and failing. Independent new real-HTTP multi-shop checkout/payment replay tests pass without claiming that the existing product-detail route works. The other two selected existing checkout/payment flows pass.

Docker Desktop was initially stopped and then started; disposable tests required Docker-pipe access through the approved elevated execution path. Final feature tests are not environment-skipped. Only disposable Testcontainers databases were used; no local/dev/prod schema was migrated.

## Architecture compliance A–J

| Decision | Implementation review |
| --- | --- |
| A | Application adapters and reusable TransactionTemplate callback executor own commit and serialize before returning. |
| B | Shared idempotency package; explicit adapters, no blanket mutation interceptor. |
| C | Version 1 typed canonical encoding, exact strings/ordered arrays, explicit semantic defaults and path IDs, no mutable DB contents. Stored version dispatch fails closed for unsupported versions. |
| D | PostgreSQL atomic INSERT, immediate unique constraint waiting, separate SELECT at READ COMMITTED; no production polling/advisory lock. |
| E | One existing application transaction/connection, default REQUIRED domain propagation, no REQUIRES_NEW; incomplete-record commit rejected. |
| F | Only successful committed 2xx responses persist; all callback/serialization/persistence failures escape and roll back; no failure replay/retry. |
| G | Original status/body bytes and allowlisted multi-value headers; Location/empty bodies preserved, dynamic/security credentials excluded. |
| H | Mandatory client key for the exact six routes; principal/operation/exact key scope, strict 400 validation and 409 committed mismatch. |
| I | PostgreSQL coordination across actors sharing the authoritative DB; no Redis/local lock as correctness authority. |
| J | PostgreSQL effects only; payment remains simulation and no external exactly-once guarantee is claimed. |

Authentication/CSRF/permission checks remain active; authorization is rechecked after waits. Password inputs are transient HMAC inputs only, and snapshots are empty for password changes. Tests inspect stored rows to exclude password/hash/credential data. Keyring/snapshot diagnostic strings are redacted or body-free; request-body debug logging remains disabled. Fixture passwords in test source are isolated test data, not production credentials. No production secret was created or read.

Login/register/refresh/media remain excluded. Rotation/reuse detection, refresh sessions and registration/login behavior were not redesigned. IDEM-AUTH-LOGIN/REGISTER/REFRESH and IDEM-FUTURE-01–07 remain the existing unique backlog owners. No cross-key intent identity, external side-effect engine, waiting deadline, record TTL/cleanup, failure cache, automatic retry or new infrastructure was implemented.

## Operational limits, client prerequisites and release assessment

- Waiters occupy database connections and request workers. A real test pool of size two with owner/waiter cannot serve a third acquisition. No production pool limit or timeout was changed; this is not a production performance benchmark.
- Successful snapshots, including personal data, and verification keys persist indefinitely. Access controls, backups, storage monitoring and historical decoder/key preservation are deployment responsibilities.
- Different keys can represent duplicate business intent; domain locks/invariants still apply but no checkout-session/cross-key deduplication exists.
- DB commit uncertainty or lost HTTP delivery is not automatically recovered/retried. External effects are not made atomic by this table.
- Deployment must supply the independent Base64 HMAC secret, coordinate mandatory keys and the breaking cart URL/DTO/response migration, and avoid mixed incompatible instances. No existing production secret is embedded in source/Compose.
- External clients were documented, not deployed. Use resultingItemId after merge; snapshots can be historical. The original mixed route has no compatibility alias.
- Existing repository ignore rules exclude docs and Postman files. Updated files are present on disk; no .gitignore changes or force-add was performed. Review/packaging must explicitly include the required documentation and collection artifacts under the repository's chosen policy.
- Safe rollback retains V10/records/verifiers and uses a compatible protected build. No destructive rollback, migration downgrade or protection bypass is supplied.

No additional business/API/architectural approval is required for this implementation. **Release is blocked:** resolve existing build/catalog defects in their own scope, then obtain a genuine full-suite pass, review secrets/capacity/client rollout, and obtain explicit deployment authorization. No package is reported as production-deployed or P7 complete.

## Final recorded results and change inventory

The final run results and actual baseline-relative file inventory are appended below. Baseline comparison uses the saved pre-implementation current files rather than HEAD, because unrelated working-tree changes predate this task. Generated target files and logs are verification artifacts, not application changes. The pre-existing scripts/start-dev.sh was outside the baseline archive selection and is not attributed to this implementation.


### Final version runs

- PostgreSQL 17.12, `idempotency-p7-postgres17-release.log`: **BUILD SUCCESS**, 15 unit + 53 integration/API/flow tests, 0 failures/errors/skips.
- PostgreSQL 18.7, `idempotency-p7-postgres18-release.log`: **BUILD SUCCESS**, 15 unit + 53 integration/API/flow tests, 0 failures/errors/skips.
- Final additional unit-only golden-vector verification: `idempotency-p7-golden-vectors.log` **BUILD SUCCESS: 15 unit tests, 0 failures/errors/skips**, including fixed version-1 canonical bytes and HMAC digest vectors.
- PostgreSQL 18 broader regression: 129 unit pass + 138/139 integration/API/flow pass, one existing catalog 500, 0 errors/skips. That run preceded the final added address-rollback case; its other feature assertions are retained in the final version runs.
- Primary full verify: 15 baseline compilation errors, not a full test execution or pass.

Machine-readable executed-suite manifests and filtered `executed-unit`/`executed-integration` JUnit evidence are retained under `target/idempotency-verification/evidence/postgres17-final-feature`, `postgres18-final-feature` and `postgres18-final-regression`. Only suites listed in each executed-manifest.json belong to that run. The older raw report folders contain stale XML from previous selections and must not be summed; the helper now allocates a fresh output directory for every invocation to prevent this ambiguity. The target directory is disposable; preserve needed evidence before cleaning it. Root verification logs also remain available. Primary pom.xml, V1–V9 and the seven existing broken test sources are unchanged against the pre-implementation archive.

### Actual files created or modified

82 source/config/test/documentation/client files differ from the saved current-file baseline. No pre-existing source file was deleted.

**Created (36)**

- `docs/idempotency-implementation-report.md`
- `docs/idempotency.md`
- `scripts/verify-idempotency.ps1`
- `src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java`
- `src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java`
- `src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java`
- `src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java`
- `src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java`
- `src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java`
- `src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java`
- `src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java`
- `src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java`
- `src/main/java/com/example/demo/idempotency/application/OperationInputs.java`
- `src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java`
- `src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java`
- `src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java`
- `src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java`
- `src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java`
- `src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java`
- `src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java`
- `src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java`
- `src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java`
- `src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java`
- `src/main/resources/db/migration/V10__idempotency_records.sql`
- `src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java`
- `src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java`
- `src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java`
- `src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java`
- `src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java`

**Modified (46)**

- `TODOlist.md`
- `compose.dev.yml`
- `compose.prod.yml`
- `docs/cart-item-command-plan.md`
- `docs/idempotency-implementation-plan.md`
- `docs/idempotency-plan.md`
- `docs/idempotency-risk-review.md`
- `docs/idempotency-testing-plan.md`
- `docs/idempotency-timelines.md`
- `postman/ProjectCV.import.postman_collection.json`
- `postman/ProjectCV.postman_collection.json`
- `src/main/java/com/example/demo/auth/config/CorsConfig.java`
- `src/main/java/com/example/demo/auth/controller/AuthenticationController.java`
- `src/main/java/com/example/demo/cart/controller/CartController.java`
- `src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java`
- `src/main/java/com/example/demo/cart/repository/CartRepository.java`
- `src/main/java/com/example/demo/cart/service/CartItemService.java`
- `src/main/java/com/example/demo/cart/service/CartService.java`
- `src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java`
- `src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java`
- `src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java`
- `src/main/java/com/example/demo/order/controller/OrderController.java`
- `src/main/java/com/example/demo/user/controller/AddressController.java`
- `src/main/resources/rate-limits.yml`
- `src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java`
- `src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java`
- `src/test/java/com/example/demo/cart/controller/CartControllerIT.java`
- `src/test/java/com/example/demo/cart/controller/CartControllerTest.java`
- `src/test/java/com/example/demo/cart/service/CartItemServiceIT.java`
- `src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java`
- `src/test/java/com/example/demo/cart/service/CartServiceIT.java`
- `src/test/java/com/example/demo/cart/service/CartServiceImplTest.java`
- `src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java`
- `src/test/java/com/example/demo/config/FlowHttpClient.java`
- `src/test/java/com/example/demo/config/PostgresTestConfiguration.java`
- `src/test/java/com/example/demo/config/ServiceIntegrationSupport.java`
- `src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java`
- `src/test/java/com/example/demo/e2e/UserFlowIT.java`
- `src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java`
- `src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java`
- `src/test/java/com/example/demo/order/controller/OrderControllerIT.java`
- `src/test/java/com/example/demo/order/controller/OrderControllerTest.java`
- `src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java`
- `src/test/java/com/example/demo/user/controller/AddressControllerIT.java`
- `src/test/java/com/example/demo/user/controller/AddressControllerTest.java`
- `src/test/resources/application-test.properties`

