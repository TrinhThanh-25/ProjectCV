# Decide the fate of checkout, order, payment and shipping features

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 9–11 (checkout and orders, payment, shipping and shipments) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: real MoMo payment and the payment result page, payment retry, order cancel and checkout expiry, seller and admin order progression, shipping fee policy, carrier tracking. Settled already: ADR-0003 (per-shop orders under one checkout), ADR-0004 (COD and MoMo without settlement), ADR-0007 (single local transaction for checkout).

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 9–11, plus the implied rows in scope, has a disposition. Rows marked *(settled)* were already decided by `docs/standards/` or an ADR, and are recorded here, not decided here. Business rules, including the order status state machine (`open-decisions.md` item 12), are left to the feature spec.

### 9. Checkout and orders

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Checkout | Redesigned | Buyer, `POST /api/v1/checkouts`, with either the selected cart items or one variant and a quantity (buy now, ticket 09). The buy-now path leaves the cart untouched. Requires a verified email *(settled, `security.md`)* and an `Idempotency-Key` *(settled)*. All-or-nothing validation, order and item snapshots, one Order per Shop *(settled, ADR-0003)* and the proportional platform-voucher split are retained. The rules are left to the spec. One local transaction *(settled, ADR-0007)*. |
| Checkout status and expiry | Added *(settled)* | System. An unpaid MoMo checkout expires after 15 minutes, which releases its Reservations and voucher usage (ADR-0007, `transactions.md`). COD orders confirm immediately. |
| Order history | Retained | Buyer, under `/api/v1/me/orders`. The filters are left to the spec. |
| Order tabs and counts | Redesigned | Buyer. The tabs are redefined against the new statuses and the checkout-level Payment, and a `CANCELLED` tab is added. |
| Order detail | Redesigned | Buyer, owner only. Shipments are replaced by the optional carrier name and tracking number, and the status timestamps take the place of a tracking timeline. |
| Confirm receipt | Redesigned | Buyer. It still completes the order and fulfils the reservation. The "payment must be SUCCESS" precondition changes so that COD orders can complete (see area 10). |
| *Implied:* seller order handling | Added | Seller. List and view their own shop's orders, confirm, and mark shipped with an optional carrier name and tracking number as free text. Another shop's order returns 404 *(settled, `security.md`)*. `order` resolves the caller's shop through `shop` ([ADR-0017](../../../docs/adr/0017-order-calls-shop-for-seller-orders.md)). |
| *Implied:* auto-completion | Added | System. A shipped order completes on its own after N days if the buyer doesn't confirm receipt. N is left to the spec. |
| *Implied:* admin order handling | Added | Admin. List and view every order, read only. No forced transitions. |
| *Implied:* order cancel | Added | Buyer: until the seller confirms. Seller: with a reason, until they mark it shipped. Cancelling releases the order's Reservations and shop voucher usage. What happens to the platform voucher's share is left to the spec. |

### 10. Payment

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Payment model | Redesigned *(settled)* | One Payment per Checkout (ADR-0003), with one line per Order (ADR-0004). It replaces legacy's payment per order. For COD, an order's line is collected when that order completes. **No ADR change.** |
| Pay for order (simulated) | Redesigned | Buyer. A payment is started per checkout and is idempotent *(settled)*. MoMo sandbox returns a `payUrl`. The IPN completes the payment, with signature, amount and `transId` checks *(settled, `security.md`, `concurrency.md`)*. The simulated gateway is removed (ADR-0004). |
| *Implied:* payment result page | Added | Buyer. `GET` the checkout's payment status, which the MoMo return page uses. |
| Retry rule; *implied:* retrying a payment | Added | Buyer. A new Payment attempt may start after a `FAILED` one while the checkout hasn't expired. After expiry the checkout can't be paid. |
| *Implied:* refund | Added | System, triggered by a cancellation. When an order in a paid MoMo checkout is cancelled, that order's amount is refunded in part through MoMo's sandbox refund API, behind the `PaymentProvider` port, and recorded in `payment`. A COD order that hasn't been collected needs no refund. |

### 11. Shipping and shipments

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Carriers, shipments, shipment items, tracking events | Removed | Replaced by the seller's optional free-text carrier name and tracking number on the order. No `shipping` module: ticket 05's placement of the shipping fee in `order` stands. |
| *Implied:* carrier tracking | Removed | No carrier integration. The Frontend tracking timeline becomes the order's status timestamps. |
| *Implied:* shipping fee policy | Redesigned | System. A flat fee per order, set in configuration instead of the hard-coded 10,000. `order` owns the policy behind one interface. Variant weight stays removed (ticket 08). |

### Follow-on edits made

- [ADR-0017](../../../docs/adr/0017-order-calls-shop-for-seller-orders.md): new edge `order → shop`.
- `docs/standards/architecture.md`: the `order` row gains seller handling, cancellation and the `shop` edge. The `payment` row gains payment attempts and refunds.
- `CONTEXT.md`: added **Payment attempt**, **Checkout expiry**, **Cancellation**, **Refund** and **Confirm receipt**, and noted under **Payment** that it has one line per Order.

## Comments

Grilling log (2026-11-29). There were two rounds, and every answer followed the recommendations:
- **Round 1:** Q1–Q9 covered checkout, payment per checkout versus COD per order (a possible ADR-0003 conflict, resolved without changing the ADR), shipping removal, the fee policy, order progression, cancellation, refunds, payment retry and buyer order views.
- **Round 2:** Q10 added the `order → shop` edge (ADR-0017) for seller order ownership.

