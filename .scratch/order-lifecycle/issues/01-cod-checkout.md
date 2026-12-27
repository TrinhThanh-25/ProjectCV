# 01: COD checkout

**What to build:** `order` and `payment` are born. A Buyer with a verified email checks out the selected items of their Cart to one of their Addresses with cash on delivery.
- The checkout splits into one Order per Shop, each awaiting Order confirmation, with its totals and its copies of the Address and items.
- The items' stock is reserved, and the items leave the Cart.
- A COD Payment is created, with one `UNPAID` line per Order.
- If anything is wrong (nothing selected, an item that can't be bought, someone else's Address, an unverified email), nothing is created and the Cart is unchanged.

Covers stories 1–9 (P1). The `Idempotency-Key` and the rate limit arrive in 02: until then the endpoint takes no key.

**Blocked by:** None (can start immediately). It builds on the built `cart`, `user` (`AddressApi`), `shop` (`ShopApi`), `inventory` and `identity` (`IdentityApi`) modules.

**Status:** done

Spec: [Order lifecycle](../spec.md) (Modules and edges, Schema, Checkout flow, Interfaces `order` calls in `payment`, Endpoints, Error codes)

- [x] **Modules:** `order` and `payment`, each with its `package-info` edges (ADR-0037).
  - `order`: `shared`, `cart::api`, `inventory::api`, `user::api`, `shop::api`, `payment::api`, `identity::api`, `identity::id`, `platform::api`, plus the ID types these need.
  - `payment`: `shared` only for now.
  - `OrderErrorCode`: `ORDER_NO_SELECTED_ITEMS`, `ORDER_ITEMS_UNAVAILABLE`, `ORDER_ADDRESS_NOT_FOUND` (422 each), and `ORDER_NOT_FOUND` (404) for 03, 04 and the transitions. `InventoryErrorCode` gains `INVENTORY_INSUFFICIENT_STOCK` (409).
- [x] **`CartApi`** (`cart::api`):
  - `selectedForCheckout(UserId)` takes the User row lock as every Cart write does. It returns each selected item with its Cart item ID, Variant ID, Product ID, Shop ID, Product name, option values, Image ID, current price, quantity and unavailable reason (null when it can be bought).
  - The reasons come from the same code that builds `GET /api/v1/me/cart`: extract it so both callers share it.
  - `remove(UserId, cartItemIds)`.
  - Both join the caller's transaction and fail without one.
- [x] **`InventoryApi.reserve(lines)`**, each line naming its Order, Variant and quantity, called once per Checkout:
  - Migration: `reservations(id, order_id, variant_id, quantity, status)`, unique `(order_id, variant_id)`, status `ACTIVE`.
  - It runs concurrency.md's conditional UPDATE on `stocks` per line, in ascending Variant ID across every Order's lines, so two checkouts never lock the same rows in opposite orders. A row count of 0 throws 409 `INVENTORY_INSUFFICIENT_STOCK`.
  - It publishes one `StockChangedEvent` per Variant it changed, as `setOnHand` does.
  - `release` and `commit` come with their first callers, tickets 07 and 05.
- [x] **`PaymentApi.create(checkoutId, method, lines)`:**
  - Migrations: `payments(id, checkout_id unique, method, status, expires_at, amount, currency, version)`, with `status` and `expires_at` null for COD; `payment_lines(id, payment_id, order_id unique, amount, currency, status, paid_at)`.
  - The Payment amount is the sum of its lines. Line status `UNPAID`.
  - `PaymentApi.lines(orderIds)`: each Order's method and line status, in one query, for 03 and 04's details.
- [x] **Migrations in `order`:**
  - `checkouts`, `orders` and `order_items` as the spec's Schema lists them, with the money columns and the audit columns from persistence.md (every table here and in `payment` and `inventory`). `option_values` is `text[]`.
  - Database checks: `line_total = unit_price × quantity`, `payable_total = merchandise_total + shipping_fee`, every amount ≥ 0, unique `(checkout_id, shop_id)`.
  - Indexes for the Buyer list (`buyer_id`, `placed_at` desc, `id` desc), the Seller list (`shop_id`, `placed_at` desc, `id` desc) and auto-completion (`status`, `shipped_at`).
