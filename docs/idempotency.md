# Idempotency Key API and operating guide

Implemented 2026-11-23 under explicit P0–P7 authorization. See the [implementation report](idempotency-implementation-report.md) for executed verification and release blockers. This guide is not deployment authorization.

## Protected API contract

Send exactly one `Idempotency-Key` header on each of these routes:

| Method and path | Original committed success |
| --- | --- |
| POST /api/me/cart/checkout | 200 CartResponse |
| POST /api/me/orders/{orderId}/pay | 200, empty body; payment is a DB simulation |
| POST /api/me/addresses | 201 AddressResponse and original relative Location |
| POST /api/me/orders/{orderId}/items/{orderItemId}/review | 200 ReviewResponse |
| PUT /api/auth/password | 204, empty body |
| POST /api/me/cart/items/{itemId}/change-variant | 200 sourceItemId, resultingItemId, merged, cart |

The value is case-sensitive and matches `[A-Za-z0-9._:-]{1,128}`. Missing, invalid, duplicate and comma-combined values return 400; no trimming or server key generation occurs. Authentication, permissions, CSRF and rate limits still apply. Keys are scoped by immutable authenticated user ID and stable operation ID. Path IDs belong to the fingerprint, so reusing a key within the same operation for another resource produces 409 after a prior success.

Use one client-generated opaque key for one logical command. Retain that key and the original input when resolving a lost response. A different key represents an independent command; it does not deduplicate the same checkout intent. The backend does not automatically retry. Do not put passwords, tokens, email addresses or other sensitive data in key values.

A matching successful committed request returns the original status, body bytes and required headers without reexecuting business logic. It can return a historical snapshot after resources change or disappear. Fetch current state separately when needed. Matching checks use the stored fingerprint version and historical HMAC key. A committed fingerprint mismatch returns 409. Failed or rolled-back commands leave no record and do not reserve the key or its fingerprint.

Only successful PostgreSQL transactions are retained. A safe error or network disconnect does not prove rollback: a commit acknowledgment can be lost after commit. A later same-key request resolves against the authoritative database. Current account/permission/ownership authorization is checked again after database waiting before returning data; this is a check at that point, not atomic delivery-time revocation.

## Cart client migration

The original mixed `PUT /api/me/cart/items/{itemId}` is removed, with no fallback alias.

Quantity: `PUT /api/me/cart/items/{itemId}/quantity`, body `{"quantity":3}`, returns CartResponse. It sets the absolute quantity and does not require or process an Idempotency Key. Variant fields and other unexpected fields are rejected.

Variant: `POST /api/me/cart/items/{itemId}/change-variant`, body `{"targetProductVariantId":123}`, requires a key. It rejects quantity/selection overrides and returns:

```json
{
  "sourceItemId": 10,
  "resultingItemId": 20,
  "merged": true,
  "cart": {}
}
```

`cart` is the full CartResponse at commit. If merged, the existing target survives with its ID, selection and addedAt; the source is deleted and quantity resets to one. Otherwise the source identity/selection/addedAt survives and quantity resets to one. A fresh command targeting the current variant validates current eligibility and stock for the existing quantity, then succeeds without changing quantity. Failed validation rolls back. Successful replay does not rerun these mutable validations and works after source deletion. Use resultingItemId for subsequent quantity edits. POST add-item retains its original absolute-upsert CartItemRequest contract.

Both Postman collections contain migrated examples and an `idempotencyKey` variable. Change it for a new logical command and retain it for a repeat of that command. They do not generate keys on resend or install retry scripts. The checked-in frontend cart.js is empty; external consumers must implement this migration.

## Fingerprint secret provisioning

Startup requires independent HMAC verification material, without a JWT-secret fallback. The Compose files require an externally supplied `IDEMPOTENCY_FINGERPRINT_KEY_V1`, Base64 encoding at least 32 cryptographically random bytes. They map it to:

```text
APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID=v1
APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1=<externally provisioned Base64 secret>
```

For a non-Compose deployment, set the same application environment properties. Configuration names are `app.idempotency.fingerprint.active-key-id` and `app.idempotency.fingerprint.keys.<keyId>`. Environment-map keys are lowercase; use simple lowercase IDs such as v1/v2. Unit tests verify actual SystemEnvironment binding. Secret values must not be checked into .env, source, logs or diagnostics. No production secret was generated in this implementation.

For later rotation, first make all instances understand and possess both historical and new key IDs, then coordinate the active ID switch. Preserve every historical key and supported fingerprint/snapshot decoder while corresponding records exist. Never replace bytes under an existing key ID. Without cleanup/expiry, historical verification material is needed indefinitely; removing it causes fail-closed replay errors. Mixed-version instances must remain protocol-compatible. Rotation provisioning and rollout remain operational work, not automatic application features.

Passwords are used transiently to compute a keyed digest. Records contain only the 32-byte HMAC, version/key ID and the empty password-change success result; they do not contain raw request JSON, plaintext passwords or recoverable authentication credentials. Address/review/cart success snapshots can contain personal data: protect database access, backups and diagnostic exports accordingly. Storage has no automatic retention limit.

## Database and capacity behavior

V10 adds idempotency_records and its completion trigger; V1–V9 are unchanged. Claim, domain writes and precommit serialization/completion use one READ COMMITTED transaction with the existing transaction manager. A nondeferrable unique constraint coordinates duplicate requests. INSERT ON CONFLICT DO NOTHING RETURNING can wait; a separate SELECT reads the winner after a conflict. A deferred constraint trigger refuses incomplete records at commit. There is no independently committed claim or recoverable PROCESSING lease.

No application idempotency waiting deadline, TTL, cleanup, automatic retry or failure cache exists. Waiters hold a worker and database connection; unrelated connection acquisition can fail under pool saturation. Existing PostgreSQL/proxy/container/client limits can interrupt requests; this implementation does not override them. Real disposable tests cover lock cancellation, deadlock victim rollback and pool saturation. Those are bounded correctness demonstrations, not a throughput or production sizing benchmark. Measure representative load and actual infrastructure deadlines before rollout.

This engine covers PostgreSQL effects only. Login/register/refresh/media, payment gateways, S3, brokers and other external effects are excluded. Refresh rotation/reuse detection and existing authentication behavior are preserved. Media deferral includes expired presigned URLs and upload-completion error-state commits that conflict with success-only F1 rollback. See the existing unique deferred entries in TODOlist.md.

## Verification and release

From Backend/demo with JDK 25, Maven wrapper and Docker available:

```powershell
.\scripts\verify-idempotency.ps1 -PostgresImage postgres:17-alpine
.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression
.\mvnw.cmd -B verify
```

The helper generates a disposable scoped POM under target/idempotency-verification, leaving the primary pom.xml and all baseline tests intact. It explicitly compiles/runs the feature and affected test packages; it is not a full-suite pass. The regression selection intentionally includes the known baseline flow failure rather than hiding it. Consult the report for counts, commands and limitations.

Release requires review, baseline blockers addressed under their own scope, independent secret provisioning, coordinated client/API cutover and compatible backend instances. Keep the additive schema and successful records during rollback. An older binary that ignores keys or accepts the mixed cart update is not a safe rollback target. Do not drop records, delete the table, disable protection or replay commands automatically as a rollback strategy. No deployment or live-database migration was performed.
