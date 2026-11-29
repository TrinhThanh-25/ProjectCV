# Idempotency — testing plan

2026-11-23 · Approved verification matrix. Tests are now implemented; actual executed results and incomplete full-suite gates are in the [implementation report](idempotency-implementation-report.md). Parent: [Architecture Decision Report](idempotency-plan.md).

Work-package order and planned suite/file ownership are in the [implementation plan](idempotency-implementation-plan.md); this document remains the detailed verification matrix. The matrix remains a design checklist, not an assertion that every production scenario or the full suite passed.

## Preconditions and harness

Q1 recovery, key validation and media deferral are recorded in the architecture report. Plan six protected operations under approved Option 2: quantity-only PUT stays outside the engine and the new variant command is protected. A6 and A7 are closed; fresh same-target tests must assert the approved validated 200 no-op and unchanged quantity. See [cart command contract](cart-item-command-plan.md). Obtain implementation authorization before creating tests. Reuse existing JUnit/Spring/MockMvc/Testcontainers tooling and PostgreSQL test support. Current production compose uses PostgreSQL 17, development uses 18; target both for claim/isolation semantics. Do not substitute H2 or mocks for PostgreSQL unique waiting.

Concurrency tests must use independent connections/transactions and security contexts. Do not wrap an entire concurrent test in a single test-managed transaction. Use CountDownLatch, CyclicBarrier/Phaser, executor Futures and explicit transaction callbacks. Gates should pause the owner after insertion/before commit, and release it only after the contender entered the SQL wait. Observe pg_stat_activity/pg_locks from a third test connection with bounded assertion polling to prove wait state. Bounded test deadlines prevent a hung suite; they are not production waiting timeouts. Never use arbitrary Thread.sleep as synchronization or assume FIFO waiter order.

## Unit tests

- Key validation: missing/blank/multiple/combined/invalid/too-long values under the approved single-value, case-sensitive ASCII `[A-Za-z0-9._:-]`, 1–128 character contract; no silent key generation or normalization. Same textual key can exist in other scopes.
- Fingerprint fixture vectors: JSON whitespace/property order equivalent, typed numeric fields stable, all relevant path/query/body inputs covered, ordered arrays preserved, exact password/string bytes, B3 null/default equivalences. Mutable DB state never participates.
- HMAC/version dispatch: matching historical version/key; changed field mismatches; no sensitive raw input stored/logged; unknown/lost key/version fails closed. No automatic execution or secret fallback.
- Snapshot serializer: status/body/content type/Location, zero-byte 204 versus 200/null; allowlist excludes cookies/tokens/dynamic headers. Body bytes remain identical; no second serialization.
- Executor branches: win invokes callback once; conflict match invokes zero times; mismatch 409 invokes zero times; non-2xx/checked serialization exception forces rollback; unfinalized record cannot be accepted. Mocks prove control flow only, not transactions.

## Repository integration tests — PostgreSQL Testcontainers

- Unique scope across principal/operation/key, case-sensitive key contract, fingerprint length and valid completion checks.
- Same-key uncommitted INSERT blocks; committed predecessor makes DO NOTHING return empty; next SELECT sees winner. Explicitly reproduce single-statement snapshot trap as a regression fixture for the chosen two-statement design.
- Aborted predecessor releases key to same and different fingerprint contenders. Several waiters produce one winner per successful scope, not assumed FIFO.
- No separate reservation commit: another connection cannot see owner row before commit; rollback leaves no claim. Repository writes and JPA business writes roll back together, proving same connection/transaction manager.
- Enforce/verify READ_COMMITTED; reject ambient transaction entry and unsupported isolation usage. No implicit automatic retry on serialization/deadlock/cancellation.
- No automatic expiration: an old completed record continues to conflict and replay. No time-based deletion/reuse job registered. Tests must not introduce cleanup functionality.

## Service integration tests

