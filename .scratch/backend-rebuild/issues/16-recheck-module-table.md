# Re-check the module table against the retained feature set

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

The disposition tickets (07–12) settled which features the rebuild keeps. Does the module table in `docs/standards/architecture.md` now give every retained, redesigned and added feature exactly one owning module, and is every dependency edge that those features need present and backed by an ADR? List any feature with no owner or two owners, any missing or unused edge, and any module whose responsibility line no longer matches. Each fix is either an amendment to the table (with an ADR where an edge or module changes) or a question raised with the user.

Inputs: the Answer sections of tickets 07–12, ADR-0013 to ADR-0018, and the module table.

## Answer

Every retained, redesigned and added feature from tickets 07–12 now has exactly one owning module. Every edge those features need is in the table and recorded in an ADR. The table in `docs/standards/architecture.md` is amended to match.

### Edges ([ADR-0022](../../../docs/adr/0022-edges-from-the-module-table-recheck.md))

| Edge | Change | Feature that needs it |
|---|---|---|
| `promotion → shop` | Added | Seller shop voucher management: resolve the caller's Shop (same pattern as ADR-0017) |
| `cart → shop` | Added | The cart is grouped by shop, with shop names, and flags items from inactive shops |
| `engagement → inventory` | Added | The wishlist `purchasable` flag includes `OUT_OF_STOCK` |
| `user → media` | Added | Profile avatar: the caller's own confirmed image, with its URL embedded |
| `review → platform` | Added | Review creation is idempotent (ticket 12) |
| `review → user` | Added | Reviewer display snapshot, read from `UserApi` when a review is written or edited |
| `engagement → user` | Removed | Unused: the caller's ID comes from `CurrentUser` |

The graph stays acyclic.

### Owners and data paths settled without new edges

- **Shop visibility to buyers** ("live once it has an active product", ticket 08): a `storefront` rule (active, with at least one active Product). It is not a `shop` status. Recorded under **Shop** in `CONTEXT.md`.
- **Public category tree:** `catalog` serves it read-only. Product events carry the category's ancestor path, so `storefront` can filter a subtree without holding the tree, which comes from a Flyway migration and publishes no events.
- **Recommendation cards:** `recommendation` returns product IDs, and `storefront` serves "product cards by IDs". ADR-0014 is unchanged.
- **Refund and COD collection:** `order` calls `PaymentApi` synchronously on cancellation and completion, because `payment` can't listen to `order` (that would be a cycle). `payment` publishes succeeded and refunded events.
- **Image URLs:** open decision 6 now carries a constraint. A URL must be derivable from the image ID and configuration, because `storefront` and `notification` can't call `media`. Signed URLs are ruled out for public images.

### Responsibility lines amended

`user`, `shop`, `catalog`, `inventory`, `promotion`, `cart`, `order`, `payment`, `review`, `engagement`, `recommendation` and `storefront`, each to match the features above and tickets 07–12.

### Follow-on edits made

- [ADR-0022](../../../docs/adr/0022-edges-from-the-module-table-recheck.md), linked from the rationale list in `architecture.md`.
- `docs/standards/open-decisions.md` item 6: the URL constraint.
- `CONTEXT.md`: **Shop** gains the visibility rule.

## Comments

Grilling log (2026-11-29). One round of 14 questions. The user accepted every recommendation.
