# Decide the fate of cart and voucher features

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 7–8 (cart, vouchers) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: buy now, seller shop-voucher management, admin platform-voucher management and allocation to users.

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 7–8, plus the implied rows in scope, has a disposition. Rows marked *(settled)* were already decided by `docs/standards/` or an ADR, and are recorded here, not decided here. Business rules are left to the feature spec.

### 7. Cart

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Get cart | Redesigned | Buyer, under `/api/v1/me/cart`, still grouped by shop. `cart` creates the cart lazily on first use (ticket 07). The response also shows which vouchers apply and what each one saves (it replaces the list filter and sort). |
| Add item; update quantity; remove item | Retained | Buyer. Legacy's "add sets the desired total" behaviour is left to the spec. |
| Change variant | Redesigned | Buyer. The swap is limited to variants of the same product (closes FLOW-04). When the target variant is in stock, the quantity is set to 1. The merge rules are left to the spec. |
| Select items | Retained | Buyer. Partial checkout: unselected items stay in the cart. |
| Apply or remove platform voucher | Redesigned | Buyer. One per cart, and it must be in the buyer's voucher wallet. An ineligible voucher returns 422 with a code instead of a silent 200 (closes FLOW-03). Checkout checks the vouchers again. |
| Apply or remove shop voucher | Redesigned | Buyer. One per shop, applied directly from that shop's voucher list, no wallet involved. An ineligible voucher returns 422. |
| *Implied:* buy now | Added | Buyer. Checkout accepts either the selected cart items or a single variant with a quantity, and the buy-now path leaves the cart untouched. The request shape belongs to ticket 10 and the checkout spec. |

### 8. Vouchers

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Voucher model | Retained | A fixed amount or a percentage, minimum spend, maximum discount, usage limit, validity window. Platform and shop kinds *(settled, ADR-0003)*. A platform voucher is either **global** or **code-only**. |
| Discount calculation | Retained *(settled)* | Computed and unit-tested in Java. The legacy SQL function goes away. |
| Platform voucher allocation | Redesigned | Buyer. The per-user quantity is replaced by the **voucher wallet**. A global voucher is in every buyer's wallet automatically, with no per-user row. A code-only voucher enters a buyer's wallet when they **claim** it by entering its own code, once per buyer. Each voucher can be used at most once per user *(settled, `concurrency.md`)*. |
| List platform vouchers | Redesigned | Public. Shows global vouchers only. The savings sort and the `applicableToCart` filter are removed and move into the cart response. |
| My platform vouchers | Retained | Buyer. The wallet view: global vouchers plus the code-only vouchers the buyer has claimed. |
| List shop vouchers | Redesigned | Public. The savings sort and the `applicableToCart` filter are removed, as for platform vouchers. |
| Redemption records | Redesigned *(settled)* | The usage limit is a counter with a conditional UPDATE. The per-user limit is a unique constraint on `(voucher_id, user_id)`. Usage is released when an unpaid checkout expires (ADR-0007). |
| *Implied:* admin platform voucher management and allocation to users | Added | Admin. Create, edit and deactivate platform vouchers, both global and code-only. Creating a global voucher is how an admin grants it to all users. There is no allocation to specific users. |
| *Implied:* seller shop voucher management | Added | Seller. Create, edit and deactivate vouchers for their own shop. The code is unique per shop. |

### Follow-on edits made

- `CONTEXT.md`: added **Voucher wallet** and **Claim**, and noted the global and code-only kinds under **Voucher**.

## Comments

Grilling log (2026-11-29). There were three rounds:
- **Round 1:** Q2 is the user's own answer (same product only; the quantity is set to 1 when the variant is in stock). For Q4 the user chose a wallet instead of dropping allocation. The rest followed the recommendations.
- **Round 2:** Q9 is the user's own answer: an admin grants a voucher to all users by creating a global one, and buyers also get vouchers by claiming a code. Q10 and Q11 followed the recommendations.
- **Round 3:** Q12 withdrew a mistaken note in the Q9 answer, so the Q5 approval (admin voucher management) stands. Q13 and Q14 followed the recommendations.
