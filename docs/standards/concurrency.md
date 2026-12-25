# Concurrency standards

Rationale: [ADR-0008](../adr/0008-database-enforced-concurrency-control.md), [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md).

- The database is the source of truth for every business invariant. In-JVM locks never guard one. *(review)*
- Every contended write path has a race test against real Postgres ([testing.md](testing.md#required-tests)), and a ticket lists its contended write paths ([specs.md](specs.md#tickets)). *(review)*

## Conditional updates

- A write that is allowed only while a condition holds carries that condition in its own `WHERE` clause, or locks the row first, whenever a concurrent write can change the condition. *(review)*
- A check on an entity loaded earlier only picks the error response. It never replaces the guard in the write. *(review)*
- The UPDATE's row count decides whether the write happened. *(review)*

## Locking rule

- A write on a User's account takes the rows it needs in one order: the credential rows first (`password_reset_tokens`, then `email_change_codes`, then `email_verification_codes`), then the User row through `UserLocks.lock`, then `sessions` and `refresh_tokens`. The User row comes last because every credential write ends there, so a write that takes a credential row after the User row deadlocks with one that takes them the other way. *(review; deadlock tests: `PasswordResetRaceIT`, `EmailChangeProofRaceIT`, `VerificationCodeRaceIT`)*
- The write decides on the User row `UserLocks.lock` returns, never on a value read before the lock. `SELECT ... FOR UPDATE` re-reads the row after waiting, so the returned row is what the last committed writer left. *(review; race tests: `PasswordChangeResetRaceIT`, `EmailChangeCredentialRaceIT`, `GoogleLinkRaceIT`)*
- A write that only might delete a credential row (an unverified Google takeover) locks those rows first (`lockByUserId`, `EmailChangeWriter.lockPending`) and then the User row. *(review)*
- A credential change ends the credentials issued against the old one: a password change deletes the User's open Reset link and Pending email (after the Reset link and before the User row), and a Reset submit or an unverified Google takeover deletes the Pending email. A password change leaves an open Email verification code, because that code proves the current email. *(auto: `EmailChangeClearedIT`, `ChangePasswordIT`)*
- The cleanup after a failed write deletes the row it read, with the code it read, never "the User's row of that kind", so a newer issuance survives. *(review)*
- A refresh that finds its token gone is not reuse: only a token that is still there, used, revokes the Session. *(review; `SellerRegistrationTokenRaceIT`)*

## Optimistic locking

- Every aggregate root carries `@Version` ([persistence.md](persistence.md#tables-and-columns)). *(review)*
- An optimistic-lock conflict returns 409 `CONCURRENT_MODIFICATION`. *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
- Only system actors retry a conflict automatically. A user action is never retried. *(review)*

## Duplicate delivery

- State-machine transitions are idempotent: `PAID` → `PAID` is a no-op. *(review)*
- Event listeners are idempotent ([architecture.md](architecture.md#cross-module-communication)). *(review)*
- A state action (publish, hide, archive, make-default, deactivate), a `PUT` and a `DELETE` are idempotent through their guard or their HTTP semantics, and the endpoints listed under [Idempotent requests](#idempotent-requests) accept an **optional** `Idempotency-Key`: a replay answers the first outcome and never re-runs the work against newer state. A naturally idempotent `PUT`, `DELETE` or state action added from now on takes no key, and its repeat is tested as a plain repeat (the vouchers spec, NFR 9). Seller registration and Google sign-in stay under the credential rule below. *(review)*
- An endpoint whose response holds a credential or a secret (a token, a Reset link, a Verification code) never uses the idempotency store, because replay would store the secret in plain form. Today that is every `/api/v1/auth/...` endpoint, so a retried login opens a second Session ([the ADR on credential endpoints](../adr/draft-credential-endpoints-never-replay.md)). *(review)*

## Idempotent requests

- `platform` owns the idempotency store. Its users with a required `Idempotency-Key` header ([api.md](api.md#methods-and-status-codes)): `POST /me/checkouts` and review creation (built), and, planned, payment initiation ([ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md)). The catalog, shop, address, cart, profile, avatar, option, variant, stock, publication and media-slot endpoints, and voucher create (Admin and Seller, because a duplicate create makes a second voucher), also take the key, **optional** there (decided 2026-12-18): a creating `POST` replays the same resource identity, and a media slot replayed after its URL expired answers the same image with a new presigned URL, never the stored one. Any other endpoint whose duplicate costs money or is hard to undo joins the list. The mechanism is tested once (`IdempotencyIT`, `IdempotencyRaceIT`); each endpoint has one replay test and its own behaviour. *(auto: `AddressIdempotencyIT`, `CartIdempotencyIT`, `AvatarIdempotencyIT`, `ProfileIdempotencyIT`, `ShopIdempotencyIT`, `ProductIdempotencyIT`, `OptionIdempotencyIT`, `VariantIdempotencyIT`, `MediaIdempotencyIT`, `EmailChangeReplayIdempotencyIT`, `CheckoutIdempotencyIT`, `BuyNowIdempotencyIT`, `VoucherIdempotencyIT`, `ReviewIdempotencyIT`)*
- Four identity endpoints also take the key, **optional** there, because a lost response would repeat an email or burn a guess: Email verification (`POST /me/email-verification`, `POST /me/email-verification/code`) and Password reset (`POST /auth/password-reset/request`, `POST /auth/password-reset`). They store the outcome (a wrong code too, so a retry counts no second guess) but never a code or a link. The key's scope is the operation, with the User when there is one: the anonymous Password reset endpoints use the operation alone, and the request is compared by its normalised email. Register, login, refresh and Google sign-in never replay ([ADR](../adr/draft-credential-endpoints-never-replay.md)). *(auto: `VerificationResetIdempotencyIT`, `VerificationResetIdempotencyFailureIT`)*
- An endpoint whose whole request is short database work MAY take the key through `@Idempotent`, which runs the whole request in one transaction ([the two-paths ADR](../adr/draft-two-idempotency-paths-split-by-slow-work.md)). *(review)*
- An endpoint with slow work before its writer (a password hash check, an external call) takes the key by calling `IdempotencyApi.execute` from its writer, so the slow work runs before the transaction opens. *(review)*
- A service calls `IdempotencyApi.execute` inside its own transaction, and fails without one. The key row is written with the business work, so a failure of the work leaves no row. *(auto: `IdempotencyIT.failedRequestLeavesNoKey`)*
- Stored in `idempotency_keys(user_id, key, request_hash, response, expires_at, created_at)`, primary key `(user_id, key)`, with a TTL of 24 hours. The key is not tied to the Session, so a retry from a new Session still replays. *(auto: `IdempotencyIT.retryFromNewSessionReplays`, `IdempotencyIT.keysAreSeparatePerUser`)*
- The key is claimed by one `INSERT ... ON CONFLICT DO NOTHING`, so N parallel requests with one key do the work once. *(auto: `IdempotencyRaceIT`)*
- `request_hash` is SHA-256 over the method, the path and the raw body bytes, so a key reused on another endpoint or with a re-serialised body is a different request.

  | Case | Response |
  |---|---|
  | Same key + same request | Replay the stored status and body, with no marker header *(auto: `IdempotencyIT.retryReplaysStatusAndBody`)* |
  | Same key + different request | 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` *(auto: `IdempotencyIT.sameKeyDifferentBodyIs422`, `sameKeyOtherPathIs422`)* |

- Only a 2xx response is stored: any other outcome rolls the transaction back with its key row, so a retry with the same key runs again. *(auto: `IdempotencyIT.failedRequestLeavesNoKey`)*
- The stored `response` holds only what the business tables already hold, never a credential or a secret. *(review)*
- A key past `expires_at` counts as absent: the next request with it takes the row over and runs the work. *(auto: `IdempotencyIT.expiredKeyRunsAgain`)*
- `IdempotencyKeyCleanup` deletes rows past `expires_at` every hour, in one set-based statement under ShedLock. *(auto: `IdempotencyKeyCleanupIT.deletesOnlyExpiredKeys`)*

## Scheduled jobs

- Every `@Scheduled` job is guarded by ShedLock (Postgres provider). *(review)*
- A job that claims rows and then works on them one by one claims them with `FOR UPDATE SKIP LOCKED`. *(review)*
- A job that does its work in one set-based statement needs no claim. *(review)*

## Inventory

- Stock is `stocks(variant_id, available, reserved)`, with `available >= 0` and `reserved >= 0` checked by the database. The Seller's On-hand quantity is `available + reserved`. *(config: `V2026_12_15_0000__create_stocks.sql`)*
- Setting the On-hand quantity is one conditional UPDATE, and a row count of 0 means the quantity is below what Reservations hold (409 `INVENTORY_ON_HAND_BELOW_RESERVED`): *(auto: `StockSetRaceIT`)*
  ```sql
  UPDATE stocks SET available = :onHand - reserved WHERE variant_id = :v AND reserved <= :onHand
  ```
- Stock is reserved with an atomic conditional UPDATE, and a row count of 0 fails the whole checkout with 409 `INVENTORY_INSUFFICIENT_STOCK`: *(auto: `CheckoutStockRaceIT.moreBuyersThanUnitsNeverOversell`, `BuyNowRaceIT.lastUnitsNeverOversell`)*
  ```sql
  UPDATE stocks SET available = available - :q, reserved = reserved + :q
  WHERE variant_id = :v AND available >= :q
  ```
- `InventoryApi.reserve` takes every Order's lines of one Checkout in one call and updates the rows in ascending Variant ID across all of them, to avoid deadlocks. *(auto: `CheckoutStockRaceIT.opposingCartOrdersDontDeadlock`)*
- Reservations are rows (`reservations(order_id, variant_id, quantity, status)`), one set per Order, created `ACTIVE`. They carry no expiry time: the MoMo deadline is on the Payment. *(config: `V2026_12_24_1600__create_reservations.sql`)*
- `InventoryApi` writes join the caller's transaction and fail without one, so a refusal rolls the caller's changes back too. *(review)*

## Planned

These apply when the thing they describe is built. None is yet.

### Inventory

- A Reservation is released by the Order's Cancellation or Checkout expiry, and committed (taken out of `reserved` for good) by its Shipping, acting only on the Order's `ACTIVE` rows. ([draft ADR](../adr/draft-reservations-belong-to-an-order-committed-at-shipping.md))

### Vouchers

- The usage limit is a conditional UPDATE on the counter. Redemption takes a use with `UPDATE vouchers SET used_count = used_count + 1 WHERE id = ? AND deactivated_at IS NULL AND now within the window AND (usage_limit IS NULL OR used_count < usage_limit)` and reads the row count (`VoucherRepository.takeUse`, [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md)). Zero rows is `PROMOTION_USAGE_EXHAUSTED` or `PROMOTION_VOUCHER_NOT_ACTIVE`, and checkout answers 422 `ORDER_VOUCHER_INELIGIBLE`. *(auto: `RedemptionRaceIT`)*
- The per-user limit is the unique `voucher_redemptions(voucher_id, user_id)`. The Redemption is inserted `ON CONFLICT DO NOTHING`, and zero rows is `PROMOTION_ALREADY_REDEEMED`, so the failed insert never aborts the transaction. *(auto: `RedemptionRaceIT`)*
- **Edit guard.** An edit of a voucher locks its row (`SELECT … FOR UPDATE`) before it reads `used_count`, which ADR-0029 allows in place of a guard in the UPDATE. A locked term (type, value, minimum spend, maximum discount, an earlier end) changes only while `used_count = 0`, and a usage limit never goes below `used_count`. `used_count` is not updatable by an entity write, only by the guarded UPDATEs. *(auto: `VoucherEditRaceIT`)*
- **Lock order of every writer of voucher rows:** the User row (not taken by buy now, whose order is the rest of this one), the Platform voucher, the Shop vouchers by ID, then Stock by Variant ID. Checkout takes the voucher rows inside `PromotionApi.redeem`, before `InventoryApi.reserve`. Cancellation takes the same order: the Checkout row, then the Platform voucher, then the Shop voucher, then Stock. Buy now takes no User row lock, so one Buyer's buy now and cart checkout with the same Platform voucher meet at the voucher row and the unique Redemption: one wins, the other is refused with 422, and no deadlock. *(review; the race: `BuyNowRaceIT.buyNowAgainstCartCheckoutOnOnePlatformVoucher`)*
- **Release.** A Cancellation of an Order (Buyer or Seller, only when its guarded UPDATE changed a row) frees its Shop voucher through `PromotionApi.releaseShop`: it deletes the Redemption and then runs `UPDATE vouchers SET used_count = used_count - 1 WHERE … AND used_count > 0`, one statement, so a missing Redemption is a no-op and `used_count` never goes below 0. The Platform voucher is released through `releasePlatform` only when every Order of the Checkout is cancelled. The cancel first locks the Checkout row (`SELECT … FOR UPDATE`), so two cancels of the last two Orders take turns and the second sees the first, and the voucher is released exactly once. *(auto: `VoucherReleaseRaceIT`)*

### Order state transitions

- A state machine inside the `Order` entity rejects invalid transitions.
- Each transition is a conditional UPDATE guarded by the expected status ([ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md)). Its side effects (releasing or committing Reservations, the Payment line, the event) run only when a row changed. The loser reloads the Order: 204 if it already has the status it wanted, else 409 `ORDER_INVALID_TRANSITION`.

### Idempotent requests

- Still in progress: the same key while the first request has not finished answers 409 `IDEMPOTENCY_REQUEST_IN_PROGRESS`. It arrives with lease mode.
- An endpoint that calls an external service outside its transaction (payment initiation) holds the key under a lease (`status`, `locked_until`, 60 s), after which a retry takes it over.

### MoMo IPN

- A unique constraint on the provider's `transId`. A duplicate insert means it was already processed.

### Threads

- Virtual threads on: `spring.threads.virtual.enabled=true`.
- Request-handling code avoids `synchronized` around blocking calls and large `ThreadLocal` values, because they pin or bloat virtual threads.