- [x] **`POST /api/v1/me/checkouts {addressId, paymentMethod}`:** 201, secured by the existing `/api/v1/me/**` chain. It runs steps 2–8 of the spec's Checkout flow in one transaction.
  - `paymentMethod` accepts only `COD`; anything else → 400.
  - The shipping fee comes from `marketplace.order.shipping-fee` (default 30,000 VND), once per Order.
  - The response holds the Checkout, its Orders (status, totals, recipient copy, items with images through `shared`'s image record) and the Payment with its lines.
  - Times come from the injected `Clock`.
- [x] **Logging:** one INFO line per checkout (Checkout ID, User ID, Order count). No recipient data.
- [x] **Documents:**
  - `architecture.md`: the `order` and `payment` rows say `built`, with their edges and a reason each; the `cart` row names `CartApi`; the `inventory` row names `reserve`.
  - persistence.md's ownership map gains `order` (`checkouts`, `orders`, `order_items`), `payment` (`payments`, `payment_lines`) and `inventory`'s `reservations`.
- [x] **OpenAPI:** the committed spec is regenerated.

**Contended writes:**
- The last units of a Variant (the `available >= :q` guard), and two checkouts holding Variants of the same two Shops in opposite Cart order (the lock order): `CheckoutStockRaceIT`.
- Two parallel checkouts of one Cart (the User row lock): `CheckoutCartRaceIT`.

| Requirement | Test |
|---|---|
| Story 1 | `CheckoutIT.splitsIntoOneOrderPerShop` |
| Story 2 / NFR 7 | `CheckoutIT.totalsAddUp` (merchandise, configured shipping fee, payable, Payment amount) |
| Story 3 | `CheckoutIT.ordersCopyAddressAndItems` |
| Story 4 | `CheckoutIT.reservesStock` (another Buyer's Cart shows less available; the Seller's On-hand is unchanged) |
| Story 5 | `CheckoutIT.removesCheckedOutItemsOnly` |
| Story 6 / NFR 10 | `CheckoutIT.unavailableItemRefusesEverything` (422 lists the item and reason; no Order, stock and Cart unchanged), `CheckoutIT.eachReasonIsReported` |
| Story 7 | `CheckoutIT.nothingSelectedIs422` |
| Story 8 / NFR 2 | `CheckoutIT.otherUsersAddressAnswersLikeUnknown` (compares the bodies) |
| Story 9 | `CheckoutIT.unverifiedEmailIs403` |
| `paymentMethod` other than COD | `CheckoutIT.momoIsRejectedFor400` |
| NFR 8 / Required test: contended write | `CheckoutStockRaceIT.moreBuyersThanUnitsNeverOversell`, `CheckoutStockRaceIT.opposingCartOrdersDontDeadlock`, `CheckoutCartRaceIT.twoCheckoutsOfOneCartCreateOrdersOnce` |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
| NFR 11 (checkout statements), NFR 13 | Review |

## Comments

**Implementation notes (2026-12-24):**
- `order` also depends on `identity::exception`, for `IDENTITY_EMAIL_NOT_VERIFIED` (the gate `IdentityApi` documents), and on `shop::id` and `user::id` as the ID types its edges need. `architecture.md`'s `order` row lists them.
- `UnavailableReason` moved from `cart.internal.service` to `cart.api`, so `CheckoutItem` and the `items[]` extension share the enum the Cart page shows. `CartApi.selectedForCheckout` reads through `CartQueryService.cart`, the same code as `GET /api/v1/me/cart`.
- `DomainException` gained extension members for the Problem Details body (`ProblemDetailsAdviceTest.domainExceptionProperties`), which `ORDER_ITEMS_UNAVAILABLE` uses for `items[]`.
- Columns no ticket-01 code writes (the Order step times, Cancellation and Shipping columns; `payments.status`, `expires_at`; `payment_lines.paid_at`) exist in the migrations but are mapped with their first writers. `PaymentMethod` and `PaymentLineStatus` hold only `COD` and `UNPAID` for now; the database checks list the designed values.
- `paymentMethod` is a string checked with `@Pattern("COD")`, so `MOMO` is 400 `VALIDATION_FAILED` rather than an unreadable body.
