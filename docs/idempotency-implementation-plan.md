# Idempotency Key — implementation plan

2026-11-23 · Phase 3: Implementation Planning · **Implementation explicitly authorized on 2026-11-23; deployment remains unauthorized.** Current results: [implementation report](idempotency-implementation-report.md).

## 1. Objective and authority

Translate the finalized [architecture](idempotency-plan.md), [cart command contract](cart-item-command-plan.md), [transaction timelines](idempotency-timelines.md), [risk review](idempotency-risk-review.md) and [testing plan](idempotency-testing-plan.md) into reviewable work packages. Business decisions A–J, Q1–Q5A/Q7A, quantity route and A6/A7 are settled; do not ask for them again.

This planning deliverable is complete when task order, file ownership, transaction boundaries, endpoint matrix, migration/configuration proposals, test gates and coordinated release constraints are documented. The original task descriptions below are the approved implementation baseline. Checkboxes now describe actual verified completion; the report distinguishes implemented feature gates from the incomplete full-suite/release gate. No development estimate or release date is promised without measuring the baseline.

## 2. Frozen implementation scope

| Operation / stable proposed operationId | API / input | Success result |
| --- | --- | --- |
| cart.checkout.v1 | POST /api/me/cart/checkout; addressId, paymentMethod | 200 original CartResponse |
| orders.pay.v1 | POST /api/me/orders/{orderId}/pay; orderId | 200 zero-byte body; current DB simulation only |
| addresses.create.v1 | POST /api/me/addresses; recipientName, recipientPhone, addressText, normalized isDefault | 201 original AddressResponse + Location |
| reviews.create.v1 | POST /api/me/orders/{orderId}/items/{orderItemId}/review; both IDs, rating, comment, ordered normalized imageIds | 200 original ReviewResponse |
| auth.change-password.v1 | PUT /api/auth/password; currentPassword, newPassword (keyed digest only) | 204 zero-byte body; preserve existing sessions |
| cart.item.change-variant.v1 | POST /api/me/cart/items/{itemId}/change-variant; itemId, targetProductVariantId | 200 sourceItemId/resultingItemId/merged/cart snapshot |

All six require one case-sensitive ASCII Idempotency-Key, 1–128 characters from approved `[A-Za-z0-9._:-]`. Missing/invalid/duplicate/combined header → 400. Scope: immutable authenticated user ID + operationId + exact key. Same committed fingerprint → exact snapshot; mismatch → 409. Current security remains enforced. No silent generated key.

Quantity-only is **PUT /api/me/cart/items/{itemId}/quantity**, body `{quantity}`, existing 200 CartResponse, no key or engine record. Original mixed PUT URL is not reused as an alias. POST add-item retains existing CartItemRequest/absolute-upsert behavior. Selection, membership, receipt, other setters/deletes and all GETs stay excluded. Login/register/refresh and all media remain deferred; their behavior is preserved.

Variant semantics: actual change validates eligible target and stock for one, resets quantity to 1; existing target survives merge with its selection/addedAt, source is deleted. No merge preserves source ID/selection/addedAt. A7 same-target fresh command validates eligible current variant and stock for **existing quantity**, then returns 200 without cart mutation, source=result/merged=false. Validation failures obey existing errors and F1 rollback. No inventory reservation during cart editing. Preserve existing cross-product/shop behavior.

## Current execution status

- [x] P0–P6 implemented and their focused acceptance gates verified on disposable PostgreSQL 17/18, with package-level evidence in the implementation report.
- [ ] P7 full-suite/release gate: primary test compilation still has 15 baseline errors; one broader selected catalog flow returns the pre-existing product-detail 500. Verification/reporting/capacity review are complete, but this package remains incomplete until its release gate passes.

## 3. Execution sequence and dependencies

