# Idempotency Key — consolidated Architecture Decision Report

2026-11-23 · Phase 2: Architecture Decision — finalized. Phase 3 [implementation plan](idempotency-implementation-plan.md) is prepared. **Implementation authorized and performed on 2026-11-23; release is not authorized.** See the [implementation report](idempotency-implementation-report.md) and [API guide](idempotency.md) for current evidence and blockers.

## 1. Authority and review outcome

The user's Consolidated Approvals & Final Architecture Review request supersedes the earlier authentication amendment where it settles waiting, failure handling, storage and retention. Password change remains approved; login, registration and refresh remain deferred. Other previously approved decisions remain unchanged.

The architecture is viable for protected PostgreSQL business operations. It does not guarantee exactly-once HTTP delivery or external effects. The user's latest confirmation authorizes recovery of Q1 from the original operation-by-operation review, subject to later exclusions: login/register/refresh and all media are deferred. This supersedes the earlier “missing Q1 artifact” finding. Preserve the original distinctions between recommended command protection and operations already protected by resource identity/state; do not add every POST, PUT or optional replay convenience.

The approved Option 2 now separates quantity-only PUT and an explicit keyed variant-change command. Six protected operations are in scope; quantity-only updates remain excluded. A6 is closed. [The split-command API proposal](cart-item-command-plan.md) specifies methods, DTOs, merge identity, current business behavior and compatibility. A7 is now approved: a fresh same-target command returns 200 without changing quantity, retaining existing eligibility/current-quantity stock validation.

