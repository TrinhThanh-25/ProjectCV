# Order lifecycle

Status: ready-for-agent
Agreed with the user (2026-12-23) over three rounds of grilling (Q1–Q27, log: [grilling-log.md](grilling-log.md)). Every recommendation was accepted except round 1 Q4: there is no automatic cancel. The test seams were confirmed (2026-12-24). Settled while writing the spec:
- **Checkout's key takes the writer path.** `@Idempotent` only supports an optional key. Checkout's key is required (concurrency.md), so the checkout writer calls `IdempotencyApi.execute` with an `IdempotentRequest` parameter.
- **`CartApi` decides purchasability.** Instead of `order` repeating the Cart's checks through `CatalogApi`, `ShopApi` and `InventoryApi`, `CartApi` returns the selected items with what an Order item copies and each item's unavailable reason, computed by the same code that answers `GET /me/cart`. Two answers to "can this be bought?" can then never drift apart.
- **One User lock serialises checkout with the Cart.** `CartApi` takes the caller's User row lock, as every Cart write already does. Two checkouts of one Cart under different keys therefore run one after the other, and the second finds nothing selected.
- **The new-order email needs no `shop` events.** `ShopApi.shops` already returns each Shop's owner. The Order stores nothing extra: `order` puts the owner's `UserId` on its events, and `notification` finds the address in its recipient directory.
- **Reservations publish `StockChangedEvent`.** Reserving, releasing and committing all change a Variant's available quantity, so `storefront`'s Product page has to follow them, just as it follows a Seller setting On-hand.
- **Ticket order** (round 3 Q6, then to-tickets, 2026-12-24): auto-completion, the order emails and the Admin reads are P2, so they come after every P1 ticket (specs.md#tickets). Checkout is split into the core (01) and its hardening (02: key, rate limit, projection) so each fits one session (user decision). That makes ten tickets.
- **Code comes with its first caller:** `InventoryApi.release` and `commit` arrive in tickets 07 and 05, and the three email events in ticket 09. The spec's design is unchanged.
- **Checkout lives under `/me`** (ticket-review F-01, user decision 2026-12-24): `POST /api/v1/me/checkouts`. The Checkout is the caller's own resource (api.md § URL space), and the existing `/api/v1/me/**` chain secures it. The disposition's `/api/v1/checkouts` would have fallen to the catch-all chain, which denies it.
- **One sorted `reserve` call per Checkout** (ticket-review F-02, user decision 2026-12-24): `InventoryApi.reserve` takes every Order's lines at once and locks the stock rows in ascending Variant ID across the whole Checkout, as concurrency.md requires. One call per Order could lock two Shops' Variants in opposite orders and deadlock.
- **Other ticket-review fixes** (2026-12-24): the Schema carries persistence.md's audit columns (F-03); the email listener test states its outcome (F-04); the event is `OrderPlacedEvent` (F-05); ticket 01 adds `ORDER_NOT_FOUND`, `PaymentApi.lines` and the auto-completion index (F-06); `option_values` is `text[]` (F-09); the auto-completion job takes no row lock (F-10); prose says Order confirmation (F-11).
- **`order` depends on `identity::api` and `identity::id`** for the email check (`IdentityApi`) and `UserId`. The `order` row of `architecture.md` gains them.

Roadmap: steps 11–13 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders), sharing one folder ([planning boundaries](../backend-rebuild/issues/18-define-feature-planning-boundaries.md)). It creates the `order` and `payment` modules and settles the order state machine (including the MoMo states that `momo-payment` builds), the order history filters, auto-completion's N and checkout's rate limit (OD-05).
Blocked by: none in practice. It builds on [Cart](../cart/spec.md) (`cart` is built), [Addresses](../addresses/spec.md) (`AddressApi`), [Catalog and stock](../catalog-and-stock/spec.md) (`InventoryApi`, `CatalogSupport`), [Seller shop](../seller-shop/spec.md) (`ShopApi`) and [Idempotency keys](../idempotency-keys/spec.md) (`IdempotencyApi`).
Dispositions: [Decide the fate of checkout, order, payment and shipping features](../backend-rebuild/issues/10-dispose-checkout-orders-payment-shipping.md).
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [security.md](../../docs/standards/security.md), [ADR-0003](../../docs/adr/0003-per-shop-orders-under-one-checkout.md), [ADR-0004](../../docs/adr/0004-cod-and-momo-without-settlement.md), [ADR-0007](../../docs/adr/0007-single-local-transaction-for-checkout.md), [ADR-0017](../../docs/adr/0017-order-calls-shop-for-seller-orders.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [ADR-0037](../../docs/adr/0037-module-edges-declared-in-code.md), [two idempotency paths (draft ADR)](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md), [versioned snapshots (draft ADR)](../../docs/adr/draft-projection-events-are-versioned-snapshots.md), [Reservations per Order (draft ADR)](../../docs/adr/draft-reservations-belong-to-an-order-committed-at-shipping.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Checkout**, **Order**, **Order item**, **Order confirmation**, **Shipping**, **Confirm receipt**, **Auto-completion**, **Cancellation**, **Payment**, **Payment attempt**, **Checkout expiry**, **Refund**, **IPN**, **Reservation**, **Stock**, **On-hand quantity**, **Cart item**, **Address**, **Email verification**, **Buyer**, **Seller**, **Shop**).

## Problem Statement

A Buyer can fill a Cart, but can't buy anything. Nothing turns selected Cart items into Orders, nothing holds stock for them, and nothing records how they'll pay. A Seller has no way to see that someone bought from their Shop, accept the Order, or say it has shipped. Neither side can back out before the goods leave. Legacy stopped at the same place: its Orders never moved past `PENDING` (only confirm receipt existed), stock reservations were never released, and nothing could cancel.

## Solution

A Buyer with a verified email checks out the selected items of their Cart to one of their Addresses and pays cash on delivery. The checkout splits into one Order per Shop. Each Order copies the address and every item's name, options, Image and price, and adds a flat shipping fee. The items' stock is reserved and the items leave the Cart. If any selected item can't be bought, nothing happens and the Buyer is told which items and why.

Each Order then moves through its own lifecycle. It awaits the Seller's Order confirmation. The Seller confirms it, then ships it with an optional carrier name and tracking number, at which point the stock leaves their On-hand quantity. The Buyer confirms receipt, or the platform completes the Order on its own 7 days after Shipping, and the COD amount counts as collected. Until the Seller confirms, the Buyer may cancel. Until they ship, the Seller may cancel with a reason. Cancelling returns the stock to available and voids the Order's Payment line.

Buyers see their order history by status with a count per status. Sellers see their Shop's Orders the same way. Admins can read every Order but change nothing. Buyers and Sellers get an email when an Order is placed, ships or is cancelled.

The MoMo states (awaiting payment, expired, refunds) are designed here and built by `momo-payment` after the first deploy.

## User Stories

### COD checkout (tickets 01–02)

1. [P1] As a Buyer, I want to check out my Cart's selected items to one of my Addresses with cash on delivery, so that I can buy from several Shops at once.
   - Independent test: a Cart with selected Variants of two Shops → `POST /api/v1/me/checkouts {addressId, paymentMethod: COD}` → 201 with one Checkout, two Orders in `AWAITING_CONFIRMATION`, and a COD Payment with one `UNPAID` line per Order.
2. [P1] As a Buyer, I want each Order to show its merchandise total, its shipping fee and its payable amount, and the Payment to show the total, so that I know what I'll hand over.
   - Independent test: two items at known prices in one Shop → the Order's merchandise total is the sum of unit price × quantity, its shipping fee is the configured fee, its payable is their sum, and the Payment amount is the sum of the Orders' payables.
3. [P1] As a Buyer, I want each Order to carry a copy of my Address and of each item's Product name, option values, Image, unit price and quantity, so that what I bought is recorded as it was.
   - Independent test: the checkout response's Orders hold the recipient name, phone and address line, and each item's copied fields.
4. [P1] As a Buyer, I want the stock of what I bought held for me, so that nobody else can buy the last unit.
   - Independent test: a Variant with On-hand 5, check out 2 → another Buyer's `GET /api/v1/me/cart` with that Variant shows 3 available, and the Seller's On-hand is still 5.
5. [P1] As a Buyer, I want the items I checked out removed from my Cart and the unselected ones kept, so that my Cart shows what's left to buy.
   - Independent test: three items, two selected → after checkout `GET /api/v1/me/cart` holds only the unselected one.
6. [P1] As a Buyer, I want checkout to refuse the whole purchase when any selected item can't be bought, and to tell me which ones and why, so that I never get a partial order by surprise.
   - Independent test: one selected item's Product hidden → 422 `ORDER_ITEMS_UNAVAILABLE` listing that Cart item with `PRODUCT_UNAVAILABLE`; no Order exists, stock is unchanged and the Cart is unchanged.
7. [P1] As a Buyer with nothing selected, I want checkout refused, so that I can't place an empty purchase.
   - Independent test: a Cart with no selected item → 422 `ORDER_NO_SELECTED_ITEMS`.
8. [P1] As a Buyer, I want checkout refused for an Address that isn't mine, so that nobody ships to an address I didn't choose.
   - Independent test: another User's `addressId` → 422 `ORDER_ADDRESS_NOT_FOUND`, the same body as an unknown ID.
9. [P1] As the platform, I want only Buyers with a verified email to check out, so that Orders reach a reachable person.
   - Independent test: an unverified User → 403 `IDENTITY_EMAIL_NOT_VERIFIED`.
10. [P1] As a Buyer whose connection dropped, I want to retry checkout with the same key and get the same Checkout, so that I never pay twice.
    - Independent test: the same request twice with one key → the same 201 body, and one Checkout exists. Without a key → 400 `VALIDATION_FAILED`.

### Buyer order history (ticket 03)

11. [P1] As a Buyer, I want my Orders listed newest first, each with its Shop, status, placed time, payable amount and items, so that I can follow my purchases.
    - Independent test: two checkouts → `GET /api/v1/me/orders` lists their Orders newest first with those fields, in keyset pages.
12. [P1] As a Buyer, I want to filter my Orders by one status, and expired ones kept out of the default list, so that each tab shows the right Orders.
    - Independent test: Orders in two statuses → `?status=CONFIRMED` returns only the confirmed one; an `EXPIRED` Order (arranged with an `OrderFixtures` builder) is absent without a filter and present under `?status=EXPIRED`.
13. [P1] As a Buyer, I want a count of my Orders per status, so that the tabs show how many are waiting.
    - Independent test: `GET /api/v1/me/orders/counts` returns a count for every status except `EXPIRED`, zero included.
14. [P1] As a Buyer, I want an Order's detail: items, totals, the address copy, the time of each step, the payment method and its line status, the carrier and tracking number, and who cancelled and why, so that I know exactly where it stands.
    - Independent test: `GET /api/v1/me/orders/{id}` after checkout returns those fields, with only the placed time set.
15. [P1] As a Buyer, I want another Buyer's Order to look like it doesn't exist, so that my purchases stay private.
    - Independent test: Buyer B asks for Buyer A's Order → 404 `ORDER_NOT_FOUND`, the same body as an unknown ID.
16. [P1] As a Buyer, I want my Order to stay as it was when I later edit my Address or the Seller changes the Product, so that the record is reliable.
    - Independent test: after checkout, edit the Address and change the Variant's price and the Product's name → the Order detail still shows the old values.

### Seller order handling: reads (ticket 04)

17. [P1] As a Seller, I want my Shop's Orders listed newest first, filtered by status, so that I can work through them.
    - Independent test: `GET /api/v1/seller/orders?status=AWAITING_CONFIRMATION` returns only that Shop's matching Orders, in offset pages.
18. [P1] As a Seller, I want a count of my Shop's Orders per status, so that I see what needs action.
    - Independent test: `GET /api/v1/seller/orders/counts` returns counts for every status except `AWAITING_PAYMENT` and `EXPIRED`.
19. [P1] As a Seller, I want an Order's detail with the recipient's name, phone and address, so that I can ship it.
    - Independent test: `GET /api/v1/seller/orders/{id}` returns the items, totals and recipient copy.
20. [P1] As a Seller, I want another Shop's Orders to look like they don't exist, and Orders not yet paid never to show, so that I only see real Orders of my own.
    - Independent test: another Shop's Order → 404 `ORDER_NOT_FOUND`; an `AWAITING_PAYMENT` Order arranged with `OrderFixtures` is missing from the list, the counts and the detail (404).

### Order confirmation and Shipping (ticket 05)

21. [P1] As a Seller, I want to give an Order its Order confirmation, so that the Buyer knows I accepted it.
    - Independent test: `POST /api/v1/seller/orders/{id}/confirm` → 204; the detail shows `CONFIRMED` and the confirmed time.
22. [P1] As a Seller, I want to mark a confirmed Order shipped with an optional carrier name and tracking number, so that the Buyer can follow it.
    - Independent test: `POST /api/v1/seller/orders/{id}/ship {carrierName, trackingNumber}` → 204; the detail shows `SHIPPED`, the shipped time and both values.
23. [P1] As a Seller, I want shipped goods taken out of my On-hand quantity, so that my stock count matches my shelf.
    - Independent test: On-hand 5, an Order of 2 shipped → the Seller's On-hand is 3, and the available quantity is still 3.
24. [P1] As a Seller, I want confirm and ship refused out of order, and repeating one to change nothing, so that an Order can't skip a step or be shipped twice.
    - Independent test: ship an unconfirmed Order → 409 `ORDER_INVALID_TRANSITION`; ship twice → 204 both times, and the second call's carrier and tracking number are ignored.

### Confirm receipt (ticket 06)

25. [P1] As a Buyer, I want to confirm I received a shipped Order, so that it completes.
    - Independent test: `POST /api/v1/me/orders/{id}/confirm-receipt` on a shipped Order → 204; the detail shows `COMPLETED`, the completed time, and the COD line `PAID`. An `OrderCompletedEvent` is published.
26. [P1] As a Buyer, I want confirm receipt refused before Shipping, and repeating it to change nothing, so that I can't complete an Order that never left.
    - Independent test: on a confirmed Order → 409 `ORDER_INVALID_TRANSITION`; twice on a shipped one → 204 both times, one event.

### Cancel (ticket 07)

27. [P1] As a Buyer, I want to cancel an Order the Seller hasn't confirmed yet, optionally with a reason and a note, so that I can change my mind.
    - Independent test: `POST /api/v1/me/orders/{id}/cancel {reason: CHANGED_MIND}` → 204; the detail shows `CANCELLED`, cancelled by `BUYER`, the reason, and the COD line `VOIDED`. The Variant's available quantity is back to its value before checkout.
28. [P1] As a Seller, I want to cancel an Order I haven't shipped, with a required reason, so that I can turn down what I can't fulfil.
    - Independent test: `POST /api/v1/seller/orders/{id}/cancel {reason: OUT_OF_STOCK}` on a confirmed Order → 204; cancelled by `SELLER`, stock released, line voided. Without a reason → 400 `VALIDATION_FAILED`.
29. [P1] As a Buyer or Seller, I want cancel refused once it's too late, so that shipped goods aren't cancelled under the carrier's feet.
    - Independent test: a Buyer cancels a confirmed Order → 409 `ORDER_INVALID_TRANSITION`; a Seller cancels a shipped Order → 409.
30. [P1] As a Buyer, I want cancelling one Order of a Checkout to leave the others alone, so that one Shop's problem doesn't undo my whole purchase.
    - Independent test: a Checkout of two Shops, cancel one Order → the other stays `AWAITING_CONFIRMATION` with its stock still reserved and its line `UNPAID`.

### Auto-completion (ticket 08)

31. [P2] As a Seller, I want an Order completed on its own 7 days after Shipping when the Buyer never confirms receipt, so that my Orders don't stay open forever.
    - Independent test: ship an Order, move `TestClock` 7 days and 1 minute ahead, run the job → the detail shows `COMPLETED` and the line `PAID`. At 7 days minus 1 minute it stays `SHIPPED`.

### Order emails (ticket 09)

32. [P2] As a Buyer, I want an email when my Order is placed, so that I have a record of it.
    - Independent test: a COD checkout of one Shop → one order-placed email to the Buyer naming the Shop and the payable amount.
33. [P2] As a Seller, I want an email when a new Order reaches my Shop, so that I can act on it quickly.
    - Independent test: the same checkout → one new-order email to the Shop owner.
34. [P2] As a Buyer, I want an email when my Order ships, with the carrier and tracking number, so that I can follow it.
    - Independent test: ship with both values → one shipped email to the Buyer carrying them.
35. [P2] As a Buyer or Seller, I want an email when the other side cancels an Order, with the reason, so that I'm not left waiting.
    - Independent test: the Seller cancels → one cancelled email to the Buyer with the reason; the Buyer cancels → one to the Shop owner.

### Admin reads (ticket 10)

36. [P2] As an Admin, I want every Order listed, filterable by status, Shop and Buyer, so that I can look into a complaint.
    - Independent test: `GET /api/v1/admin/orders?shopId=…&status=…` returns only matching Orders of any Buyer, in offset pages; a non-Admin → 403.
37. [P2] As an Admin, I want any Order's detail, with the Buyer's ID, so that I can answer support questions.
    - Independent test: `GET /api/v1/admin/orders/{id}` returns the detail with `buyerId`. No admin transition endpoint exists.

## Non-Functional Requirements

| # | Area | Requirement | How it is checked |
|---|---|---|---|
| 1 | Security | Every endpoint needs a signed-in User (401). `/api/v1/seller/orders/**` needs `SELLER` and `/api/v1/admin/orders/**` needs `ADMIN` (403 otherwise). A Seller with no Shop gets 404 `SHOP_NOT_FOUND`. | `SecuredEndpointsIT` (automatic); `SellerOrderListIT`, `AdminOrderIT`. |
| 2 | Security | An unknown Order, another Buyer's Order and another Shop's Order answer the same 404 `ORDER_NOT_FOUND` body. Another User's Address answers the same 422 body as an unknown one. | `BuyerOrderDetailIT`, `SellerOrderDetailIT`, `CheckoutIT` (required test: ownership rule). |
| 3 | Security | Buyer responses never carry the Shop owner's User ID. Seller responses carry the recipient copy needed to ship, never the Buyer's User ID or email. Only Admin responses carry `buyerId`. | Response records hold no such field (review); the detail ITs assert the field set. |
| 4 | Limits | Checkout: 10 requests per minute per User through Bucket4j, then 429 with `Retry-After`, as the auth limits answer. The value is written into security.md's abuse-protection table, resolving OD-05 for checkout. | `CheckoutRateLimitIT`. |
| 5 | Limits | The Buyer list is a keyset feed (`cursor`, `size`). The Seller and Admin lists are offset pages (`page`, `size`). `size` defaults to 20, at most 100. The order is fixed at newest first, with no `sort` parameter. | `BuyerOrderListIT`, `SellerOrderListIT`, `AdminOrderIT` (required test: paginated endpoint). |
| 6 | Timing | Auto-completion 7 days after Shipping (`marketplace.order.auto-complete-after`, default `P7D`). The job runs hourly under ShedLock, at most 100 Orders per run. | `AutoCompletionIT` with `TestClock`. |
| 7 | Money | Shipping fee `marketplace.order.shipping-fee`, default 30,000 VND, one per Order. Amounts are `numeric(19,2)` plus `currency` (persistence.md). The database checks `line_total = unit_price × quantity`, `payable = merchandise + shipping` and every amount ≥ 0. The Payment amount equals the sum of its lines. | `CheckoutIT`; migration constraints (review). |
| 8 | Concurrency | N Buyers racing for the last M units of a Variant (N > M) give M successful checkouts and N − M refusals, and stock never goes below zero. Two checkouts of one Cart under different keys create Orders once. Seller confirm racing a Buyer cancel ends with exactly one of them applied. Confirm receipt racing auto-completion completes the Order once and publishes one event. | `CheckoutStockRaceIT`, `CheckoutCartRaceIT`, `OrderTransitionRaceIT`, `AutoCompletionRaceIT` (required test: contended write path). |
| 9 | Idempotency | Checkout needs an `Idempotency-Key` (writer path, `IdempotencyApi.execute`). Confirm, ship, cancel and confirm receipt accept an optional key (concurrency.md). A replay answers the first outcome and never runs again. | `CheckoutIdempotencyIT`, `OrderTransitionIdempotencyIT`. |
| 10 | Consistency | Checkout is one local transaction: Cart, Reservations, Checkout, Orders, Payment, item removal and the key row commit together or not at all (ADR-0007). Events and emails run after commit. `storefront`'s available quantities follow Reservations through `StockChangedEvent`, eventually (Awaitility, at most 5 s). | `CheckoutIT` (refusal leaves nothing); `CheckoutStockProjectionIT`. |
| 11 | Performance | Each list and each detail is built in a fixed number of queries, whatever the page holds. Checkout's statement count grows with the number of Variants, never with anything else. | `QueryCounter` guards in the list and detail ITs (required test: heavy read endpoint). |
| 12 | Retention | Checkouts, Orders, Order items, Payments, Payment lines and Reservations are never deleted. Released and committed Reservations keep their row with its status. | Review. |
| 13 | Observability | One INFO line per checkout (Checkout ID, User ID, Order count) and one per transition (Order ID, from, to, actor role). Recipient name, phone, address and cancellation notes are never logged (security.md#logs). | Review. |

## Implementation Decisions

### Modules and edges

- **`order` is born.** It owns checkout orchestration, Checkouts, Orders, Order items, the lifecycle, the shipping fee policy and both jobs. Its edges: `cart::api`, `inventory::api`, `user::api` (`AddressApi`), `shop::api` (`ShopApi`), `payment::api`, `identity::api` (`IdentityApi`), `identity::id` (`UserId`) and `platform::api` (idempotency, rate limit). `catalog` and `promotion` stay planned edges with no caller yet. `architecture.md`'s `order` row is updated.
- **`payment` is born.** It owns Payments and Payment lines with the COD method only. It depends on `shared` and `platform`. The `PaymentProvider` port, MoMo adapter, Payment attempts and Refunds arrive with `momo-payment`.
- **`cart`** gains `CartApi` (named interface `cart::api`):
  - `selectedForCheckout(UserId)`: takes the User row lock (as every Cart write does), and returns each selected item with its Cart item ID, Variant and Product IDs, Shop ID, Product name, option values, Image ID, current price, quantity and unavailable reason (null when it can be bought). The reasons come from the code that builds `GET /me/cart`.
  - `remove(UserId, cartItemIds)`.
  - Both join the caller's transaction and fail without one.
- **`inventory`** gains Reservations on `InventoryApi`: `reserve(lines)`, where each line names its Order, Variant and quantity, plus `release(orderId)` and `commit(orderId)`. Each joins the caller's transaction and publishes one `StockChangedEvent` per Variant it changes.
  - `reserve` is called once per Checkout with every Order's lines, and updates `stocks` in ascending Variant ID across all of them with concurrency.md's conditional UPDATE. A row count of 0 throws 409 `INVENTORY_INSUFFICIENT_STOCK`, which rolls the whole checkout back.
  - `release` moves `reserved` back to `available`. `commit` takes it out of `reserved` for good, which lowers On-hand.
  - Both act only on the Order's `ACTIVE` rows and are guarded by status, so a repeat changes nothing.
- **`notification`** listens to `order::event` for the four emails. It finds each address in its recipient directory by the `UserId` on the event.

### Schema (new Flyway migrations, one schema, UUIDv7 keys, plural names)

The lists below are the business columns. The aggregate roots (`checkouts`, `orders`, `payments`) also carry `created_at`, `updated_at`, `created_by`, `updated_by` and `version`, and the child rows (`order_items`, `payment_lines`, `reservations`) carry `created_at` and `updated_at` (persistence.md § Tables and columns).


- `checkouts(id, buyer_id, placed_at, version)`.
- `orders(id, checkout_id, shop_id, buyer_id, status, merchandise_total, shipping_fee, payable_total, currency, recipient_name, recipient_phone, address_line, placed_at, confirmed_at, shipped_at, completed_at, cancelled_at, cancelled_by, cancel_reason, cancel_note, carrier_name, tracking_number, version)`, unique `(checkout_id, shop_id)`, plus indexes for each list's filter and newest-first order (buyer, shop, status). Shipping auto-completion reads `(status, shipped_at)`.
- `order_items(id, order_id, variant_id, product_id, product_name, option_values text[], image_id, unit_price, quantity, line_total, currency)`. The image is the confirmed Image's ID, which is never deleted (backend-rebuild ticket 12).
- `payments(id, checkout_id unique, method, status, expires_at, amount, currency, version)`. `status` and `expires_at` stay null for COD.
- `payment_lines(id, payment_id, order_id unique, amount, currency, status, paid_at)`. A line changes only through guarded UPDATEs.
- `reservations(id, order_id, variant_id, quantity, status)` in `inventory`, status `ACTIVE`, `RELEASED` or `COMMITTED`, unique `(order_id, variant_id)`.
- persistence.md's table ownership map gains `order`, `payment` and the `inventory` row's `reservations`.

### The state machine

| From | Action | To | Who | Side effects in the same transaction |
|---|---|---|---|---|
| (checkout, COD) | place | `AWAITING_CONFIRMATION` | Buyer | reserve, create the `UNPAID` line |
| (checkout, MoMo) | place | `AWAITING_PAYMENT` | Buyer | reserve, create the `UNPAID` line (`momo-payment`) |
| `AWAITING_PAYMENT` | payment succeeded | `AWAITING_CONFIRMATION` | system (`PaymentSucceededEvent`) | (`momo-payment`) |
| `AWAITING_PAYMENT` | expire | `EXPIRED` | system (expiry job) | release, void the line (`momo-payment`) |
| `AWAITING_CONFIRMATION` | confirm | `CONFIRMED` | Seller | none |
| `CONFIRMED` | ship | `SHIPPED` | Seller | commit, store the carrier and tracking number |
| `SHIPPED` | confirm receipt | `COMPLETED` | Buyer | COD: mark the line `PAID` |
| `SHIPPED` | auto-complete | `COMPLETED` | system (job) | COD: mark the line `PAID` |
| `AWAITING_CONFIRMATION` | cancel | `CANCELLED` | Buyer or Seller | release; COD: void the line; MoMo paid: start the Refund (`momo-payment`) |
| `CONFIRMED` | cancel | `CANCELLED` | Seller | the same |

- The `Order` entity holds this table and rejects any other pair. Each transition is one conditional UPDATE guarded by the expected status (concurrency.md). The side effects and the event run only when the UPDATE changed a row.
- If the UPDATE changed nothing, the Order is reloaded. It answers 204 if the Order already has the target status, and 409 `ORDER_INVALID_TRANSITION` otherwise. A repeated ship keeps the first carrier and tracking number.
- Payment line statuses: `UNPAID` → `PAID` | `VOIDED`, and, for MoMo only, `PAID` → `REFUND_PENDING` → `REFUNDED` | `REFUND_FAILED`. A MoMo Payment's status goes `PENDING` → `PAID` | `EXPIRED`. Checkout has no status.
- Cancellation reasons:
  - Buyer, optional: `CHANGED_MIND`, `ORDERED_BY_MISTAKE`, `FOUND_CHEAPER`, `OTHER`.
  - Seller, required: `OUT_OF_STOCK`, `CANNOT_SHIP_TO_ADDRESS`, `BUYER_REQUEST`, `OTHER`.
  - Each side's endpoint takes its own enum. The note is optional, up to 500 characters.

### Checkout flow (one transaction, in lock order)

1. Rate limit, then the idempotency key (writer path).
2. `IdentityApi`: the email is verified, else 403.
3. `CartApi.selectedForCheckout`, which takes the User row lock. Nothing selected → 422 `ORDER_NO_SELECTED_ITEMS`. Any unavailable reason → 422 `ORDER_ITEMS_UNAVAILABLE`, whose `items[]` extension lists `cartItemId` and `reason`.
4. `AddressApi.find`: empty → 422 `ORDER_ADDRESS_NOT_FOUND`.
5. Group the items by Shop. Create the Checkout and one Order per Shop with its copies and totals.
6. One `InventoryApi.reserve` call with every Order's lines, rows in ascending Variant ID across the whole Checkout.
7. `PaymentApi.create(checkoutId, COD, lines)`.
8. `CartApi.remove`.
9. Publish `OrderPlacedEvent` per Order (COD). 201 with the Checkout, its Orders and its Payment.

### Interfaces `order` calls in `payment` (`PaymentApi`)

- `create(checkoutId, method, lines)`, `collect(orderId)` (COD line → `PAID`), `voidLine(orderId)`, and `lines(orderIds)`: each Order's method and line status for the detail views, in one query.
- Designed for `momo-payment`, not built here:
  - `refund(orderId)`: line → `REFUND_PENDING`, with the MoMo call after commit.
  - `expireOverdue(now)`: returns the expired Checkout IDs.
- `payment` publishes `PaymentSucceededEvent` (built with MoMo). `order` listens to it.

### Endpoints

| Method and path | Who | Answer |
|---|---|---|
| `POST /api/v1/me/checkouts` | Buyer | 201 Checkout with Orders and Payment |
| `GET /api/v1/me/orders?status=&cursor=&size=` | Buyer | keyset page of summaries |
| `GET /api/v1/me/orders/counts` | Buyer | count per status, `EXPIRED` excluded |
| `GET /api/v1/me/orders/{id}` | Buyer | detail |
| `POST /api/v1/me/orders/{id}/cancel` | Buyer | 204 |
| `POST /api/v1/me/orders/{id}/confirm-receipt` | Buyer | 204 |
| `GET /api/v1/seller/orders?status=&page=&size=` | Seller | offset page |
| `GET /api/v1/seller/orders/counts` | Seller | count per status, `AWAITING_PAYMENT` and `EXPIRED` excluded |
| `GET /api/v1/seller/orders/{id}` | Seller | detail with recipient copy |
| `POST /api/v1/seller/orders/{id}/confirm` | Seller | 204 |
| `POST /api/v1/seller/orders/{id}/ship` | Seller | 204; body `{carrierName?, trackingNumber?}`, each up to 100 characters |
| `POST /api/v1/seller/orders/{id}/cancel` | Seller | 204; body `{reason, note?}` |
| `GET /api/v1/admin/orders?status=&shopId=&buyerId=&page=&size=` | Admin | offset page |
| `GET /api/v1/admin/orders/{id}` | Admin | detail with `buyerId` |

- `paymentMethod` accepts only `COD` until `momo-payment`. Any other value is 400 `VALIDATION_FAILED`.
- Images in responses use `shared`'s image response record (ADR-0030).
- A Seller's Shop is resolved through `ShopApi.sellerShop` (ADR-0017).

### Events (`order::event`, records, past tense)

- `OrderPlacedEvent(orderId, checkoutId, buyerId, shopId, shopOwnerId, shopName, payable)`: the Order has reached its Seller (at checkout for COD, after payment for MoMo). The Buyer's order-placed email and the Seller's new-order email.
- `OrderShippedEvent(orderId, buyerId, shopName, carrierName, trackingNumber)`: the shipped email.
- `OrderCompletedEvent(orderId, shopId, items(variantId, productId, quantity))`: no listener yet. `storefront`'s sold count and `recommendation` will consume it.
- `OrderCancelledEvent(orderId, buyerId, shopOwnerId, shopName, cancelledBy, reason)`: an email to the side that didn't cancel.
- `EXPIRED` publishes nothing.

### Jobs

- **Auto-completion:**
  - Runs hourly under ShedLock.
  - Reads the IDs of up to 100 `SHIPPED` Orders whose `shipped_at` is at or before now − 7 days, with no row lock.
  - Completes each Order in its own transaction through the same transition as Confirm receipt, whose status guard settles any race (a Buyer's confirm receipt, a second run). A failure is logged and the next Order goes on.
  - Reads the time from the injected `Clock`.
- **Checkout expiry** (designed, built by `momo-payment`): every minute under ShedLock, in `order`. It calls `PaymentApi.expireOverdue`, then expires those Checkouts' Orders, releases their Reservations and voids their lines in the same transaction.

### Error codes

| Code | Status | When |
|---|---|---|
| `ORDER_NO_SELECTED_ITEMS` | 422 | the Cart has no selected item |
| `ORDER_ITEMS_UNAVAILABLE` | 422 | a selected item can't be bought; `items[]` lists `cartItemId` and `reason` (`PRODUCT_UNAVAILABLE`, `SHOP_UNAVAILABLE`, `OUT_OF_STOCK`, `EXCEEDS_STOCK`) |
| `ORDER_ADDRESS_NOT_FOUND` | 422 | `addressId` is unknown or another User's |
| `ORDER_NOT_FOUND` | 404 | unknown, or not the caller's (Buyer) or the caller's Shop's (Seller) |
| `ORDER_INVALID_TRANSITION` | 409 | the action isn't allowed from the current status |
| `INVENTORY_INSUFFICIENT_STOCK` | 409 | stock ran out between the Cart's check and the reservation (race only) |

Reused: `IDENTITY_EMAIL_NOT_VERIFIED` (403), `SHOP_NOT_FOUND` (404), `VALIDATION_FAILED` (400), `RATE_LIMITED` (429).

### Documents changed with this feature

- Already in this branch: `CONTEXT.md` (Order confirmation, Reservation, Checkout expiry, Cancellation, Refund, Shipping, Auto-completion), `transactions.md` (Cart removal inside checkout, MoMo initiation as an endpoint), `concurrency.md` (Reservations per Order, guarded transitions) and the error-log entry for the `cart → order` cycle.
- With ticket 01: `architecture.md` (the `order`, `payment`, `cart` and `inventory` rows) and persistence.md's ownership map. With ticket 02: security.md's checkout limit (OD-05 for checkout) with `open-decisions.md`. Each ticket regenerates `openapi.yaml`.

## Testing Decisions

### What a good test is here
Each story is checked through the HTTP API against real Postgres, asserting what the Buyer, Seller or Admin sees:
- stock, through another Buyer's Cart and the Seller's On-hand view;
- the Payment line, through Order detail;
- Cart removal, through `GET /me/cart`.

Setup goes through public APIs: Sellers with `SellerSupport`, Products and Stock with `CatalogSupport` and `CatalogFixtures`, Carts with `CartSupport`, Buyers with `AuthSupport`. A new `OrderSupport` checks out and drives transitions over HTTP. Tests never assert which repository ran, and never set up state through SQL. The one exception is `OrderFixtures`, a test-data builder for the `AWAITING_PAYMENT` and `EXPIRED` Orders that no endpoint can reach until `momo-payment`.

### Seams (confirmed by the user, 2026-12-24)
1. **The HTTP API in `*IT` classes.** This is the main seam. The new `CartApi`, `InventoryApi` and `PaymentApi` calls get no tests of their own: every flow runs through them. Emails are checked with `RecordingMailSender` and Awaitility. Events with no listener yet (`OrderCompletedEvent`) are checked with Modulith's published-events support. Races use `RaceSupport.raceAll`.
2. **The auto-completion job, called directly in an `*IT`.** The test moves `TestClock` forward and asserts the result through `GET`. The scheduler wiring is not tested.
3. **`OrderTest`, a unit test of the state machine.** It runs every status against every action, including the MoMo states that HTTP can't reach yet.

`ModularityTest` checks the new modules and edges, and `ArchitectureRulesTest` checks their layers.

### Test classes

| Class | Covers |
|---|---|
| `CheckoutIT` | stories 1–9; refusal leaves nothing; totals; copies |
| `CheckoutIdempotencyIT` | story 10; missing and malformed key |
| `CheckoutRateLimitIT` | NFR 4 |
| `CheckoutStockRaceIT`, `CheckoutCartRaceIT` | NFR 8: last units, two Shops in opposite Cart order, one Cart under two keys |
| `CheckoutStockProjectionIT` | NFR 10: the Product page follows Reservations |
| `BuyerOrderListIT` | stories 11–13; keyset paging and `size` limit; `QueryCounter` |
| `BuyerOrderDetailIT` | stories 14–16; ownership 404; `QueryCounter` |
| `SellerOrderListIT`, `SellerOrderDetailIT` | stories 17–20; 403 without `SELLER`; no Shop; `QueryCounter` |
| `SellerOrderTransitionIT` | stories 21–24 |
| `ConfirmReceiptIT` | stories 25–26; published event |
| `OrderCancelIT` | stories 27–30 |
| `OrderTransitionRaceIT` | NFR 8: confirm against cancel, ship against Seller cancel |
| `OrderTransitionIdempotencyIT` | one replay test per transition endpoint |
| `AutoCompletionIT`, `AutoCompletionRaceIT` | story 31; the job against confirm receipt |
| `OrderEmailIT` | stories 32–35; a redelivered event sends the email again (at least once, ADR-0026) and stores nothing (required test: event listener) |
| `AdminOrderIT` | stories 36–37; filters; 403; `QueryCounter` |
| `OrderTest` | every status × action pair |

### Prior art
- `CartAddRaceIT`, `StockSetRaceIT`, `PublishRaceIT`: `RaceSupport.raceAll`.
- `AddressIdempotencyIT`, `IdempotencyIT`: replay and missing-key tests.
- `SessionCleanupIT`, `SessionCleanupConcurrencyIT`: a job called directly with `TestClock`.
- `VerificationCodeRulesIT`: `RecordingMailSender` with Awaitility.
- `SellerProductListIT`, `AdminUserListIT`, `CartViewIT`: `QueryCounter` and paging guards.
- `ProductTest`: an entity's rules as a unit test.
- `FollowProjectionIT`: a `storefront` projection awaited after a write.

## Out of Scope

- **MoMo** (`momo-payment`, step 14): the `AWAITING_PAYMENT` and `EXPIRED` transitions, payment initiation, the IPN, Payment attempts and retry until expiry, the expiry job, Refunds and the refunded email. They are designed above.
- **Vouchers** (`vouchers`, step 15): discount columns, shop and platform vouchers at checkout, the platform voucher's share on cancel. There is no voucher column until then.
- **Buy now** (`buy-now`, step 19): checkout of one Variant without the Cart.
- **Sold count and recommendations** (`storefront` and `recommendations-and-feed`): the consumers of `OrderCompletedEvent`.
- **Reviews** (`reviews`, step 16): eligibility reads Order status from there.
- **Rejected:**
  - Automatic cancel of Orders the Seller never confirms or ships: the user chose not to (round 1 Q4). A job can be added later.
  - A separate human-readable order number: the Order ID is shown.
  - Editing the carrier or tracking number after Shipping.
  - An expected-total check on checkout: a COD Order can be cancelled for free.
  - Date-range and payment-status filters on the order lists.
  - Carrier integration, shipments and tracking events: removed by backend-rebuild ticket 10.
  - Cancelling part of an Order, and returns: a Cancellation ends one whole Order.
  - Admin transitions: Admins only read (ticket 10).
  - Seller settlement (ADR-0004).
  - A Checkout status: the Payment carries it.

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Each carries its Requirements → tests table and its Contended writes line (specs.md#tickets). They are developed on the integration branch `feat/order-lifecycle` (git.md).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-cod-checkout.md) | COD checkout (`order` and `payment` are born; `CartApi`, `InventoryApi.reserve`, `PaymentApi.create`) | none | 1–9 | the last units of a Variant and two Shops in opposite order (`CheckoutStockRaceIT`); one Cart in two checkouts (`CheckoutCartRaceIT`) |
| [02](issues/02-checkout-hardening.md) | Checkout hardening (required key, rate limit, projection) | 01 | 10 | none new (`IdempotencyRaceIT` covers the key claim) |
| [03](issues/03-buyer-order-history.md) | Buyer order history | 01 | 11–16 | none |
| [04](issues/04-seller-order-reads.md) | Seller order reads | 01 | 17–20 | none |
| [05](issues/05-seller-confirm-and-ship.md) | Order confirmation and Shipping (state machine, guarded transition, `InventoryApi.commit`) | 04 | 21–24 | confirm and ship of one Order (`OrderTransitionRaceIT`) |
| [06](issues/06-confirm-receipt.md) | Confirm receipt (`PaymentApi.collect`, `OrderCompletedEvent`) | 05 | 25–26 | parallel confirm receipts (`OrderTransitionRaceIT`) |
| [07](issues/07-cancel.md) | Buyer and Seller cancel (`InventoryApi.release`, `PaymentApi.voidLine`) | 05 | 27–30 | confirm against Buyer cancel, ship against Seller cancel (`OrderTransitionRaceIT`) |
| [08](issues/08-auto-completion.md) | Auto-completion | 06 | 31 | the job against confirm receipt (`AutoCompletionRaceIT`) |
| [09](issues/09-order-emails.md) | Order emails (the three email events, `notification` listeners) | 05, 07 | 32–35 | none |
| [10](issues/10-admin-order-reads.md) | Admin order reads | 03 | 36–37 | none |

02, 03 and 04 can each start once 01 is done: they touch different classes (03 and 04 share the detail mapping, so whichever lands second reuses it). 05–09 share the transition code, so they run one after the other; 06 and 07 only need 05. 10 can run in parallel with 05–09. Every P1 ticket (01–07) comes before every P2 ticket (08–10).

## Further Notes

- **Legacy conflicts:**
  - Legacy (`e4437c0^`) had a Payment per Order and an order-level `paymentStatus` filter. ADR-0003/0004 and round 2 decided otherwise.
  - Legacy committed stock at confirm receipt. Round 1 Q6 moved it to Shipping (draft ADR).
  - Legacy's `OrderTab` rules mixed order and payment status. Here a tab is simply a status.
- **Accepted risk** (round 1 Q4): a Seller who confirms and never ships keeps the Reservation held, and the Buyer cannot cancel. Only the Seller can release it, by cancelling. If it shows up in practice, an auto-cancel job is a separate feature.
- **Shop suspension and deactivation** don't touch open Orders (round 1 Q10). A deactivated Shop's Seller can still confirm, ship and cancel.
- **The planned `promotion` edge** stays in `architecture.md`'s `order` row. `vouchers` adds the discount columns and the share split in its own migration.
- **Hooks for `momo-payment`:** the `AWAITING_PAYMENT` and `EXPIRED` statuses, the Payment status and `expires_at` columns, the `REFUND_*` line statuses and the `PaymentApi` methods marked "designed" are all fixed here. `momo-payment` builds them without new decisions, as backend-rebuild ticket 18 requires.
