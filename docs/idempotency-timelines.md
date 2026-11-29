# Idempotency — concurrency and transaction timelines

2026-11-23 · Approved timelines, now implemented and exercised in disposable PostgreSQL tests. See [implementation report](idempotency-implementation-report.md). Parent: [Architecture Decision Report](idempotency-plan.md).

These timelines apply to six protected operations, including the explicit keyed variant command under approved Option 2. Quantity-only PUT, media and login/register/refresh stay outside the engine. A6 and A7 are closed; fresh same-target commands return validated 200 no-ops preserving quantity. The approved key is one case-sensitive ASCII value, 1–128 characters; invalid or duplicate values return 400 before a claim.

K means one `(principal, operationId, key)` scope; F1/F2 here mean request fingerprints, not the named F1 failure policy. Each request owns its own READ COMMITTED transaction, connection and security checks. No domain write locks precede the claim. INSERT uses ON CONFLICT DO NOTHING RETURNING; conflict retrieval uses a separate SELECT. Only completed 2xx snapshots can commit. HTTP writing occurs after commit.

## 1. Same key, same fingerprint; R1 commits

1. R1 authenticates/validates, begins T1 and inserts K/F1; row remains uncommitted.
2. R1 executes business callback. R2 authenticates/validates, begins T2 and attempts the same K; its insert waits on T1, without executing business logic.
3. R1 serializes status/body/headers, finalizes the row and commits T1. Business effects and snapshot become visible together.
4. R2's insert returns no row. A new SELECT sees K/F1 and the completed snapshot. R2 compares under stored version and rechecks current authorization.
5. R2 ends T2 and returns the original response; only R1 ran domain logic. Permission denial instead returns current 401/403/404 as appropriate without exposing snapshot.

Database: one committed K, one business command. R1/R2 receive identical persisted application status/body/required headers if both transports succeed; dynamic security/transport headers can differ.

## 2. Same key, different fingerprints; R1 commits

1. R1 inserts K/F1 and executes. R2 inserts K/F2 and waits; no early mismatch check required.
2. R1 finalizes and commits its 2xx snapshot.
3. R2's INSERT loses; separate SELECT loads F1. After applicable security checks, comparison detects F2 differs.
4. R2 executes no domain logic and returns 409 ApiError. No failure snapshot is inserted and the winning row is not changed.

Database: one business command, K/F1 unchanged. A later matching F1 request can replay.

## 3. Same key, same fingerprint; R1 rolls back

1. R1 inserts K/F1, makes tentative DB changes; R2 waits on the same insert.
2. R1 encounters a business/serialization/persistence failure and T1 rolls back, removing both claim and business changes. Sequences may retain gaps; these are not committed domain effects.
3. R2's pending INSERT can now succeed; it owns K/F1 and executes its own callback once.
4. R2 serializes/finalizes/commits and returns its success. If it fails, it also rolls back; there is no failure cache.

Database: no R1 effect; possibly R2's single committed command. R1 returns its existing error only after rollback is confirmed, or an infrastructure/unknown-outcome failure if confirmation is unavailable. R2's continuation is an incoming request, not an automatic retry of R1.

## 4. Same key, different fingerprints; R1 rolls back

1. T1 inserts K/F1. T2 attempts K/F2 and waits.
2. T1 rolls back. F1 was never committed and establishes no ownership.
3. T2's INSERT succeeds with F2. It executes according to its own current business inputs/validations.
4. T2 finalizes and commits its own response, or rolls back on failure.

No 409 is justified solely by R1's aborted F1. Database ultimately records F2 if R2 succeeds. Mutable domain state can still cause R2 to fail under ordinary rules.

## 5. Several waiters for one scope

1. R1 owns K; R2/R3/R4 wait in INSERT, each holding a transaction/connection.
2. If R1 commits, all surviving contenders eventually lose INSERT and read its completed row in separate statements. Matching requests replay; mismatches return 409.
3. If R1 rolls back, one contender wins the next insert; others remain subject to its commit/rollback. Winner order is not guaranteed FIFO.
4. A contender cancelled by infrastructure ends its own transaction; it does not cancel the owner or transfer an invented lease.

No automatic retry loop, polling, application wait deadline or PROCESSING reservation. Capacity cost grows with waiter count; latency and starvation have no fairness bound in this phase.

## 6. Commit succeeds but R1's response is lost

1. T1 commits business data and K/snapshot atomically.
2. Network failure, proxy timeout or process crash prevents HTTP delivery. The client has an unknown outcome, not proof of rollback.
3. A later authorized request uses the same K and inputs. INSERT conflicts with the committed row; fresh SELECT and comparison return original snapshot without domain execution.
4. Different key means a new independent operation; engine does not identify duplicate business intent across keys.

