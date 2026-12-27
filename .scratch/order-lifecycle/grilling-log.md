# order-lifecycle grilling log

Working notes from grill-with-docs. The spec (`spec.md`) is written from these once the user confirms shared understanding.

## Round 1 (2026-12-23)

1. **Order confirmation** is the Seller accepting the Order. The automatic step (COD at checkout, MoMo on payment) is just the Order starting to await confirmation. `CONTEXT.md` and `transactions.md` updated.
2. An expired MoMo Checkout ends its Orders as `EXPIRED`, never `CANCELLED`. A Seller never sees an unpaid Order.
3. A Refund is tracked on the Payment line, not as an Order status. The Order stays `CANCELLED`.
4. **No automatic cancel** for Orders the Seller never confirms or never ships. Accepted consequence: a confirmed Order that is never shipped holds its Reservation, and the Buyer cannot cancel it.
5. Auto-completion: 7 days after Shipping, configurable. Confirm receipt completes earlier.
6. Reservations are committed (leave On-hand) at **Shipping**, not completion. Before Shipping they are released by cancel or expiry.
7. Cancellation reasons are fixed codes per side (Buyer optional: changed mind, ordered by mistake, found cheaper, other; Seller required: out of stock, cannot ship to address, buyer request, other), plus an optional free-text note.
8. No separate order number: the Order ID (UUIDv7) is shown.
9. Checkout rate limit (OD-05): 10 per minute per User, Bucket4j, same 429 as auth.
10. Shop deactivation or Product archiving does not touch open Orders: they proceed normally.

## Round 2 (2026-12-23)

1. Order statuses: `AWAITING_PAYMENT` (MoMo), `AWAITING_CONFIRMATION`, `CONFIRMED`, `SHIPPED`, `COMPLETED`, `CANCELLED`, `EXPIRED`. Transitions: checkout → `AWAITING_CONFIRMATION` (COD) or `AWAITING_PAYMENT` (MoMo); payment succeeded → `AWAITING_CONFIRMATION`; Seller confirm → `CONFIRMED`; Seller ship → `SHIPPED`; confirm receipt or auto-completion → `COMPLETED`; Buyer cancel from `AWAITING_CONFIRMATION`; Seller cancel from `AWAITING_CONFIRMATION` or `CONFIRMED`; expiry from `AWAITING_PAYMENT` → `EXPIRED`. Timestamps per step, `cancelled_by` (`BUYER`/`SELLER`), reason code and note. A repeated transition answers 204 with no change; any other invalid one 409 `ORDER_INVALID_TRANSITION`.
2. Checkout has no status. Payment status (MoMo only): `PENDING` → `PAID` | `EXPIRED`, holding the 15-minute deadline. Payment line status (both methods): `UNPAID` → `PAID` (MoMo IPN; COD at completion) | `VOIDED` (cancel or expiry before money moved); `PAID` → `REFUND_PENDING` → `REFUNDED` | `REFUND_FAILED` (MoMo).
3. `POST /api/v1/checkouts` `{ addressId, paymentMethod }`: current selected Cart items at current prices, 201 with Checkout, Orders, Payment. Only `COD` until `momo-payment`. MoMo initiation is its own idempotent endpoint. No expected-total check.
4. `order` removes the checked-out items through a new `CartApi` inside the checkout transaction (an event would be a `cart → order` cycle). `transactions.md` fixed; error logged (`20261223-2128-cart-cleared-by-order-event-would-cycle`).
5. Reservations keyed by `order_id`; `InventoryApi.reserve(orderId, lines)`, `release(orderId)`, `commit(orderId)`; ascending Variant order; 409 `INVENTORY_INSUFFICIENT_STOCK`; no `expires_at`. `concurrency.md` planned section updated.
6. Buyer `GET /api/v1/me/orders?status=` + `/counts`; tab = status; `EXPIRED` only under its own filter, no count. Seller `GET /api/v1/seller/orders?status=` + counts, never `AWAITING_PAYMENT`/`EXPIRED`. Admin `GET /api/v1/admin/orders?status=&shopId=&buyerId=`. No date filter.
7. Carrier name and tracking number set once at Shipping, no edit.
8. Shipping fee default 30,000 VND, `marketplace.order.shipping-fee`.
9. No voucher columns now; `vouchers` adds them.
10. Events: `OrderAwaitingConfirmationEvent` (Buyer placed email, Seller new-order email), `OrderShippedEvent` (Buyer email), `OrderCompletedEvent` (storefront sold count, recommendation), `OrderCancelledEvent` (email to the other party). `EXPIRED` publishes nothing.

## Round 3 (2026-12-23)

Settled by `api.md`: transitions are `POST` sub-resources returning 204 (Buyer `/me/orders/{id}/cancel`, `/confirm-receipt`; Seller `/seller/orders/{id}/confirm`, `/ship`, `/cancel`), with an optional `Idempotency-Key`.

1. Error codes: `ORDER_NO_SELECTED_ITEMS` 422, `ORDER_ITEMS_UNAVAILABLE` 422 (lists Cart items with the Cart's reasons), `ORDER_ADDRESS_NOT_FOUND` 422, `ORDER_NOT_FOUND` 404, `ORDER_INVALID_TRANSITION` 409. Reused: `IDENTITY_EMAIL_NOT_VERIFIED` 403, `INVENTORY_INSUFFICIENT_STOCK` 409 (race only), `SHOP_NOT_FOUND` 404. A bad cancellation reason is a 400 validation error.
2. Transitions are conditional UPDATEs guarded by the expected status; side effects only when a row changed; loser reloads → 204 if already there, else 409. `@Version` kept. `concurrency.md` planned section updated.
3. Auto-completion job: hourly, ShedLock, claims `SHIPPED` Orders shipped more than 7 days ago, 100 at a time, `FOR UPDATE SKIP LOCKED`, same transition as Confirm receipt, one transaction per Order.
4. Checkout expiry job lives in `order` (built by `momo-payment`): every minute, ShedLock, `PaymentApi.expireOverdue` returns Checkout IDs, then Orders → `EXPIRED`, Reservations released, lines voided, in the same transaction.
5. `PaymentApi`: `create(checkoutId, method, lines)`, `collect(orderId)`, `voidLine(orderId)`, `refund(orderId)` (later; marks `REFUND_PENDING`, MoMo call after commit), `expireOverdue(now)`. `payment` publishes `PaymentSucceededEvent`; `order` listens.
6. Tickets: 01 COD checkout (modules born, CartApi, reserve, address copy, Payment, idempotency, rate limit); 02 Buyer list/counts/detail; 03 Seller list/counts/detail; 04 Admin read-only; 05 placed and new-order emails; 06 Seller confirm and ship + shipped email; 07 Confirm receipt + auto-completion; 08 Buyer and Seller cancel + cancelled email. MoMo states, expiry and refunds designed, built by `momo-payment`.
7. One draft ADR: a Reservation belongs to one Order and is committed at Shipping.

Frontier empty.

## Ticket review (2026-12-24)

- F-01: checkout moves to `POST /api/v1/me/checkouts` (user decision). `/api/v1/checkouts` sat outside every audience prefix and the catch-all chain denies it.
- F-02: `InventoryApi.reserve(lines)` takes every Order's lines in one call per Checkout, sorted by Variant ID (user decision).
- F-03 to F-11 applied as proposed: audit columns, email redelivery outcome, `OrderPlacedEvent`, shared pieces in ticket 01, Seller detail for 06 and 07, keys in 01's tests after 02, `option_values text[]`, no row lock in auto-completion, Order confirmation wording.