- Password change: successful callback and 204 snapshot commit together. Same key replays without rechecking obsolete currentPassword or hashing/storing passwords again. Different payload same key 409; different key obeys normal current-password validation. Existing refresh sessions preserved.
- For each included non-auth route: validate PostgreSQL business effects and snapshot in one transaction. Checkout asserts exact order/payment/reservation/redemption/allocation counts, all rolled back after injected failure, and no duplicate effects on replay.
- Payment simulation remains a DB-only test, not evidence of gateway safety. Preserve PENDING/SUCCESS rules and current order/inventory semantics.
- Included address/review adapters and the separately keyed variant command: original ID/Location/content replay, one review constraint, variant-reset/merge behavior executed only once. Alter resource state after commit and prove replay is original bytes rather than reconstruction.
- Check read-only helpers join outer writable transaction; flush errors, checked exceptions, rollback-only inner failures and finalization exceptions produce no claim/business commit.
- Current regression tests must verify media routes remain outside the generic engine and retain current completion/expiration behavior. Future media idempotency tests belong to IDEM-FUTURE-07: demonstrate S3 non-atomicity, expired URLs and error-state/F1 reconciliation; do not implement them now or treat mocks as distributed exactly-once verification.

## API integration and response replay tests

- Mandatory key 400 only on protected routes; preserve unprotected/deferred behavior. Login/register continue creating sessions as before; refresh continues rotation/reuse detection; media initiation/completion/download accept no new mandatory key contract.
- First success and replay have identical application status/body/required headers. Original 201 Location, empty 200/204 and Content-Type verified byte-for-byte; dynamic security/transport headers handled separately.
- Same key changed request returns 409 using existing ApiError shape; validation/ownership/permission/authentication errors retain existing status precedence.
- DTO binding/validation failures do not claim; syntactically valid matching historical replay does not run current cart, password or voucher business validation.
- CORS preflight accepts Idempotency-Key; if client reads Location, approved exposure works. CSRF remains required on replay.
- Serialization occurs before commit; servlet output remains uncommitted until database commit. Test socket-write failure after commit does not remove snapshot or rerun operation.

## Deterministic concurrent request matrix

| Case | Synchronization / assertions |
| --- | --- |
| Same key/same inputs/commit | Pause R1 after claim, observe R2 waiting, release R1; one domain invocation, identical snapshots. |
| Same key/different inputs/commit | Same gates; R2 waits, then 409; winner unchanged. |
| Same key/same inputs/rollback | Force rollback after R2 waits; R2 executes and commits, no R1 business data. |
| Same key/different inputs/rollback | R2 becomes owner with its own fingerprint; no mismatch against aborted record. |
| Many waiters | Mix fingerprints; commit winner; all matches replay and others 409, no FIFO assertion. Repeat with aborted first owner. |
| Different keys/shared business resources | Independent claims, existing cart/inventory/voucher/order locks and constraints still enforce business rules. |
| Principal/operation separation | Same textual key under different scopes cannot disclose/overwrite another snapshot. |
| Two application instances | Separate application contexts/pools share Testcontainers DB and versions/secrets; one claim owner, cross-instance replay. |
| Permission changes while waiting | Revoke permission/account/ownership before release; waiter cannot replay protected data after post-wait check. |
| Deadlock/cancellation | Deterministic opposing test gates/database cancellation; victim rolls back, no automatic retry, no incomplete claim. |

## Failure and rollback tests

Inject failure at domain mutation, DTO construction, serialization, snapshot persistence, ORM flush and commit boundary. Assert each **confirmed rollback** leaves no claim and no protected business changes. A delayed subsequent request may claim normally; it is not an internally scheduled retry.

Separate commit-rejected versus commit-unknown tests. A deterministic transaction-manager fault hook can model (a) rollback then exception, and (b) actual commit then acknowledgment exception. Test-only hooks are not production fault injection or new infrastructure. For stronger driver-level verification later, interrupt a disposable connection around COMMIT with controlled gates; do not claim an arbitrary disconnect proves whether commit occurred. A new same-key request must resolve via authoritative row state, with no speculative domain invocation.

Model lost HTTP response after successful commit: discard original response, resend same key and assert no execution. Model query cancellation while waiting via pg_cancel_backend: R2 rolls back, R1 unaffected. Model proxy disconnect separately because it may not cancel DB work. Any test harness timeout is isolated from production contracts.

