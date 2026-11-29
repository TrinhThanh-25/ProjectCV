# Decide the fate of shop, catalog and inventory features

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 4–6 (shops, catalog, inventory) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: category browsing, keyword search, seller shop and product management, seller stock management, admin shop approval. Settled already: ADR-0011 (self-service seller registration).

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 4–6, plus the implied rows in scope, has a disposition. Rows marked *(settled)* were already decided by `docs/standards/` or an ADR, and are recorded here, not decided here. Business rules are left to the feature spec.

### 4. Shops

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Shop page | Redesigned *(settled)* | Public. Served by `storefront` with its stats (ADR-0014). Legacy required login; this is `permitAll`. |
| Shop products | Redesigned *(settled)* | Public. Served by `storefront`. |
| Shop data (name, address, description, image, status) | Redesigned | The single profile image becomes a logo and a banner. Members are `OWNER` only, with no endpoints to invite members *(settled)*. The status lifecycle is left to the spec, with no approval state. |
| *Implied:* seller shop registration and profile | Added | Seller. After seller registration, a `SELLER` makes a separate "create my shop" call under `/api/v1/seller/shop`, limited to one shop per user. The seller can edit the profile, address, logo and banner. `shop` gains no dependency on `user` (ADR-0011). |
| *Implied:* admin shop approval and status | Redesigned | Admin. There is no approval. Admins can list shops and suspend or reinstate one. A new shop goes live once it has at least one active product (the details are left to the spec). |

### 5. Catalog

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Product list | Redesigned *(settled)* | Public. Served by `storefront`, with its filters and sorts, plus a category filter and keyword search (below). |
| Product detail | Redesigned *(settled)* | Public. Served by `storefront`. |
| Variants | Redesigned | SKU, price and image stay. SKU is unique per shop instead of globally. Options become normalised tables *(settled)*. Weight is removed unless ticket 10's shipping fee policy needs it. |
| Product images | Retained | An ordered list, but the same image can't appear twice. |
| First publication time | Retained | Set by `catalog` itself, not by a database trigger. It feeds the "newest" sort in `storefront` through an event. |
| Categories | Added | Public. A category tree, a category page, and a category filter in `storefront`. The tree is seeded by `demo` *(corrected by ticket 12: it ships as a `catalog` Flyway migration, ADR-0018, because `demo` never runs in `prod`)*, and there are no admin endpoints to edit categories. One category per product. |
| Product status | Redesigned *(settled)* | `ACTIVE`/`HIDDEN`/`ARCHIVED` style, with no soft-delete column. The draft and publish rules are left to the spec. |
| *Implied:* seller product and variant management | Added | Seller. Create and edit products, manage variants, options and images, and move a product between active, hidden and archived. |
| *Implied:* keyword search and relevance sort | Added | Public, in `storefront`, using PostgreSQL full-text search *(settled)*. |
| *Implied:* autocomplete | Removed | Deferred. |

### 6. Inventory

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Stock per variant, reserve at checkout, fulfil on receipt | Retained | System. Releasing a reservation on cancel or expiry belongs to ticket 10. |
| *Implied:* seller stock management | Added | Seller. Sets the on-hand quantity through `catalog`'s seller variant endpoints, which call `InventoryApi`. This adds a new edge, `catalog → inventory` ([ADR-0016](../../../docs/adr/0016-catalog-calls-inventory-for-seller-stock.md)). Reservations stay internal. |

### Follow-on edits made

- [ADR-0016](../../../docs/adr/0016-catalog-calls-inventory-for-seller-stock.md), with `catalog`'s row in the `architecture.md` module table amended to match.
- `CONTEXT.md`: Shop status no longer mentions approval. Added **Category**.

## Comments

Grilling log (2026-11-29). In round 1 (8 questions) the user accepted every recommendation.