| Package | Future work | Depends on | Exit gate |
| --- | --- | --- | --- |
| P0 | Baseline/source inventory and test-build triage | Explicit implementation authorization | Known baseline and changed-file ownership recorded; no unrelated work overwritten |
| P1 | Core contracts, fingerprint/security configuration, snapshot codec | P0 | Deterministic vectors, sensitive-data exclusion and exact status/body/header tests pass |
| P2 | Additive PostgreSQL schema and transaction-bound repository | P1 | Real-PostgreSQL uniqueness/wait/commit/rollback visibility tests pass |
| P3 | TransactionTemplate callback engine and error integration | P1 + P2 | Atomicity, serialization-before-commit, unknown-outcome and authorization gates pass |
| P4 | Cart DTO/service split and new command integration | P3 | Quantity unkeyed; reset/merge/no-op/result-ID/concurrency behavior proven |
| P5 | Remaining five operation adapters and regression updates | P3; coordinate shared controller edits with P4 | All six protected routes pass exact-replay/security/domain-invariant tests |
| P6 | API docs, Postman, rate-limit/CORS and real-consumer migration preparation | P4 + P5 | No unkeyed legacy bypass; new URLs/headers/body shapes documented and exercised |
| P7 | Full verification, capacity/readiness report and release proposal | P0–P6 | Evidence-backed implementation review, no false full-suite claims |

P4 and P5 can be separate reviewable changes but must not be deployed with partial user-visible contracts. P1–P3 form the critical correctness path. P0 is reconnaissance after authorization, not permission to fix unrelated historical build failures. Implementation proceeded after the subsequent explicit authorization.

## 4. P0 — establish an implementation baseline

- [x] Record repository status/diff and current versions; preserve pre-existing changes. Inspect relevant AGENTS instructions if later introduced. Repository root is Backend/demo, not the workspace parent.
- [x] Confirm JDK/toolchain and Maven wrapper/Docker availability. Current pom requests Java 25/Spring Boot 4.1.1; existing tests use Jackson 3 `tools.jackson.databind`. Reuse actual managed APIs, not stale examples from older packages.
- [x] Run baseline test compilation/verification only after authorization. TODO FIX-09 reports historical references to removed methods; remeasure before attributing failures to this feature. Record blockers, do not delete tests or silently exclude failures in pom.xml.
- [x] Verify one runtime JPA transaction manager/data source and default connection behavior in disposable integration environment. Do not query local/dev/prod data as a substitute for Testcontainers.
- [x] Inventory all old cart-update consumers, not only checked-in JS: frontend cart.js is currently empty; Postman collections contain mixed PUT examples. No complete frontend implementation is inferred.

## 5. P1 — contracts, fingerprint and snapshot infrastructure

### Planned files under src/main/java/com/example/demo

| New file/group | Responsibility |
| --- | --- |
| idempotency/application/ProtectedOperation.java | Stable operation identifiers and explicit allowlisted endpoint contracts; never scan all POST/PUT methods |
| idempotency/application/OperationInputs.java | Explicit named nullable request inputs; principal/operation/key are passed directly to the executor; no persisted raw passwords |
| idempotency/fingerprint/CanonicalRequestEncoder.java | Versioned deterministic typed encoding, semantic null/default mapping, exact strings and ordered arrays |
| idempotency/fingerprint/FingerprintService.java | HMAC-SHA-256, stored-version/key-ID dispatch, constant-time comparison; secret values never in logs/errors |
| idempotency/response/HttpResponseSnapshot.java | Immutable application status, serialized byte body, allowlisted multi-value headers, snapshot version |
| idempotency/response/SnapshotSerializer.java | Current configured JSON codec, precommit bytes, true empty 200/204 preservation |
| idempotency/response/SnapshotSerializer.java (integrated policy) | Required Content-Type/Location and endpoint-defined headers; exclude cookies/tokens/dynamic/hop-by-hop values |
| idempotency/config/IdempotencyProperties.java and IdempotencyConfig.java | Validated HMAC verifier keyring/active key ID and executor wiring; no wait/TTL/retry/cleanup knobs |
| Existing BusinessValidationException / BusinessConflictException / DataConsistencyException | Invalid key (400), fingerprint mismatch (409), integrity/configuration fault (safe error); no IN_PROGRESS type |

Use standard JCA/Spring/JPA/PostgreSQL/Jackson already present. No new dependency is planned; if genuinely required, stop and justify a change before adding it. Do not expose secret-bearing property records through toString/debug binding logs.

Proposed configuration contract for the later implementation: `app.idempotency.fingerprint.active-key-id` plus an explicitly bound ID→secret keyring, with secret material supplied by existing environment/secret deployment facilities. Validate at startup for protected adapters; no hardcoded production secret and no reuse/fallback to JWT signing secret. Recommend at least 32 decoded random bytes for HMAC material, retain historical verification keys/encoders while records persist, and keep key IDs non-sensitive. Tests use isolated fixed test-only fixtures. Do not rotate/generate secrets automatically or introduce a new secret service. Property spelling and validated binding shape are implementation details; secret provisioning remains a rollout prerequisite, not a reopened business decision.