Deliverables: [implementation plan](idempotency-implementation-plan.md), [timelines](idempotency-timelines.md), [mandatory technical risk review](idempotency-risk-review.md), [testing plan](idempotency-testing-plan.md), [cart command API proposal](cart-item-command-plan.md), and [deferred TODOs](../TODOlist.md#idempotency-key--deferred-features-and-future-improvements).

The original review below records the finalized design and its planning-time observations. Subsequent implementation follows the explicit P0–P7 authorization; real disposable PostgreSQL verification and current limitations are recorded in the implementation report. No live databases were queried or migrated. Existing unrelated working-tree changes were preserved.

## 2. Approved decisions A–J

| ID | Approved direction | Consequence |
| --- | --- | --- |
| A | Application boundary + reusable callback executor; evaluate TransactionTemplate | Enclose domain execution and response serialization before outer commit. |
| B | Shared idempotency package/module | Reusable engine, explicit endpoint adapters. |
| C | Versioned canonical request fingerprint | All relevant body/path/query inputs; no mutable DB state. |
| D | PostgreSQL atomic insert + unique constraint waiting | Contenders wait for transaction outcome, not default IN_PROGRESS rejection. |
| E | Single transaction | Claim, PostgreSQL business changes, fingerprint and snapshot commit/rollback together. |
| F | F1 success-only replay | No failure snapshots; protected non-2xx business outcomes roll back. |
| G | Minimal HTTP snapshot, Q5A | Original status, serialized body and required headers; no reconstruction from current resource. |
| H | Mandatory client-generated key, Q2A/Q3A | Scope `(authenticated principal, operationId, idempotencyKey)`; missing key 400; never silently generate one. |
| I | PostgreSQL only | Durable coordination across instances sharing the authoritative DB. |
| J | PostgreSQL atomicity only | No distributed/external exactly-once guarantee. |

Also approved: no application-level idempotency waiting timeout; no cleanup, TTL, automatic expiry or expiration-based key reuse; no automatic retry; committed fingerprint mismatch 409; rollback does not retain fingerprint ownership; different keys are independent logical operations subject to domain invariants; current authentication/authorization before replay. Do not reopen these decisions.

## 3. Final scope consolidation

### Included — current approved generic-key routes

These are recovered from the original review plus the user's confirmation, not a new blanket inclusion of recommended endpoints. Stable operationId spelling remains a technical registry choice.

| Endpoint | Proposed stable operationId | Complete request fingerprint inputs | Original success snapshot / rationale |
| --- | --- | --- | --- |
| `POST /api/me/cart/checkout` | `cart.checkout.v1` | addressId, paymentMethod | 200 CartResponse. Coordinates checkout/orders/payments/reservations/redemptions and lost-response recovery. Do not fingerprint mutable cart contents or selected vouchers. |
| `POST /api/me/orders/{orderId}/pay` | `orders.pay.v1` | orderId; no body fields | 200 empty response. Current DB-only payment simulation; gateway integration remains deferred and is not covered by this guarantee. |
| `POST /api/me/addresses` | `addresses.create.v1` | recipientName, recipientPhone, addressText, normalized isDefault | 201 AddressResponse plus Location. Prevent duplicate address creation; retain original response subject to current authorization. |
| `POST /api/me/orders/{orderId}/items/{orderItemId}/review` | `reviews.create.v1` | orderId, orderItemId, rating, comment, ordered normalized imageIds | 200 ReviewResponse. Keep one-review-per-order-item uniqueness as protection across different keys. |
| `PUT /api/auth/password` | `auth.change-password.v1` | currentPassword, newPassword via keyed fingerprint; never retain passwords | 204 empty response. Replay original success without rerunning obsolete current-password validation. Preserve current sessions/password policy. |
| Recommended new `POST /api/me/cart/items/{itemId}/change-variant` | `cart.item.change-variant.v1` | source itemId, targetProductVariantId only | 200 ChangeCartItemVariantResponse: sourceItemId, resultingItemId, merged, cart. Preserve actual-change reset to 1 and merge target identity. Approved A7: same-target 200 no-op with existing validation. |

Mandatory approved key validation applies to these routes only. The five existing routes and planned sixth command are compatible with F1 and PostgreSQL-only atomicity; the new command is a proposal, not an existing implementation. Payment must be re-reviewed before replacing simulation with a real gateway. Referencing already-completed images in a review does not turn review creation into a media/S3 operation.

### Approved separation — quantity versus variant

Option 2 is approved. The user approved `PUT /api/me/cart/items/{itemId}/quantity` for absolute quantity only, request `{quantity}`, existing 200 CartResponse, no mandatory key or engine record. Recommend a new `POST /api/me/cart/items/{itemId}/change-variant`, request `{targetProductVariantId}`, mandatory key, 200 response identifying both source and surviving item plus cart snapshot. Actual variant changes preserve quantity reset=1, merge into existing target with target selection/addedAt retained, owned cart lookup, eligible target/stock validation and Cart locking.

Read [cart-item-command-plan.md](cart-item-command-plan.md) for full request/response contracts and alternatives. The old mixed PUT body is not wire-compatible: quantity clients must move from the original item PUT URL to `/items/{itemId}/quantity`, while variant clients move to the new command and handle resultingItemId after merges. Do not silently ignore old variant fields or keep an unkeyed legacy mutation bypass. The new quantity route rejects mixed bodies with the proposed 400 validation contract; the original mixed URL is not retained as an alias or fallback; no release date, support window or parallel legacy guarantee is invented. Add-item POST keeps its existing DTO/semantics.

A6 is closed; quantity-only requests are not broadened into key scope. A7 is closed: a fresh same-target command validates existing eligibility/stock for current quantity, then returns 200 with unchanged quantity/selection/identity and merged=false; ordinary same-key replay is already settled and must occur before source existence/current-state business checks.

### Explicitly deferred — preserve existing behavior

| Endpoint | Reason / owner |
| --- | --- |
| `POST /api/auth/login` | Preserve login/refresh-session creation; secure credential replay future work. IDEM-AUTH-LOGIN. |
| `POST /api/auth/register` | Preserve registration/username uniqueness; secure lost-response recovery future work. IDEM-AUTH-REGISTER. |
| `POST /api/auth/refresh` | Preserve single-use rotation, locking, reuse detection and revocation. IDEM-AUTH-REFRESH. |
| `POST /api/image-uploads` | Expiring presigned upload URL in original response; permanent replay/sensitive capability concerns. IDEM-FUTURE-07. |
| `POST /api/image-uploads/{imageId}/complete` | Expiring download URL, external S3 copy/delete and EXPIRED error-state commit conflict with F1. IDEM-FUTURE-07. |
| `GET /api/images/{imageId}/download` | No generic key: read/URL-generation operation. Any future media replay/URL redesign is part of IDEM-FUTURE-07, not current scope. |

Media deferral is approved, not conditional. Do not change upload ownership, completion locking, expiration/noRollbackFor or staging cleanup as part of generic idempotency.

### Excluded — preserve original no-key decisions

| Endpoint(s) | Why no generic Idempotency Key |
| --- | --- |
| `POST /api/me/cart/items` | Absolute quantity upsert under cart lock; not incremental addition. |
| `PUT /api/me/cart/items/{itemId}/quantity` — user-approved quantity-only route | Absolute assignment using quantity-only DTO; no generic key. Variant changes move to the explicit command. |
| `DELETE /api/me/cart/items/{itemId}` | Removes one identified item; retry cannot delete another ID. |
| `PUT /api/me/cart/items/{itemId}/selection`, `PUT /api/me/cart/selection` | Boolean assignment, not toggling. A snapshot/version ordering feature is not added. |
| `PUT` / `DELETE /api/me/cart/platform-voucher`; `PUT` / `DELETE /api/me/cart/shops/{shopId}/voucher` | Set/clear voucher selection under cart lock, no redemption/consumption. |
| `POST` / `DELETE /api/me/wishlist/products/{productId}` | Ensure-present/absent membership with user locking and uniqueness. |
| `POST` / `DELETE /api/me/followed-shops/{shopId}` | Ensure-present/absent membership with user locking and uniqueness. |
| `POST /api/me/orders/{orderId}/confirm-receipt` | Locked COMPLETED transition already returns 204 on repetition and avoids another stock reduction. |
| `PUT /api/me` | Updates existing profile; retain optimistic protection. |
| `PUT` / `DELETE /api/me/addresses/{addressId}` | Mutates/deletes identified address under existing default-address locking. |
| `PUT /api/me/orders/{orderId}/items/{orderItemId}/review` | Replaces fields on existing review, with optimistic protection. |
| `POST /api/auth/logout`, `POST /api/auth/logout-others`, `DELETE /api/auth/sessions/{sessionId}` | Existing revocation behavior remains; no key requirement or new session-snapshot cutoff semantics. |
| All 22 mapped GET endpoints | Reads/calculations/read-credential issuance; no key. Lazy cart creation already deduplicates by user identity/locking. |
| OAuth initiation/callback and refresh-session cleanup | Preserve protocol-specific state/code checks and naturally repeat-safe cleanup; no generic key integration. |

Internal createCheckout/saveOrder/saveOrderItems/createPendingPayment/reserveStock/voucher-redemption/allocation calls participate in the protected parent command; no independent HTTP key, nested executor or separate transaction per helper. Receipt's reduceStock remains protected by its existing state transition. Locks/unique constraints remain mandatory. No admin, webhook, refund, shipment-creation, automatic retry or cross-key intent-deduplication feature is added.

### Approved key validation contract

Header name: `Idempotency-Key` (HTTP header-name matching remains case-insensitive). Its **value is case-sensitive**. Exactly one value, length 1–128 ASCII characters. The user's approval of the recommendation includes allowed characters `[A-Za-z0-9._:-]`; random UUIDs are encouraged, not mandatory. Missing, blank, overlength, non-ASCII, invalid characters, duplicate field occurrences or comma-combined multiple values return 400 using existing ApiError. No silent generation, case folding or application-level trimming. Parse normal HTTP transport whitespace according to the server's header parser; do not claim to distinguish original wire whitespace after parsing. Keys are opaque, scoped to immutable principal ID and operationId, and are not authentication credentials.

The registry carries each included route's guard, normalized inputs, success serializer and required headers. Future adapters require explicit scope approval; do not register media/auth deferrals or excluded routes through annotation scanning of all POST/PUT endpoints.

## 4. Proposed design — no implementation artifacts

### Architecture diagram

```mermaid
flowchart TD
    C[Client key] --> S[Authentication, CSRF, rate limits]
    S --> A[Application adapter: permissions and syntax]
    A --> E[Reusable callback executor]
    E --> T[Single READ COMMITTED transaction]
    T --> I[Atomic INSERT with unique scope]
    I -->|claim won| D[Domain services join transaction]
    I -->|conflict after waiting| R[Separate SELECT and fingerprint comparison]
    R -->|match and current authorization| P[Persisted snapshot]
    R -->|mismatch| X[409 after transaction ends]
    D --> J[Build DTO and serialize complete HTTP snapshot]
    J --> W[Finalize snapshot and flush]
    W --> K[Commit]
    P --> K
    K --> H[Write committed bytes to HTTP]
    T -->|failure| B[Rollback claim and PostgreSQL changes]
```

### Claim and replay algorithm

Before domain write locks, start the executor's transaction at READ COMMITTED. Attempt an INSERT with a non-deferrable unique scope, ON CONFLICT DO NOTHING and RETURNING id. An inserted ID means this transaction owns execution. A conflict means a **separate subsequent SELECT statement** must load the committed snapshot. Do not use a single CTE combining INSERT and fallback SELECT: that statement snapshot can predate the conflicting commit. A waiting insert can decline insertion because of a row not visible to its original snapshot. [PostgreSQL isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [unique-index waiting](https://www.postgresql.org/docs/17/index-unique-checks.html).

If R1 rolls back, a contender may insert with its own fingerprint, including a different one. If R1 commits, compare against that committed fingerprint. Several waiters have no FIFO guarantee. No polling, automatic retry, lease or takeover is required. With no cleanup/deletion, a missing or incomplete row after a conflict is an integrity fault: fail closed rather than execute again.

On replay, select the stored fingerprint version and HMAC key ID, encode incoming inputs under that version and compare. Recheck account/permissions and route ownership after long waits before exposing a snapshot. Authorization reads must not acquire domain write locks before claiming. Denial leaves the original record intact. No child service may recursively invoke the executor.

### Proposed schema (logical design, not a Flyway migration)

| Column | Proposed type / constraint |
| --- | --- |
| id | bigint generated identity primary key |
| principal_id | bigint NOT NULL; immutable user ID, never username |
| operation_id | text NOT NULL; stable registry identifier |
| idempotency_key | text NOT NULL; case-sensitive exact equality; approved length/format enforced |
| fingerprint_version | integer NOT NULL |
| fingerprint_key_id | text NOT NULL; identifier, not secret |
| request_fingerprint | bytea NOT NULL; proposed HMAC-SHA-256 with length=32 |
| response_status | smallint, nullable only before finalization; completed 200–299 |
| response_body | bytea, nullable only before finalization; zero bytes for empty response |
| response_headers | jsonb, allowlisted multi-value headers, required at finalization |
| snapshot_version | integer required at finalization |
| created_at / completed_at | timestamptz; completion timestamp required at finalization |

Unique constraint/index `(principal_id, operation_id, idempotency_key)`, non-deferrable and deterministic case-sensitive comparison. No duplicate scope index, expiration index, expiry column or cleanup job. A check requires either all response fields incomplete or a complete valid 2xx snapshot. The executor must additionally refuse commit if finalization is missing: the check alone cannot forbid a wholly incomplete row. Repository API stays internal; tests enforce no committed incomplete claims. A committed incomplete record is never a lease to steal.

An incomplete claim exists only in the uncommitted owner transaction; this is not a separate PROCESSING reservation. Do not cascade-delete snapshots with users: it would undermine retention/key-reuse guarantees. Future account deletion/privacy behavior needs a separate policy. Preserve historical fingerprint/snapshot readers and HMAC verification keys while records exist. No new encryption infrastructure is introduced here.

### Component and file structure

Proposed `com.example.demo.idempotency` package:

- `application`: IdempotencyExecutor, ProtectedOperation, OperationRegistry.
- `fingerprint`: CanonicalRequestEncoder, FingerprintService, version dispatch.
- `persistence`: IdempotencyRecordRepository using transaction-bound native SQL.
- `response`: HttpResponseSnapshot, SnapshotSerializer, ReplayHeaderPolicy.
- `exception`: invalid-key, fingerprint-mismatch and integrity exceptions.

Endpoint-specific application adapters cover the six approved protected operations in auth/cart/order/user/review, including the proposed explicit variant-change route. Media and quantity-only PUT have no engine adapter; the same-target branch follows approved A7. They supply canonical inputs, current authorization checks, callback and response mapping. No generic caching filter after a controller has already committed.

### TransactionTemplate evaluation and boundary

Recommend TransactionTemplate using the existing JPA transaction manager, explicit READ_COMMITTED and REQUIRED domain participation. Reject an ambient transaction at the public HTTP executor entry; otherwise REQUIRED can join an outer transaction and return before the true commit. This boundary assertion is not REQUIRES_NEW. Native SQL should use the same transaction-bound EntityManager/connection. If JDBC is selected, prove participation in that same JpaTransactionManager/data source, not an independent connection. [Spring programmatic transactions](https://docs.spring.io/spring-framework/reference/data-access/transaction/programmatic.html), [JpaTransactionManager](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/JpaTransactionManager.html).

Sequence: domain callback → endpoint DTO/status/headers → full serialization → verify 2xx → finalize snapshot → flush all pending ORM work → commit → return immutable bytes → HTTP write. Flush is not commit. Read-only helpers join the writable outer transaction. Exceptions escape the callback; wrap checked serialization failures in rollback-triggering exceptions or explicitly mark rollback and throw. Never return an error ResponseEntity from the transaction callback and accidentally commit.

Current default REQUIRED services can join this outer transaction. No explicit application-defined second transaction manager/data source, REQUIRES_NEW, manual JDBC commit or async domain/message publishing was found. This is source evidence, not runtime proof: future tests must verify actual beans/enlistment. Login's explicit REPEATABLE_READ is deferred. Refresh and image-completion noRollbackFor exceptions remain outside the engine under approved deferrals; no rollback-policy adjustment is needed for current scope.

## 5. Canonical request fingerprint

Use a typed, version-tagged operation input containing immutable principal ID, operationId and every relevant path/query/body field. Encode deterministically then use a keyed digest. Prefer HMAC-SHA-256 uniformly, especially for passwords/low-entropy PII. Store digest, key identifier and protocol version only; secret material remains outside records/logs. Constant-time comparison and stable version dispatch are implementation details.

JSON property order and whitespace must not affect fingerprints. Typed integer representation is stable. Preserve string contents unless business semantics already normalize them: no trimming passwords/comments/names or Unicode transformation. Preserve image-array order. Optional/null/default equivalences need explicit operation mappings (B3 below). Avoid DTO toString, unordered maps or raw JSON hashing. The audit found no business query parameters on included routes; newly protected routes need a fresh input inventory.

Never include cart contents, prices, inventory, selected-voucher DB state, current password hash or other mutable state. Checkout only receives addressId/paymentMethod; do not invent cartId/voucherId request fields. Existing resource values can change while the original command is still the same. If future approved DTOs accept voucherId, cartId or variantId, include those actual inputs.

Password inputs are transiently available to validate/fingerprint; never persist plaintext current/new passwords, request bodies, password hashes or recoverable authentication credentials for replay. Historical HMAC keys and canonicalizers must remain available without cleanup; if an old key/version is unavailable, fail closed rather than execute again. Retaining verification material and restricting snapshot access are implementation security requirements; requesting destructive key retirement or changed historical replay would require separate approval.

## 6. HTTP response replay

Persist original application status, fully serialized uncompressed body bytes and required headers before commit. Use current endpoint JSON configuration and explicit DTOs, not JPA entities/proxies. Write stored bytes directly without another MVC JSON serialization. Distinguish empty 200, empty 204 and JSON null.

Recommended header allowlist: Content-Type where a representation exists, original relative Location for creation, and Cache-Control/Content-Language only if required by that endpoint. Store value lists. Exclude Set-Cookie, Authorization, CSRF credentials, Date, Server, hop-by-hop/transfer headers, request/trace IDs and Content-Length. Current CORS/security/transport headers may still be generated per request. No replay-indicator header is required. Sensitive URLs in bodies cannot simply be stripped without violating Q5A.

Replay original AddressResponse/ReviewResponse/CartResponse, even if current resource data differs, subject to current authorization. No rebuilding or refreshing links. Indefinite snapshots can be stale. Snapshot hard-size limits are not approved: review text and cart size can be large; a new rejection cap/error contract needs approval. Preserve old snapshot formats across deployments.

## 7. F1 failure policy and exceptions

| Failure class | Database state | HTTP / subsequent request |
| --- | --- | --- |
| Syntax/DTO/security failure before claim | No claim/business execution | Existing validation/security response; missing mandatory key 400. No failure snapshot. |
| Business failure in callback | Throw and roll back claim/business changes | Existing ApiError mapping; later request may claim. |
| Serialization/snapshot write/flush failure | Roll back all protected DB work | Safe 500 or existing applicable conflict; no automatic retry. |
| Confirmed commit rejection/rollback | No business/completion commit | Existing safe error mapping; later incoming request can execute. |
| Unknown COMMIT outcome | Could be committed or rolled back | Do not infer from 500, delete a record or automatically retry. Later same-key request waits/replays/claims using authoritative DB state. |
| Commit succeeded, response/socket/filter later fails | Both business and snapshot remain committed | Client may see no response or error; matching authorized request replays. |
| Waiting query cancelled / infrastructure failure | R2 rolls back its transaction; R1 independent | No custom timeout/IN_PROGRESS error; preserve existing handling. Proxy can return 504 or no API body. |
| Committed fingerprint mismatch | Winner unchanged; no domain execution | 409 ApiError; no failure record. |

GlobalExceptionHandler currently maps business validation→400, conflict→409, missing resource→404, integrity/optimistic conflict→409, generic failure→500. Preserve security 401/403/429 and safe error details. Do not translate every integrity error to fingerprint mismatch. Ensure checked exceptions roll back; do not catch domain exceptions inside the transaction and return a non-2xx result that commits. Deadlock/SQLState-specific new error contracts are not introduced.

F1's non-2xx rule governs the protected business result before commit. A proxy can return 504 after DB commit; network failure cannot undo a committed transaction. This design cannot guarantee that every end-to-end non-2xx means rollback. It does guarantee that a deliberate protected non-2xx business outcome is not committed.

## 8. Existing-code technical checks

| Area | Evidence and consequence |
| --- | --- |
| Transactions | CartService.checkout calls CheckoutService, order/items/payment/redemption/allocation/inventory services using JPA. Current service transaction returns before MVC serialization; the new outer application transaction is required. |
| Locking | Checkout: cart, capped platform voucher, sorted capped shop vouchers, user allocation, sorted inventory. Receipt: order then sorted inventory. Missing-cart creation also locks User. Claim must precede domain write locks; no nested executor. |
| Constraints | Preserve cart/variant, review/order-item, membership, redemption, username uniqueness; inventory checks; users/reviews optimistic versions. Different keys remain subject to them. |
| Security | CustomJwtAuthenticationConverter reloads account/authorities. Controllers check permissions; service getters check ownership. Replay must retain equivalent security, including post-wait checks; keys do not authenticate. |
| S3 | Completion HEAD/GET/COPY occurs inside DB flow; staging DELETE afterCommit logs failures. Copy is not rollbackable. Upload URL generation is local signing, not object upload, but returned URLs are bearer capabilities. |
| Other effects | Review/profile validate existing DB image references; no new upload. Payment only simulates SUCCESS; gateway providers are unimplemented. No current broker writer found. |
| Rollback exceptions | Refresh noRollbackFor intentionally commits revocation; excluded. Completion noRollbackFor commits EXPIRED and schedules deletion, conflicting with F1 if included unchanged. |
| Versions | Production compose PostgreSQL 17; development PostgreSQL 18-alpine. Test relevant versions; no live runtime verification claimed. |
| CORS | Allowed headers * supports future Idempotency-Key request. Only Retry-After exposed now; cross-origin reading of required Location must be addressed during integration. |

### Existing timeout and capacity check

| Layer | Observed configuration / documented default | Consequence |
| --- | --- | --- |
| PostgreSQL | No project lock/statement/transaction/idle-in-transaction timeout settings found. Standard defaults are 0 (disabled); actual server/role overrides unqueried. | Deadlock cancellation still possible. Verify effective READ COMMITTED/timeouts before rollout; add no idempotency-specific deadline. [PostgreSQL settings](https://www.postgresql.org/docs/17/runtime-config-client.html). |
| JDBC | No project query/socket timeout found; externally supplied DB_URL may differ. Documented connectTimeout 10s, socketTimeout 0. | Connect versus query waiting differ; connection loss during commit can be ambiguous. [pgJDBC](https://jdbc.postgresql.org/documentation/use/). |
| Spring | No relevant explicit transaction timeout found. | Do not add custom idempotency timeout. Infrastructure cancellation can still terminate work. |
| Hikari | No explicit Hikari binding found. Compose passes DB_POOL_MAX_SIZE=10 / DB_POOL_MIN_IDLE=2, but no project property/code consumes these as Hikari settings. Documented default acquisition timeout 30s, max pool 10; actual runtime unverified. | Pool acquisition timeout does not cancel a query already holding a connection. [HikariCP](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby). |
| Nginx | No proxy timeout overrides in nginx.conf. Default proxy_read_timeout 60s between reads. | Waiting can exceed proxy lifetime while backend continues. [Nginx](https://nginx.org/en/docs/http/ngx_http_proxy_module.html#proxy_read_timeout). |
| Client/servlet/shutdown | No idempotency-aware frontend AbortController timeout policy found. Browser/network/container limits and shutdown grace unmeasured; compose healthchecks are not request deadlines. | Indefinite end-to-end waiting is not guaranteed. Disconnect is not proof of cancellation/rollback. |

R1 plus nine waiters can occupy a nominal ten-connection pool. Authentication itself needs DB access, so unrelated requests can fail too. Preserve existing rate limits; observe waits/pool/thread usage and capacity-test. No new bounded wait, admission limit, worker or heartbeat scheme is approved. SDK/transport behavior outside the engine does not establish distributed safety; add no retry here.

## 9. Final approval checklist

### Category A — no outstanding mandatory approvals

Q1, key validation, media deferral, A6 split operations, the quantity `/quantity` route and A7 same-target behavior are settled. **No further mandatory business, API-contract or architectural approval is required for the approved scope.** Subsequent explicit P0–P7 authorization covers implementation; release still requires separate authorization.

Approved A7: when a fresh command targets the current variant, retain quantity, selection, addedAt and item ID. Under the existing Cart lock, validate current variant eligibility and stock for the existing quantity. On success, return 200 with sourceItemId=resultingItemId, merged=false and cart; persist the success snapshot atomically. Validation failure follows existing error handling and F1 rollback, with no failure record. No one-unit reset, merge, inventory reservation or target-equals-current rejection is introduced. Same-key committed replay skips domain revalidation and returns its original authorized snapshot.

The core architecture, endpoint scope, waiting/atomicity/failure/replay guarantees and split-command business branches are now consistent. Proposed Java names and implementation mechanics remain Category B details. Future scope changes, new legacy support windows, rejection caps, destructive historical-key retirement or external integrations would require separate approval if proposed; none is introduced by finalizing this plan. See [cart command contract](cart-item-command-plan.md#8-additional-approval-review).

### Category B — implementation decisions

- TransactionTemplate, no-ambient-transaction boundary, READ_COMMITTED, existing JPA manager; no REQUIRES_NEW.
- Atomic INSERT then separate SELECT; internal persistence API, finalization invariant and no nested executor.
- **B3 — Canonical equivalence matrix:** use current domain-effective DTO values: isDefault omitted/null maps to false; imageIds omitted/null/empty maps to empty where existing service treats them equally. Preserve image order and exact strings. Raw-presence hashing (more false conflicts) or additional trimming/sorting (can alter intent) is not recommended. This applies the already-approved semantic-equivalence rule and needs no new approval unless a concrete contrary approved operation contract is discovered.
- **B4 — Security lifecycle:** retain historical HMAC verification material/decoders while records remain; restrict DB/backups/secrets, sanitize logs, fail closed for unavailable historical keys. Algorithm/provider and constant-time comparison are implementation details. Destruction of old keys at the cost of replay availability or redesign of sensitive responses would require approval if proposed; neither is introduced here. Existing deployment protection must be assessed before rollout; no new secret infrastructure is authorized in this phase.
- Raw-byte snapshot replay, allowlisted headers, flush ordering, checked-exception rollback.
- Existing ApiError/security precedence; no new infrastructure-timeout status or automatic execution retry.
- Operation-specific permission/ownership checks including after waiting, deterministic tests and sanitized diagnostics.

### Category C — already approved

- [x] A–J; F1; Q2A–Q5A/Q7A; wait through commit/rollback, mismatch against committed fingerprint only.
- [x] No custom waiting timeout, cleanup/TTL/reuse, separately committed PROCESSING reservation or automatic retry.
- [x] Different keys independent; retain business constraints and locks.
- [x] PostgreSQL-only guarantee; no external exactly-once claim.
- [x] Six protected operations: five prior routes plus explicit variant-change command under approved Option 2. User-approved quantity-only `PUT /api/me/cart/items/{itemId}/quantity` remains unkeyed; original mixed URL is not reused. A6 and A7 closed; same-target commands are validated 200 no-ops preserving quantity.
- [x] Single case-sensitive ASCII key, 1–128 characters, approved alphabet; missing/invalid/duplicate values 400.
- [x] Password generic keys approved; login/register/refresh and media deferred, behavior preserved.
- [x] Explicit subsequent P0–P7 implementation authorization received and executed; deployment remains unauthorized.

### Category D — deferred

Business/checkout identity across keys; external payment/S3/API/broker idempotency/outbox/reconciliation; configurable wait/cancellation; cleanup/retention/reuse; failure-specific replay; automatic retry/unknown-outcome recovery; login/register/refresh idempotency; media-specific idempotency (IDEM-FUTURE-07). Owning TODO entries carry requirements and priority, with broader backlog cross-references.

### Residual risks and stopping point

Unbounded connection/worker consumption, proxy failures, permanent PII/storage growth, old HMAC/schema compatibility, unknown commit outcomes and external side effects remain documented limitations. See [risk review](idempotency-risk-review.md) for all mandatory checks and [testing plan](idempotency-testing-plan.md) for verification gates.

**The architecture and six-operation scope are finalized; the [implementation plan](idempotency-implementation-plan.md) is prepared. No additional mandatory business/API/architectural approvals remain.** Q1, key format, media deferral, split-operation decision, quantity route and A7 same-target no-op are closed. The subsequent explicit P0–P7 authorization has been executed; see the implementation report for verified gates and outstanding P7 release blockers. No production deployment is authorized.

## 10. Source evidence map

These links identify the reviewed current implementation, not feature implementation changes:

| Finding | Source |
| --- | --- |
| Checkout transaction, shared-resource locks and cart response | [CartServiceImpl](../src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java), [CheckoutServiceImpl](../src/main/java/com/example/demo/order/service/impl/CheckoutServiceImpl.java) |
| Payment simulation and receipt terminal-state protection | [PaymentServiceImpl](../src/main/java/com/example/demo/payment/service/impl/PaymentServiceImpl.java), [OrderServiceImpl](../src/main/java/com/example/demo/order/service/impl/OrderServiceImpl.java) |
| Variant-change state-dependent update | [CartItemServiceImpl](../src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java) |
| Password/optimistic update and current auth | [UserServiceImpl](../src/main/java/com/example/demo/user/service/impl/UserServiceImpl.java), [CustomJwtAuthenticationConverter](../src/main/java/com/example/demo/auth/security/CustomJwtAuthenticationConverter.java), [SecurityConfig](../src/main/java/com/example/demo/auth/config/SecurityConfig.java) |
| Refresh reuse detection/noRollbackFor | [RefreshTokenServiceImpl](../src/main/java/com/example/demo/auth/service/impl/RefreshTokenServiceImpl.java) |
| Expiration/noRollbackFor, external storage and signed responses | [ImageUploadServiceImpl](../src/main/java/com/example/demo/media/service/impl/ImageUploadServiceImpl.java), [S3StorageServiceImpl](../src/main/java/com/example/demo/storage/service/impl/S3StorageServiceImpl.java) |
| Address/review inputs and response data | [AddressRequest](../src/main/java/com/example/demo/user/dto/request/AddressRequest.java), [ReviewRequest](../src/main/java/com/example/demo/engagement/dto/request/ReviewRequest.java), [ReviewServiceImpl](../src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java) |
| HTTP exception contract | [GlobalExceptionHandler](../src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java) |
| Infrastructure settings | [application.properties](../src/main/resources/application.properties), [production properties](../src/main/resources/application-prod.properties), [production compose](../compose.prod.yml), [development compose](../compose.dev.yml), [Nginx](../nginx.conf), [pom.xml](../pom.xml) |
