# Decide the fate of review, wishlist, follow and discovery features

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 12–14 (reviews, wishlist, followed shops) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: my reviews and pending reviews, recommendations and the followed-shops home feed, email and SMS notifications. The module table already has `recommendation` and `notification`. This ticket decides which of their features the rebuild includes.

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 12–14, plus the implied rows in scope, has a disposition. Rows marked *(settled)* were already decided by `docs/standards/` or an ADR, and are recorded here, not decided here. Business rules, including the review eligibility window and the recommendation algorithm (`open-decisions.md` item 12), are left to the feature spec.

### 12. Reviews

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Write a review | Retained | Buyer. One per order item, a rating of 1–5, an optional comment, up to 10 of the buyer's own images, idempotent. Eligibility, including whether delivered or completed orders qualify now that ticket 10 may drop `DELIVERED`, is left to the spec. |
| Edit a review | Redesigned | Buyer. An edit replaces the rating, comment and images in full (closes FLOW-04). Buyers can't delete reviews. |
| Product reviews | Redesigned | Public instead of signed-in only, to match ticket 08. The filters stay. Keyset pagination *(settled, `api.md`)*. |
| Review statistics | Redesigned | Public. Product and shop ratings reach buyer pages through `storefront` *(settled, ADR-0014)*. |
| *Implied:* my reviews and pending reviews | Added | Buyer. A list of their own reviews, and a list of Pending reviews. |
| *Implied:* review moderation | Added | Admin. Hide a review, which removes it from public lists and statistics. Sellers can't reply. |

### 13. Wishlist

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| List | Redesigned | Buyer, `/api/v1/me/wishlist`. The `purchasable` flag and its reasons stay. The catalog filters and sorts are dropped, and it sorts only by when the item was added. |
| Add, remove | Retained | Buyer. "Make sure it's there" and "make sure it's gone". Only active products can be added. Each product appears once per user. |

### 14. Followed shops

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| List, follow, unfollow | Retained | Buyer, `/api/v1/me/followed-shops`. Active shops only. Follower counts reach shop pages through `storefront` *(settled, ADR-0014)*. |

### Implied: discovery and notifications

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Recommendations | Added | Public and buyer. "You may also like" on product detail, and "Recommended for you" on the home page for signed-in buyers. The `recommendation` module builds them from events. The algorithm is left to its spec. |
| Followed-shops home feed | Added | Buyer. `storefront` serves the Followed-shops feed, newest products first, from its product projections and `engagement` follow events. |
| Email notifications | Added | Transactional email only. The account emails (verification and reset) are already decided in ticket 07. To the buyer: order placed, order shipped, and order cancelled or refunded. To the seller: new order. `notification` stays events-only and keeps its own recipient directory, filled from `user` and `shop` events. No in-app notification centre, no marketing email, no SMS (ticket 07). |

### Follow-on edits made

- `docs/standards/architecture.md`: `review` gains admin hiding; `storefront` gains the followed-shops feed; `notification` names its event sources and its recipient directory. No new dependency edges, so no ADR.
- `CONTEXT.md`: added **Pending review** and **Followed-shops feed**, and noted under **Review** that an admin may hide one.

## Comments

Grilling log (2026-11-29). There were two rounds, and every answer followed the recommendations:
- **Round 1:** Q1–Q9 covered writing and editing reviews, public review reads, my and pending reviews, admin hiding, the wishlist, followed shops, recommendations, the followed-shops feed and the set of emails.
- **Round 2:** Q10 kept `notification` events-only with its own recipient directory.

