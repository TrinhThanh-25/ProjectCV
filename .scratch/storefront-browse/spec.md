# Storefront browse

Status: ready-for-agent
Agreed with the user (2026-12-22/23) over three rounds of grilling (Q1–Q21). Every recommendation was accepted. Three points were settled while writing, each following an accepted answer or a standard: a Product's `inStock` is computed at query time (Q11 "derives", Q13 (a)), not stored, so two stock events can't race on it; the Shop page ticket comes before the Product list ticket, so every P1 story is covered before the one P2 story (specs.md#tickets); and Product create leaves `@Idempotent` for the writer path, because the slug retry catches a unique violation (concurrency.md#idempotent-requests, the two-paths draft ADR).
Amended 2026-12-23 after the ticket review: Product create's new edge `catalog → platform::api` gets [its own draft ADR](../../docs/adr/draft-catalog-depends-on-platform-for-idempotency.md) (F-01); Options and Variants are child tables, not `jsonb` (F-02, persistence.md Types); security.md and the API filter chain are in the documents to change (F-03); the unknown-parameter rule is this list's own, not api.md's (F-04); `Slugs` joins the `shared` row (F-05); projection tables carry `created_at` and `updated_at` like child rows (F-06).
Roadmap: step 8 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It creates the `storefront` module and settles the details of Shop visibility.
Blocked by: none. It builds on [Seller shop](../seller-shop/spec.md) (the Shop, its slug, `SellerSupport`) and [Catalog and stock](../catalog-and-stock/spec.md) (Products, Variants, Stock, `CatalogSupport`, the Product row lock).
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [ADR-0014](../../docs/adr/0014-storefront-read-model.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [versioned snapshots (draft ADR)](../../docs/adr/draft-projection-events-are-versioned-snapshots.md), [two idempotency paths (draft ADR)](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md), [`catalog` depends on `platform` (draft ADR)](../../docs/adr/draft-catalog-depends-on-platform-for-idempotency.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Product**, **Shop**, **Slug**, **Shop deactivation**, **Category**, **Variant**, **Option / Option value**, **Stock**, **On-hand quantity**, **Image**, **Publishing**).

## Problem Statement

Sellers can list Products, but nobody can see them. There is no public page for a Product or a Shop, no list to browse, and no filter by Category or price. A Buyer arriving from a link has no readable address to follow, because Products have no Slug. `cart` (step 9) needs a Product page to add from.

## Solution

Anyone, signed in or not, can browse the platform. The Product list shows cards for every visible Product, newest first, and filters by Category (with its sub-categories), price range, Shop and stock, and sorts by price. Pages are fetched with a cursor. A Product's page, at its Slug, shows its photos, Options, Variants with their prices and how many are in stock, and the Shop it belongs to. A Shop's page, at its Slug, shows its profile and how many Products it has listed.

Behind this, `catalog`, `shop` and `inventory` publish a snapshot event after each write, and the new `storefront` module keeps its own copy of what Buyers see. A Seller's change shows up a moment later. Sold count, ratings and follower counts join these pages with their owners (steps 11, 16, 17).

## User Stories

### Product Slug

1. [P1] As a Seller, I want each Product I create to get a Slug made from its name, so that its public page has a readable address.
   - Independent test: create two Products named "Áo thun" → the responses' `slug` are `ao-thun` and `ao-thun-2`.
2. [P1] As a Seller, I want my Product's Slug to stay the same when I rename it, so that links to it keep working.
   - Independent test: rename the Product → `slug` unchanged in `GET /api/v1/seller/products/{id}`.

### Product page

3. [P1] As a Buyer, I want to open a published Product's page by its Slug, with its name, description, Images, Category path, Options, Variants with prices, price range and Shop, so that I can decide whether to buy it.
   - Independent test: a Seller publishes a Product → an anonymous `GET /api/v1/products/{slug}` returns 200 with those fields.
4. [P1] As a Buyer, I want a Product that is hidden, archived or unknown to answer not found, so that I never see what a Seller hasn't listed.
   - Independent test: hide the Product → `GET` returns 404 `STOREFRONT_PRODUCT_NOT_FOUND`, the same body as an unknown Slug.
5. [P1] As a Buyer, I want the Products of a deactivated Shop to answer not found, until the Seller reactivates it.
   - Independent test: deactivate the Shop → 404. Reactivate → 200.
6. [P1] As a Seller, I want my edits to a published Product (name, description, Images, Variant prices, new Variants) to show on its page, so that Buyers see what I sell today.
   - Independent test: change a Variant's price → the page shows the new price and price range.

### Stock on the Product page

7. [P1] As a Buyer, I want each Variant to show how many are available and whether it is in stock, so that I know what I can buy.
   - Independent test: set On-hand to 0 → that Variant shows `available: 0, inStock: false`. Set it to 5 → `5, true`. A sold-out Product stays visible.

### Shop page

8. [P1] As a Buyer, I want to open a visible Shop's page by its Slug, with its name, description, address line, logo, banner, joined date and active product count, so that I know who I'm buying from.
   - Independent test: a Shop with two active Products and one hidden → `GET /api/v1/shops/{slug}` returns 200 with `activeProductCount: 2`.
9. [P1] As a Buyer, I want a Shop that is deactivated, has no active Product, or is unknown to answer not found.
   - Independent test: a new Shop with no published Product → 404 `STOREFRONT_SHOP_NOT_FOUND`. Publish one → 200.

### Product list

10. [P1] As a Buyer, I want a list of every visible Product as cards (Slug, name, first Image, min and max price, in stock, Shop Slug and name), newest first, a page at a time, so that I can browse.
    - Independent test: three published Products, `size=2` → two newest cards and a `nextCursor`; the cursor returns the third and `nextCursor: null`.
11. [P1] As a Buyer, I want to filter by a Category and get its sub-categories' Products too, so that I can browse a department.
    - Independent test: Products in two leaves under one parent → `?category=<parent>` lists both, `?category=<leaf>` lists one.
12. [P1] As a Buyer, I want to filter by a price range, so that I see what I can afford.
    - Independent test: a Product priced 100 000–300 000 matches `minPrice=250000`, and not `maxPrice=50000`. `minPrice` above `maxPrice` → 400 `VALIDATION_FAILED`.
13. [P1] As a Buyer, I want to sort by lowest price, up or down, so that I can find the cheapest or the best.
    - Independent test: `sort=priceAsc` and `sort=priceDesc` return the cards in min-price order, stable across cursor pages.
14. [P1] As a Buyer, I want to list one Shop's Products, so that I can browse a Shop I like.
    - Independent test: `?shop=<slug>` lists only that Shop's visible Products; an unknown Slug lists none.
15. [P1] As a Buyer, I want a clear error for a parameter, sort or cursor the list doesn't know, so that a typo doesn't silently show the wrong list.
    - Independent test: `?colour=red`, `?sort=rating` and a tampered cursor each → 400.
16. [P2] As a Buyer, I want to show only Products with a Variant in stock, so that I don't open sold-out pages.
    - Independent test: one Product sold out and one in stock → `?inStock=true` lists only the second.

## Non-Functional Requirements

| # | Area | Requirement | How it is checked |
|---|---|---|---|
| 1 | Security | The three `GET` endpoints are public (`permitAll`) and nothing else under `storefront` is mapped. | `SecuredEndpointsIT` public list. |
| 2 | Security | A not-visible Product or Shop answers exactly like an unknown Slug (same status, code and body). | `ProductPageIT`, `ShopPageIT`. |
| 3 | Security | Public responses never carry a Seller's User ID, a SKU, On-hand or reserved quantities, a Product's or Shop's status, or anything of a hidden or archived Product. | Response records hold no such field (review); `ProductPageIT` asserts the field set. |
| 4 | Limits | `size` defaults to 20, max 100. `minPrice` and `maxPrice` are ≥ 0 and not reversed. `sort` is one of `newest` (default), `priceAsc`, `priceDesc`. | `ProductListIT`. |
| 5 | Consistency | Pages are eventually consistent: a Seller's write shows once its listener has run. Tests wait for it with Awaitility, at most 5 s. Checkout will reserve stock synchronously, so a stale `available` can't oversell (ADR-0014). | Every `storefront` IT. |
| 6 | Concurrency | Snapshots of one row applied in any order and any number of times leave the newest one. | `ProductProjectionRaceIT`, `StockProjectionRaceIT`, `ShopProjectionRaceIT`; duplicate-delivery tests. |
| 7 | Performance | The list, Product page and Shop page each run a fixed number of queries, whatever the page size or number of Variants. | `QueryCounter` guards in each IT. |
| 8 | Performance | The list's filters and sorts are served by indexes on `storefront_products` (status + sort key, the Category path GIN, Shop). | Review of the migration. |
| 9 | Rate limits | None in the app: the Caddy per-IP limits arrive with `production-deploy` (OD-05). | n/a |
| 10 | Retention | Projection rows are never deleted. An archived Product's row stays, hidden. | n/a |
| 11 | Observability | No INFO line per event. A stale or repeated snapshot that is ignored logs the ID and both versions at DEBUG. A failed listener is left to Modulith's own logging and its re-send on restart. The address line is never logged. | Review. |

## Implementation Decisions

### Modules and edges
- **`storefront`** is a new module, events only (ADR-0014). It listens to `catalog::event`, `shop::event` and `inventory::event`, plus each publisher's `::id` the events carry, declared in its `package-info` (ADR-0037). No module depends on it. It builds Image URLs with `shared`'s `ImageUrls` and `ImageResponse`, as `shop` does.
- **`catalog`**, **`shop`** and **`inventory`** each gain an `event` named interface with one snapshot event ([versioned snapshots](../../docs/adr/draft-projection-events-are-versioned-snapshots.md)). Each is published with `ApplicationEventPublisher` in the writer, inside the write's transaction, after the write.
- **`catalog`** gains the edge `platform::api` for `IdempotencyApi` and `IdempotentRequest` only ([draft ADR](../../docs/adr/draft-catalog-depends-on-platform-for-idempotency.md)), because Product create takes its key in its writer (below).
- Listeners are `@ApplicationModuleListener`s. Each one's work is one conditional statement on its own table, plus, for a Product snapshot that applied, replacing that Product's child rows; so the listener is the writer (transactions.md).

### Events
- `ProductChangedEvent`: Product ID, Shop ID, `version`, status, Slug, name, description, Category path (ancestor IDs, root → leaf), ordered Image IDs, first publication time, Options (ID, name, ordered values with ID and value), Variants (ID, option value IDs, price, Image ID or null). Published after every write to a Product: create, edit, publish, hide, archive, and every Option, Variant and Image write.
- `ShopChangedEvent`: Shop ID, `version`, Slug, name, description, address line, logo and banner Image IDs, status, joined time (`createdAt`). Published on create, edit, deactivate and reactivate.
- `StockChangedEvent`: Variant ID, `version`, `available`. Published on create and set On-hand. Deleting a Variant publishes none: the next Product snapshot no longer lists it. Reservations in `order-lifecycle` will publish the same event.
- **Version:** the Product's and Shop's JPA `version`. `ProductRepository.lockByIdAndShopId` takes `PESSIMISTIC_FORCE_INCREMENT`, so every write under the Product lock bumps it. `stocks` gains `version bigint`, which every stock statement increments.

### Storefront rules
- **Visibility** (CONTEXT.md **Product**, **Shop**): a Product is visible ⇔ its row is `ACTIVE` and its Shop's row is `ACTIVE`. A Shop is visible ⇔ its row is `ACTIVE` and it has at least one `ACTIVE` Product row. Computed at query time inside `storefront`'s own tables. A Product whose Shop row hasn't arrived is not visible. The planned `SUSPENDED` counts as not active with no change.
- **Applying a snapshot:** `INSERT … ON CONFLICT (id) DO UPDATE … WHERE <table>.version < EXCLUDED.version` (ADR-0029). Zero rows changed means stale or repeated: ignored. A Product snapshot that applied then replaces the Product's Option, Option value and Variant rows (delete, insert) in the same transaction. The upsert holds the Product row's lock, so a second snapshot of the same Product waits and is then checked against the new version.
- **`inStock`:** a Variant is in stock ⇔ its `storefront_stocks.available > 0`. A Variant with no stock row yet counts as `available: 0`. A Product card is in stock ⇔ any of its `storefront_variants` rows is. Both computed at query time.
- **Price:** each Product row stores its min and max Variant price, computed from the snapshot. A price filter matches if [min, max] overlaps [`minPrice`, `maxPrice`]. Price sorts use the min price.
- **Category filter:** `category_path @> ARRAY[:category]`. An unknown Category or Shop Slug lists nothing (no 404).
- **Keyset cursor:** opaque (Base64URL of the sort, its key and the Product ID). Order: `newest` = first publication time desc, ID desc; `priceAsc` = min price asc, ID asc; `priceDesc` = min price desc, ID desc. A cursor that doesn't decode, or was made for another sort, is 400 `VALIDATION_FAILED`. Uses `KeysetPageRequest` and `KeysetPage` from `shared`.
- **Category path** is returned as IDs only. The client resolves names from `catalog`'s `GET /api/v1/categories`.

### Product Slug (in `catalog`)
- Generated once at create, from the name, by the Shop rule: `ShopSlugs` moves to `shared` as `Slugs`, a text utility with no business rule, with the fallback word as a parameter (`shop`, `product`). architecture.md's `shared` row names it. Unique across the platform (`uk_products_slug`), at most 100 characters before its suffix. Never changes on rename. Returned as `slug` in the Seller Product responses.
- A slug conflict is retried once, like Shop create. That catch means Product create leaves `@Idempotent` and takes its key in its writer, like Shop create (concurrency.md#idempotent-requests), through the new `catalog → platform::api` edge.
- Migration: add `slug varchar(110)`, fill existing rows with `id::text`, then `NOT NULL` and `uk_products_slug`.

### Schema
New migration folder `db/migration/storefront`:
- `storefront_products`: `id` PK, `shop_id`, `version`, `status`, `slug` unique, `name`, `description`, `category_path uuid[]`, `image_ids uuid[]`, `first_published_at`, `min_price`, `max_price`. Indexes: `(status, first_published_at DESC, id DESC)`, `(status, min_price, id)`, GIN on `category_path`, `(shop_id, status)`.
- `storefront_product_options`: `id` PK (the Option's ID), `product_id`, `position`, `name`. Index on `product_id`.
- `storefront_product_option_values`: `id` PK (the value's ID), `option_id`, `position`, `value`. Index on `option_id`.
- `storefront_variants`: `id` PK (the Variant's ID), `product_id`, `position`, `price_amount`, `price_currency`, `image_id`, `option_value_ids uuid[]`. Index on `product_id`.
- `storefront_shops`: `id` PK, `version`, `slug` unique, `name`, `description`, `address_line`, `logo_image_id`, `banner_image_id`, `status`, `joined_at`.
- `storefront_stocks`: `variant_id` PK, `version`, `available`.
- Every table carries `created_at` and `updated_at`, like a child row (persistence.md), set from the injected `Clock` by the listener. `version` is the source row's, never `@Version`.
- Foreign keys only from a child table to its parent inside `storefront` (`ON DELETE CASCADE`, within one module), none to another module's table: rows arrive in any order. `status` columns are `varchar` with a `CHECK` on the source's values.
- persistence.md's table ownership map gains the six tables.

### API contract
- `GET /api/v1/products?category&minPrice&maxPrice&inStock&shop&sort&cursor&size` → `KeysetPage<ProductCardResponse>`: `slug`, `name`, `image` (first Image), `minPrice`, `maxPrice`, `inStock`, `shop { slug, name }`. Prices as `Money`, as in the Seller responses.
- `GET /api/v1/products/{slug}` → `ProductPageResponse`: `slug`, `name`, `description`, `images`, `categoryPath`, `options [{ id, name, values [{ id, value }] }]`, `variants [{ id, optionValueIds, price, image, available, inStock }]`, `minPrice`, `maxPrice`, `shop { slug, name, logo }`.
- `GET /api/v1/shops/{slug}` → `ShopPageResponse`: `slug`, `name`, `description`, `addressLine`, `logo`, `banner`, `joinedAt`, `activeProductCount`.
- `StorefrontErrorCode`: `STOREFRONT_PRODUCT_NOT_FOUND` (404), `STOREFRONT_SHOP_NOT_FOUND` (404).
- An unknown query parameter → 400 `VALIDATION_FAILED`, for this list only (Q6, as in legacy). api.md has no such rule, and other lists are unchanged.

### Documents changed, each with the ticket that makes it true
- api.md: keyset pagination and slug addressing move from Planned to rules (tickets 02, 05).
- security.md: the public reads gain each `GET`, and the API filter chain makes it `permitAll` (02, 04, 05).
- architecture.md: the `shared` row names `Slugs`, and the `catalog` row gains `platform::api` (01).
- architecture.md: `storefront` row becomes built (02); `catalog`, `shop` and `inventory` rows gain their events (02, 03).
- persistence.md: the table ownership map (02); `stocks.version` (03).
- ADR-0014's pointer is in the draft ADR, which is committed with ticket 02.

## Testing Decisions

### What a good test is here
Each story is checked through the public API: a Seller acts through `SellerSupport` and `CatalogSupport`, then an anonymous request waits with Awaitility until the page shows it. Listener rules (ordering, duplicates) are checked by publishing the event directly, as `RecipientEventOrderingIT` does.

### Seams
- `Slugs` gets a unit test (moved from `ShopSlugsTest`).
- The cursor codec gets a unit test (round trip, tampered input, wrong sort).
- Everything else is cheapest through the API and the listeners.

### Prior art
- `RecipientDirectoryModuleIT` and `RecipientEventOrderingIT`: listener ITs, ordering, duplicates.
- `AdminShopListIT` and `SellerProductListIT`: page size, sort whitelist, `QueryCounter`.
- `RaceSupport.raceAll` and `PublishRaceIT`: race tests.
- `SellerSupport`, `CatalogSupport`, `CatalogFixtures`, `SeededCategories`, `ConfirmedImages`.

## Out of Scope

| What | Owner |
|---|---|
| Sold count, product and shop ratings, review count, follower count, and sorts or filters on them | Added with their owners: `order-lifecycle` (11), `reviews` (16), `wishlist-and-follows` (17) (Q2) |
| Followed-shops feed, product cards by IDs | `recommendations-and-feed` (18) |
| Keyword search, relevance sort | `keyword-search` (19) |
| A Seller previewing their own hidden Product or Shop on the public page | Rejected: the Seller endpoints already show them (Q4) |
| A `storefront` Category endpoint, or a tree that hides empty Categories | Rejected: the list with `?category=` and `catalog`'s tree are enough (Q8) |
| Category names stored in `storefront` | Rejected: a migration renaming a Category publishes no event, so they'd go stale (Q14) |
| Offset pages and total counts on buyer lists | Rejected: keyset pages (Q5, api.md) |
| A nested `/shops/{slug}/products` | Rejected: the list with `?shop=` (Q16) |
| A projection rebuild job or endpoint | Rejected for now: nothing deployed; recreate the local database (Q15) |
| HTTP caching, app-level rate limits | Rejected for now (Q17); Caddy limits in `production-deploy` |
| Per-action events (`ProductPublished`…) or field change times | Rejected: the draft ADR (Q9, Q10) |
| Options and Variants as `jsonb` on the Product row | Rejected: persistence.md allows `jsonb` for opaque payloads only (ticket review F-02) |
| A stored `inStock` flag on the Product row | Rejected: two stock events would race on it; computed at query time |
| Reservations and their `StockChangedEvent` | `order-lifecycle` (11–13) |

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before the P2 story. Ticket 05 holds the one P2 story (16), built and tested after its P1 stories, as the user agreed (Q18). Each ticket carries its Requirements → tests table and its Contended writes line (specs.md#tickets).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-product-slug.md) | Product Slug (`catalog → platform::api`) | none | 1, 2 | Slug uniqueness (`ProductSlugRaceIT`) |
| [02](issues/02-projection-and-product-page.md) | Projection and Product page (`storefront` is born) | 01 | 3–6 | snapshot apply (`ProductProjectionRaceIT`, `ShopProjectionRaceIT`) |
| [03](issues/03-stock-on-the-product-page.md) | Stock on the Product page | 02 | 7 | stock apply (`StockProjectionRaceIT`) |
| [04](issues/04-shop-page.md) | Shop page | 02 | 8, 9 | none (a read) |
| [05](issues/05-product-list.md) | Product list | 03, 04 | 10–16 | none (a read) |

04 and 05 share `storefront`'s web and query classes, so they run one after the other. 05 needs 03 for the `inStock` card field and filter.

## Further Notes

- `cart` (step 9) adds by Variant ID, which the Product page returns. It will read prices and status through a `CatalogApi`, not through `storefront`.
- The roadmap's step 8 scope ("Public product list, product detail, shop page, category reads") is unchanged. "Category reads" is the `?category=` filter plus `catalog`'s existing tree.