Canonical mapping includes source itemId/targetProductVariantId for variant, no client quantity. Normalized address isDefault omitted/null→false; review imageIds omitted/null/empty→empty according to existing service, while preserving order. Never include cart contents, prices, stock, selected vouchers in DB or current password hash. On conflict, encode incoming typed input using the **stored** fingerprint version/key ID. Raw password fields must not survive request processing in persistence/diagnostics.

Exit gate: unit tests cover allowed/invalid/duplicate headers, historical fingerprint versions, stable encoding vectors, empty body fidelity, header filtering and failed serialization; mock tests are not evidence of DB coordination.

## 6. P2 — migration and persistence plan

### Approved artifacts

- Additive migration `src/main/resources/db/migration/V10__idempotency_records.sql`; allocate the next unused number at implementation time (current highest is V9). V10 is implemented; V1–V9 remain byte-for-byte unchanged.
- `idempotency/persistence/IdempotencyRecordRepository.java` using native SQL through the transaction-bound EntityManager/connection; no independently committing repository.
- Internal stored record/value mapper; no public CRUD/delete/expiry API and no dependency on Hibernate auto-DDL.

Implement the approved architecture table: identity ID, immutable principal/operation/exact key, fingerprint version/key ID/digest, snapshot version/status/bytes/header map, creation/completion timestamps. Non-deferrable unique scope; length/case/digest/status/completion-shape checks; no expiry/lease/attempt counter or duplicate unique index. Do not cascade-delete through user identity. Retention is indefinite; expected index/table growth remains documented.

Claim with INSERT ... ON CONFLICT DO NOTHING RETURNING id. If no ID, a **separate SELECT statement** at READ_COMMITTED sees committed winner. Do not implement one CTE fallback, select-then-insert, ON CONFLICT DO UPDATE overwriting fingerprint, polling or retry loop. Never catch a uniqueness exception inside an already-aborted transaction and try to keep executing. No row after reported conflict, incomplete committed snapshot or unavailable old decoder/key is a fail-closed integrity problem.

Completion and all ORM business writes share the same connection/transaction. Flush pending entity mutations before committing; an internal incomplete insert must never be returned/committed by an early path. Schema checks allow the provisional row shape only inside the transaction; executor owns finalization invariant. No separately committed PROCESSING state.

Exit gate: PostgreSQL 17/18 test runs demonstrate wait/commit/rollback, separate-statement visibility and scope separation, with one committed row and no failure records. Migration tests cover empty DB and disposable preexisting schema; do not migrate live databases in verification.

## 7. P3 — callback executor and HTTP boundary

Planned `idempotency/application/IdempotencyExecutor.java` owns TransactionTemplate using existing JpaTransactionManager, READ_COMMITTED and no application idempotency timeout. Reject an ambient transaction at the HTTP executor boundary so its return implies its transaction committed; do not use REQUIRES_NEW to hide a caller's transaction. Existing domain services join with REQUIRED.

Execution skeleton (design, not application code):

1. Security filters, current endpoint permissions, DTO syntax and single-value key validation.
2. Begin owning DB transaction; claim before domain write locks.
3. On winner: current operation authorization → domain callback → DTO/status/header mapping → full serialization → assert 2xx → finalize snapshot/flush → commit.
4. On committed conflict: current post-wait account/authority/ownership checks → fingerprint comparison under stored version → return original snapshot or raise 409; no domain callback.
5. Only after TransactionTemplate successfully returns, write persisted/new snapshot bytes through ResponseEntity<byte[]> or equivalent byte-oriented adapter. Avoid a second JSON serialization or entity serialization outside the transaction.
6. Exceptions propagate out of the callback. Checked serializer failures must trigger rollback; never catch and return an error ResponseEntity that commits. F1 persists no failures.

Current security is checked before both first execution/replay. Retain current 401/403/404 security semantics and preexisting CSRF/rate limits. Recheck authorities after long waits rather than reusing a pre-wait Authentication authority snapshot. Endpoint read-only security guards must not take domain write locks before the claim or validate mutable business preconditions unnecessarily.

### Authorization/validation placement per operation