Database remains committed even if client saw 500/504/no response. Do not delete the record, reconstruct current resource state or automatically execute again.

## 7. Response serialization fails

1. R1 owns K and domain services produce tentative DB changes/DTO.
2. Full serializer fails before snapshot finalization/commit (including checked serialization error converted to rollback-triggering failure).
3. T1 rolls back business changes and K. No successful HTTP status/body was flushed to the socket.
4. R2, if waiting, can win insertion and execute. R1 receives existing safe error handling; no failure is persisted.

Media/S3 completion is deferred and is not a protected callback in current scope. This timeline guarantees PostgreSQL effects only; adding an external side effect later requires a separate review. Lazy-loading failure must occur inside this boundary, not after commit.

## 8. Database commit fails with confirmed rollback

1. R1 executes, serializes and finalizes snapshot; flush success alone is not commit.
2. Commit is rejected with a confirmed aborted transaction (e.g. a server-confirmed constraint/deadlock/serialization failure); the connection is rolled back/discarded as appropriate.
3. No K/business effects commit; R2 can claim after abort is resolved. No success response is emitted by R1.
4. R1 returns existing applicable safe error response. There is no automatic transaction retry; a new incoming request is distinct.

Do not classify every exception thrown from commit as confirmed rollback; see next timeline.

## 9. Database commit outcome unknown

1. R1 sends COMMIT. Network breaks before acknowledgment. Two possibilities: database committed both business and K; or transaction was aborted. Caller cannot choose from the HTTP error.
2. R1 returns only an infrastructure-safe error if transport is usable; never 2xx based on an unconfirmed outcome. No speculative retry/delete/compensation occurs.
3. R2/new request to the authoritative database inserts the same K. If old transaction remains active it waits. If committed it loses and replays; if aborted it wins and executes.
4. If database availability or historical fingerprint keys are unavailable, fail closed; no automatic recovery worker is added.

No split state (business committed without K) is allowed by the design. A split-brain database, lagging write replica or restoration losing previously acknowledged commits is outside this guarantee; preserve backups/restores consistently and do not promise durability beyond DB configuration.

## 10. Infrastructure interrupts a waiting request

1. R1 owns K; R2 waits inside INSERT.
2. Proxy/client timeout can close the HTTP connection without cancelling T2. If T2 continues, it later follows the normal insert/replay path and may even become owner if R1 rolls back.
3. A PostgreSQL statement timeout/cancel, JDBC disconnect or transaction cancellation instead causes T2 to fail/roll back. R1 continues independently unless its own infrastructure fails.
4. A disconnect during T2's later COMMIT has unknown outcome; use timeline 9. Never equate proxy 504 with rollback.

HTTP can be 504 from proxy, existing safe API error, or no delivered response. No new idempotency timeout status, bounded-wait timer or IN_PROGRESS rejection. Live timeout values must be verified before rollout; indefinite waiting end-to-end cannot be promised.

## 11. Application shutdown/crash

Before COMMIT, terminated connection causes DB rollback once detected; waiters resume after database resolution, not immediately at process death. During COMMIT, outcome can be unknown. After commit/before HTTP, persisted replay remains available from another app instance. No separately committed PROCESSING row needs cleanup. External side effects may remain orphaned; recovery is deferred.

## 12. Different principals, operations and keys

Same textual key under a different principal or operation is a different unique scope. Two different keys in the same operation execute independently and still compete for cart, order, inventory and voucher locks. No cross-key business-intent deduplication, no cross-principal snapshot disclosure, and no bypass of uniqueness/domain validation.

## 13. Variant merge and lost response

R1 claims K/source17/target42, locks Cart, validates target stock for one, merges into existing item29, sets target quantity=1, deletes source17 and serializes `{sourceItemId:17,resultingItemId:29,merged:true,cart:...}`. T1 commits snapshot and business changes together; HTTP is lost. R2 with the same key/source/target finds the committed snapshot **before** source lookup and replays original 200. It must not 404 because source17 was deleted. Current principal/permission/cart ownership checks still apply. A new key with source17 executes normal domain lookup and fails 404, rolling back its claim under F1.

## 14. Quantity edit racing a new variant command

`PUT /api/me/cart/items/{itemId}/quantity` has no claim and takes the existing Cart lock. Variant POST claims first and then waits for that lock if necessary. Once the lock is acquired, current state determines ordinary domain execution; no fingerprint field incorporates that mutable state. If target differs, preserve reset/merge semantics. If a preceding edit made target equal current variant, apply approved A7: validate current eligibility and stock for existing quantity, return 200 without mutation and persist the success snapshot. Validation failure instead rolls back under F1; same-key replay never reruns this check. No cross-key intent deduplication or version ordering is added.