## Security and data tests

- Live JWT/account/permission checks, CSRF and ownership before replay; changed authorities after long wait; foreign principal/target cannot read snapshot or distinguish sensitive foreign record contents.
- Password/body/token/secret values absent from stored metadata, exceptions, logs, traces and diagnostics. HMAC key ID is present but secret absent.
- Required personal response data is only retained under reviewed access policy; headers audited for included routes; signed-URL/media replay is deferred under IDEM-FUTURE-07. No recoverable authentication credentials solely for replay.
- Key and body size cases obey existing/newly approved limits; do not invent caps in tests. Large review/cart snapshot capacity benchmarks record memory/database/index cost without changing acceptance semantics.
- Historical fingerprint/snapshot versions survive rolling deployment; unavailable verifier fails closed, no key reuse or implicit re-execution.

## Capacity and operational verification plan

Before rollout, read effective SHOW transaction_isolation, statement_timeout, lock_timeout, transaction_timeout and idle_in_transaction_session_timeout; resolved JDBC/Hikari/Spring settings; proxy/client/servlet limits. Capture no credentials. Confirm DB_POOL variable names actually bind before claiming configured capacity. Exercise duplicate floods with existing rate limits and a deliberately small pool; measure unrelated-request latency/acquisition failures. This documents approved unbounded-wait cost, not permission to add a limit.

Test restore/restart behavior against one coherent PostgreSQL backup, and document that lost historical commits after restore can invalidate prior guarantees. No external provider, cleanup, TTL, automatic retry, business-session deduplication or authentication replay feature is implemented by this plan.

## Split quantity/variant contract verification plan

- User-approved `PUT /api/me/cart/items/{itemId}/quantity` accepts only positive quantity, never switches variant, needs no key and produces no claim even if an optional header was supplied. Return existing CartResponse. Reject legacy variant-bearing mixed bodies as the proposed contract requires; verify POST add-item still accepts its original CartItemRequest and is unchanged.
- Variant POST accepts only targetProductVariantId; reject missing/non-positive target, quantity-bearing mixed body and absent/invalid/duplicate key. Fingerprint source path ID and target ID only, never current variant or client quantity. No mutable-state routing decision.
- Non-merge: source ID survives, quantity=1, source selection/addedAt retained. Merge: target ID survives, target selection/addedAt retained, target quantity=1, source deleted. Response sourceItemId/resultingItemId/merged must agree with its cart snapshot. Validate one-unit stock/eligible target before mutation; failed command rolls back both items and claim. No inventory reservation is added.
- Replay after source deletion and after later surviving-item edits returns original bytes and original resulting ID without domain lookup/stock validation; equivalent current authorization remains mandatory. Different key for deleted source gets 404, not alias recovery.
- Deterministic quantity/variant/add/delete/checkout races share existing Cart lock and unique cart/variant constraint; use gates, not sleeps. Different keys are independent; no expected-current-variant or business-version feature is added. Preserve cross-product/shop behavior and converter regrouping.
- Approved A7 fresh same-target command: validate current eligibility and stock for existing quantity, return 200 with source=result/merged=false, preserve quantity/selection/addedAt/identity, persist success snapshot, and do not reserve or merge. Ineligible/insufficient-current-quantity stock follows existing failure response and F1 rollback with no record. Assert same-key replay after later stock changes returns original bytes without entering this branch; current security still applies.
- Client contract fixtures: quantity URL migration from original item PUT to `/items/{itemId}/quantity` with no legacy fallback, variant payload rename, key reuse for same logical command, wrapper parsing, identity remap after merge, quantity follow-up against resultingItemId, stale replay followed by explicit current-cart GET. No automatic retry or client implementation occurs in this phase.

## Acceptance gates

All applicable cases pass deterministically on real PostgreSQL; one committed command/snapshot per scope; zero persisted failures/incomplete claims; no plaintext credentials; exact original snapshot after commit; security preserved; different-key invariants preserved. Report focused checks separately from full-suite status and retain existing unrelated test failures honestly. Passing planned tests is not claimed in this architecture phase.