| Operation | Replay-safe authorization | Domain validation on execution only |
| --- | --- | --- |
| Checkout | Current authenticated principal/CART_MANAGE; scoped snapshot belongs to principal | Selected cart contents, address input ownership for execution, vouchers, stock/pricing; do not require cart selection still exists on replay |
| Pay | Current principal and existing order endpoint permission/ownership policy | Payable order/latest pending-payment validation; do not reject replay merely because payment succeeded |
| Address creation | Current principal/ADDRESS_MANAGE; scope owner | Default-address selection and insert; created address need not still exist to authorize its historical creation snapshot |
| Review creation | Current principal/REVIEW_MANAGE and owned order/item guard | Reviewable status, not-reviewed rule, image readiness/ownership; do not rerun duplicate-review business check on replay |
| Password | Current authenticated account and existing endpoint security; no new permission requirement invented | Current password check/new password policy and update; replay skips obsolete current-password check |
| Variant | Current principal/CART_MANAGE and owned cart/scope metadata | Source existence, current target/stock and reset/merge/no-op; replay must work after source deletion |

Do not expand authorization for replay from unrelated mutable resource state. Guards should use read-only queries and avoid lazy-cart creation helpers. Atomic delivery-time revocation is not promised; checks occur at the authorization point before exposure.

Update existing GlobalExceptionHandler with narrow mappings using current ApiError shape; retain existing errors for non-idempotency failures. Do not map every integrity error to fingerprint mismatch or claim all HTTP 500 responses prove rollback. On COMMIT uncertainty, return safe error if possible and do not rerun automatically: later same-key request resolves against authoritative DB. A socket/response-advice failure after commit cannot erase the record.

Exit gate: deterministic engine tests prove serialized response before commit, same-connection rollback, no ambient-transaction bypass, original bytes after state changes, failure rollback, post-wait authorization denial and correct unknown-outcome behavior.

## 8. P4 — quantity/variant service split

### File-level changes after authorization

| File | Planned change |
| --- | --- |
| cart/controller/CartController.java | Replace mixed update route with PUT /items/{itemId}/quantity; add POST /items/{itemId}/change-variant using protected adapter |
| cart/dto/request/UpdateCartItemQuantityRequest.java (new) | Required positive quantity only; reject variant-bearing mixed input locally |
| cart/dto/request/ChangeCartItemVariantRequest.java (new) | Required positive targetProductVariantId only; no quantity or selection override |
| cart/dto/response/ChangeCartItemVariantResponse.java (new) | Required sourceItemId, resultingItemId, merged, CartResponse cart |
| cart/service/CartService.java; cart/service/impl/CartServiceImpl.java | Distinct quantity/change-variant methods; preserve common Cart lock and build authoritative cart snapshot |
| cart/service/CartItemService.java; cart/service/impl/CartItemServiceImpl.java | Separate absolute update from actual-change/no-op/merge; return surviving item/IDs for response construction |
| cart/application/CartCommandApplicationService.java (new) | Checkout/variant callbacks, canonical input, replay-safe guards and snapshot mapping |

Keep CartItemRequest for POST add-item; do not globally change it to quantity-only. Per-operation DTO binding should reject known cross-operation fields, without changing unrelated global unknown-field behavior. No new JPA version column, reservation entry or expected-variant precondition is introduced.

Variant callback order: claim → existing Cart lock → owned source → eligible target → if different validate stock for 1 and reset/merge; if same validate current quantity and return no-op → result IDs + cart → serialized snapshot → commit. Merge deletes source only after validation; keep target ID/selection/addedAt and set quantity=1. Do not sum quantities. New-key request for deleted source is 404; same-key replay succeeds using stored result. Cross-product target behavior preserved; current cart converter handles regrouping, no new voucher cleanup policy.

Quantity route stays on ordinary existing transaction, with no idempotency claim regardless of optional key header. Preserve current active-variant/stock validation and absolute assignment. It competes through the existing Cart lock with add/delete/selection/checkout/variant commands. No server automatic retries or source-ID aliases.

Exit gate: tests cover target absent/present, non-merge/merge result identity, source/target selection/addedAt, rollback before/after tentative merge, no-op with current-quantity validation success/failure, same-key replay after source deletion/later stock changes, cross-user denial and cross-operation/different-key concurrency.

## 9. P5 — remaining operation adapters

Prefer feature-level application adapters over exposing HTTP snapshots from domain services:

| Planned adapter / controller edits | Existing domain services to reuse |
| --- | --- |
| cart/application/CartCommandApplicationService; CartController checkout | CartServiceImpl.checkout and existing checkout/order/redemption/inventory graph |
| order/application/OrderCommandApplicationService; OrderController pay | OrderServiceImpl.payForOrder, PaymentServiceImpl simulation |
| user/application/AddressCommandApplicationService; AddressController POST | AddressServiceImpl.createAddress |
| engagement/application/ReviewCommandApplicationService; OrderItemReviewController POST | ReviewServiceImpl.createReview |
| auth/application/PasswordCommandApplicationService; AuthenticationController password only | AuthServiceImpl.changePassword, UserServiceImpl.changePassword |

Controllers may return byte snapshots for protected paths; preserve status/body/Location semantics. Do not change login/register/refresh response/session/token flow when editing AuthenticationController. Review PUT remains unprotected. Receipt logic remains unchanged. No protected generic interceptor on all controller methods.

Wrap full service transaction from outside; a domain method returning after its own outer commit is too late for snapshot atomicity. Leave business annotations/default REQUIRED unless a concrete correctness change is necessary. Confirm inner read-only methods join the outer writable transaction. Never invoke HTTP executor recursively from reserveStock/payment/redemption helpers.

Update corresponding controller unit stubs, API integration fixtures and E2E callers to supply keys where required; choose different keys for distinct intentions, same key for the repeated intention. No blanket test bypass/no server-generated keys. Apply exact-replay assertions per endpoint as well as inventory/voucher/payment count invariants across rollback.

Exit gate: every included operation has (a) first success, (b) matching replay, (c) mismatch, (d) callback failure rollback, (e) security denial tests. Stored state is inspected for password/token absence. All deferred and no-key routes retain current behavior.

## 10. P6 — routing, client and documentation integration

### Repository wiring discovered during planning

- `src/main/resources/rate-limits.yml` currently binds cart-item budget to old mixed PUT. Move that rule to PUT /items/{itemId}/quantity and add POST /items/{itemId}/change-variant under existing `endpoint-id: cart-item` and `cart-item-user` policy. Preserve shared quota/capacity with existing cart mutations; do not silently double budgets or exempt replay from request-based limiting.
- `auth/config/CorsConfig.java` already allows request headers broadly. Verify Idempotency-Key preflight. Expose existing Location for cross-origin creation clients as needed alongside Retry-After; no replay flag or credential header exposure.
- Both checked-in Postman collections (`postman/ProjectCV.postman_collection.json`, `postman/ProjectCV.import.postman_collection.json`) contain old mixed PUT examples. Later update quantity URL/body, variant URL/body/key and six protected-route key usage; examples must not regenerate a key on resend of the same logical command.
- `src/test/java/com/example/demo/config/ServiceIntegrationSupport.java` has explicit disposable-table cleanup. Add idempotency table there and inspect other cleanup bases before extending fixtures. This is **test-only cleanup**, not a production retention feature. Never delete production records to simplify testing.
- Maven Failsafe includes `*RepositoryIT`, `*ServiceIT`, `*ControllerIT`, `*FlowIT`. Name future suites accordingly (e.g. IdempotencyConcurrencyServiceIT), so concurrency tests are not silently skipped.

### Client cutover

Document OpenAPI key/header constraints for six operations, split request schemas, original-route removal and 200 wrapper. Quantity consumers move URL and remove variant field; variant consumers send targetProductVariantId and key. Parse resultingItemId/merged/cart, replace old identity after merge, and send later quantity edits against resulting ID. Replay snapshot may be stale; explicit GET can refresh current cart. Do not auto-retry, redirect old mixed calls, silently ignore variant input or generate fallback keys.

Frontend cart.js is currently empty; only implement actual affected clients if separately included in later development authorization. At minimum record external-consumer migration work and update checked-in API examples after authorization. No automatic client changes or external messages are authorized by this plan.

Exit gate: route/security/rate-limit/CORS/API tests and examples agree; old mixed route is not an unkeyed writer; add-item retains old semantics. All known consumers have a coordinated migration path. There is no invented support window or backward-compatibility alias.

## 11. Verification plan and proposed commands

Use [testing plan](idempotency-testing-plan.md) for full matrix. Proposed new suites: CanonicalRequestEncoderTest, FingerprintServiceTest, IdempotencyKeyValidatorTest, SnapshotSerializerTest, IdempotencyExecutorTest; IdempotencyRecordRepositoryIT; IdempotencyExecutorServiceIT; IdempotencyConcurrencyServiceIT; IdempotencyControllerIT/operation API cases. Existing CartController/CartService/CartItemService, Address, Order, Review, Authentication and CheckoutPaymentFlow tests receive meaningful targeted changes, not mirrored implementation tests.

