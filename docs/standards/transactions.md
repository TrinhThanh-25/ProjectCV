# Transaction standards

Rationale: [ADR-0007](../adr/0007-single-local-transaction-for-checkout.md).

## Boundaries

- `@Transactional` goes on application service methods only (`internal.service`, and `platform`), one transaction per use case. *(auto: `ArchitectureRulesTest.transactionalOnlyInServicesAndPlatform`, rules 13, 14)*
- Never on controllers, repositories, integration classes or private methods. *(auto: the same rules; private methods: review)*
- A `*QueryService` is read-only throughout. Every public method runs in a `@Transactional(readOnly = true)` transaction, declared on the class or on each method. *(review)*
- A class never calls its own `@Transactional` method, because self-invocation bypasses the proxy. *(review)*

## No slow work inside a transaction

- A transaction performs no network I/O (MoMo, S3, Google, email) and no slow CPU work (password hashing, image processing). *(review)*
- An external call follows commit, call, record: commit local state first, call the provider outside any transaction, then record the result in a second short transaction or let the provider's callback finish it. *(review)*
- A use case with slow work is split into an orchestrator, with no `@Transactional`, that does the slow work, and a writer whose short `@Transactional` methods do the database work. Naming: [architecture.md](architecture.md#naming). *(review)*
- `@Idempotent` runs the whole request, orchestrator included, in one transaction. Which endpoints may use it: [concurrency.md](concurrency.md#idempotent-requests). *(review)*
- A write that relies on a check made before the slow work follows [concurrency.md](concurrency.md#conditional-updates). *(review)*
- **Exception: email listeners.** An `@ApplicationModuleListener` whose only database work is the event registry's own bookkeeping MAY send email inside its transaction. It holds no row locks, and sending inside the transaction is what marks the publication complete only after the send, which gives at-least-once delivery. *(review)*
- A listener that writes business rows follows the orchestrator/writer split like any other use case. *(review)*

## Propagation and isolation

- Default propagation `REQUIRED`, default isolation `READ_COMMITTED`. *(review)*
- `REQUIRES_NEW` or a non-default isolation level carries a code comment stating why. *(review)*
- `SERIALIZABLE` is not used for contention. Contention is handled as described in [concurrency.md](concurrency.md). *(review)*

## Rollback

- Domain exceptions extend `RuntimeException`. Services declare no checked exceptions. *(review)*
- A transactional method never catches and swallows an exception. *(review)*

## Tests

Integration tests are not wrapped in `@Transactional`: see [testing.md](testing.md#infrastructure).

## Planned

- **Checkout** (COD and vouchers are built; MoMo is not yet). One local transaction covers checkout's critical section, across modules through their `*Api` calls: validate the cart, redeem the vouchers, reserve stock, create the checkout, its per-shop orders and its Payment, and remove the checked-out items from the Cart through `CartApi` (`cart` cannot listen to `order`, which depends on it). The voucher steps, built: `CartApi` returns the selected items with the applied vouchers and the quote `GET /me/cart` shows. An applied voucher on a checked-out Shop, or the Platform voucher, that does not qualify refuses the checkout with 422 `ORDER_VOUCHER_INELIGIBLE` before anything is written. Once the Orders have their IDs, `order` splits the Platform discount by Order ID (`PromotionApi.splitPlatformDiscount`) and calls `PromotionApi.redeem`, which takes the Platform voucher, then the Shop vouchers by ID, before Stock is reserved. A refusal from `redeem` (another Buyer took the last use) rolls back the whole checkout. The removal of the items also clears the Platform voucher and the checked-out Shops' vouchers from the Cart. **Buy now** (built) is the same transaction with a different read: the request carries one Variant, so `order` calls `CartApi.buyNow` instead of `selectedForCheckout`, which takes no User row lock and writes nothing, and skips `CartApi.remove`, so the Cart is untouched. The refusals follow one order: email, own Shop (422 `ORDER_OWN_PRODUCT`), visibility, voucher scope (404), Stock, voucher eligibility (422). Everything after the read is shared. Everything after commit runs through events: notifications and projections. Starting a MoMo payment is its own idempotent endpoint, called by the Buyer after checkout and again after a failed Payment attempt. If payment never arrives, a scheduled expiry job releases reservations and voucher usage after the MoMo payment timeout of 15 minutes. A COD Order awaits its Seller's Order confirmation at once. **Cancellation releases vouchers** (built): inside the guarded transition's transaction, after the row changed, the steps run in lock order: lock the Checkout row and call `PromotionApi.releasePlatform` if the Checkout has a Platform voucher and every Order of it is now cancelled, `PromotionApi.releaseShop` if the Order used a Shop voucher, then `InventoryApi.release` and `PaymentApi.voidLine`. The release commits or rolls back with the cancellation.