Concurrency harness: independent transactions/connections, CountDownLatch/Phaser/barriers and pg_locks/pg_stat_activity from a separate test connection. Bounded test harness deadlines are allowed to prevent a hung suite; do not add corresponding production timers. Include owner commit/rollback with matching/differing waiters, several waiters, lost HTTP response, serialization failure, confirmed commit abort, unknown commit, cancellation and two-instance coordination. No Thread.sleep-based scheduling assumptions.

Executed verification commands, from Backend/demo (see the report for results and baseline blockers):

```powershell
.\mvnw.cmd -B test-compile
.\scripts\verify-idempotency.ps1 -PostgresImage postgres:17-alpine
.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression
.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine
.\mvnw.cmd -B verify
```

Actual suite names must match implemented files; inspect Failsafe/Surefire reports and zero-skipped/included assertions before claiming coverage. Test PostgreSQL 17/18 using existing disposable support without changing prod DB. Report focused green evidence separately from full-suite failures. Do not use temporary test exclusions as proof of full success or repair unrelated FIX-09 work without scoping it explicitly.

Acceptance checklist:

- [x] Exactly one business commit + completed snapshot per scope; no committed incomplete/failure records.
- [x] Same-key waits resolve correctly after owner commit/rollback; mismatch against committed fingerprint only.
- [x] Original status/body/required headers replay byte-for-byte, including Location and empty-body distinctions.
- [x] Checked serialization, persistence/flush and confirmed commit failures roll back; unknown outcome does not trigger automatic execution.
- [x] Current security/CSRF/rate limits/ownership before replay, including post-wait changes and merged source deletion.
- [x] No raw passwords/recoverable authentication credentials in idempotency persistence or snapshots; sensitive diagnostic values are redacted/body-free, with request debug logging disabled. Isolated fixture passwords remain in test source by design.
- [x] Quantity no key; actual variant reset/merge; A7 validated no-op; resulting item IDs authoritative at commit.
- [x] Selected domain inventory/voucher/uniqueness regressions and auth flows pass; excluded/deferred production behavior is preserved by scoped changes. Full-suite proof remains blocked as documented.
- [x] No wait deadline, cleanup/TTL/reuse, failure cache, automatic retry, external/distributed feature or new dependency added.
- [x] Capacity behavior measured/documented, not secretly changed through admission limits or pool/timeout overrides.

## 12. Release readiness and rollback proposal

This section is a later review gate, **not deployment authorization**. Before release, verify effective PostgreSQL/JDBC/Spring/Hikari/Nginx/client limits and write-primary routing; preserve no idempotency-specific deadline. Confirm live secret provisioning, shared verification keyring/version support across instances, migration compatibility, storage/index growth monitoring and sanitized diagnostics. Existing healthcheck timeouts are not request deadlines; DB_POOL variables are not proven Hikari bindings.

Additive schema can be reviewed separately from activation, but live migration/deployment requires the appropriate later authorization. Coordinate mandatory-key rollout and cart URL/body changes with consumers; no partial instance set where an old backend ignores keys or accepts unkeyed mixed updates. Rolling release must maintain one compatible scope/fingerprint/snapshot protocol and durable primary.

Rollback is not “drop the table and revert the binary”: an older backend may ignore keys and duplicate already-committed commands. Keep idempotency data and historical secrets/decoders; propose rollback only to a compatible protected build, or pause affected traffic under an explicitly approved operational plan. Do not implement a kill switch that silently bypasses protection. No destructive SQL, automatic downgrade or speculative recovery is part of this phase.

## 13. Completion and approval state

Implementation planning is complete as a documentation deliverable. No additional mandatory business/API/architecture decision was discovered while mapping files and tests. Existing approvals cover scope, methods/quantity URL, variant no-op, waiting, atomicity, F1 and replay; technical task decomposition does not reopen them. Detailed Java names/config binding and tests remain implementation choices within those contracts.

Known engineering readiness risks remain: baseline test-build failures must be measured, new rate-limit paths/test cleanup need correct wiring, historical verification material must persist, waiters consume pool capacity, storage grows without cleanup, and external effects remain unprotected. These have verification/release gates rather than silently added features.

**Implementation is ready for review; P7 remains incomplete because primary full-suite test compilation and one pre-existing catalog flow are blocked.** No deployment was performed or authorized. See the implementation report for commands, evidence and remaining prerequisites.
