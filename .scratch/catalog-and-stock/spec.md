# Catalog and stock

Status: ready-for-agent
Agreed with the user (2026-12-14) over three rounds of grilling (Q1–Q26). Every recommendation was accepted, except Q22: a Variant's Image is its own and need not be one of its Product's Images. Two points follow the standards over the grilling answers: edits are `PUT` full replaces, not `PATCH` (api.md forbids `PATCH`), and the P2 stories have their own tickets after every P1 ticket (specs.md#tickets), so the four tickets of Q25 become six.
Roadmap: step 7 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It creates the `catalog` and `inventory` modules and settles the product draft and publish rules.
Blocked by: none. It builds on [Seller shop](../seller-shop/spec.md) (the Shop, `SellerSupport`) and [Media upload](../media-upload/spec.md) (`MediaApi.requireUsable`, `ImageResponse`, `ImageUrls`).
Rules: [architecture.md](../../docs/standards/architecture.md), [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [ADR-0016](../../docs/adr/0016-catalog-calls-inventory-for-seller-stock.md), [ADR-0018](../../docs/adr/0018-reference-data-in-flyway-migrations.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Category**, **Product**, **Publishing**, **Variant**, **Option / Option value**, **Stock**, **On-hand quantity**, **Shop**, **Shop deactivation**, **Image**).

## Problem Statement

A Seller has a Shop but nothing to sell in it. There is no Category tree to file Products under, no way to describe a Product with its photos, no way to offer it in colours and sizes at their own prices, and no way to say how many units are on hand. `storefront-browse` (step 8) and `cart` (step 9) have nothing to show or buy until Products, Variants and Stock exist.

## Solution

Anyone can read the platform's Category tree. A Seller creates Products in their Shop: a name, a description, one leaf Category and up to nine ordered Images. A new Product is hidden. The Seller adds up to three Options (colour, size) with their values, then the Variants they sell, each with a SKU, a price in VND, an optional Image of its own and an On-hand quantity. A Product with no Options has a single Variant.

When a Product has a Variant and an Image, and the Shop is active, the Seller publishes it. The Seller can hide it again, or archive it for good. Sellers list and open their own Products, with status filter and name search.

## User Stories

### Category tree
1. As anyone, signed in or not, I want to read the whole Category tree, so that I can pick a Category or browse by one.

### Creating, editing and reading my Products
2. As a Seller, I want to create a Product with a name, an optional description, a leaf Category and an ordered list of my Images, so that I can start listing what I sell.
3. As a Seller, I want a new Product to start hidden, so that Buyers don't see it before it's ready.
4. As a Seller, I want a Category that doesn't exist or isn't a leaf refused, so that every Product sits where Buyers will look for it.
5. As a Seller, I want invalid input refused with a clear error (a blank name, a name over 200 characters, a description over 5000, more than 9 Images, the same Image twice), so that I can correct it.
6. As a Seller, I want an Image that isn't mine, isn't confirmed or doesn't exist refused without being told which, so that nobody can borrow another User's picture.
7. As a Seller, I want to read my Product with its Options, Variants, prices and On-hand quantities, so that I see it as I built it.
8. As a Seller, I want to list my Products newest first, with pages, so that I can find what I've listed.
9. As a Seller, I want to replace my Product's name, description, Category and Image list, so that I can keep it accurate.
10. As a Seller, I want another Shop's Product to look as if it doesn't exist, so that nobody can read or edit Products that aren't theirs.
11. As a Seller who has no Shop yet, I want the Product endpoints to say I have no Shop, so that the client knows to send me to create one.
12. As a Buyer who isn't a Seller, I want the seller Product endpoints refused, so that only Sellers list Products.

### Options, Variants and Stock
13. As a Seller, I want to add an Option with its values to my Product (at most 3 Options of at most 20 values each), so that I can describe how its Variants differ.
14. As a Seller, I want to create a Variant that picks one value of each Option, with a SKU, a price above 0, an optional Image of my own and an optional On-hand quantity, so that I can sell that exact combination.
15. As a Seller of a Product with no Options, I want exactly one Variant with no values, and a second one refused, so that a simple Product stays simple.
16. As a Seller, I want a Variant that misses an Option, picks two values of one Option or picks a value of another Product refused, and a combination that another Variant already has refused, so that each Variant is one distinct combination.
17. As a Seller, I want a SKU already used by any Variant in my Shop refused, in any case, while other Shops may use the same SKU, so that my SKUs identify my Variants.
18. As a Seller, I want adding an Option refused once the Product has a Variant, so that no Variant is left without a value for it.
19. As a Seller, I want a 101st Variant, a 4th Option or a 21st value refused, so that a Product stays within the limits.
20. As a Seller, I want to replace a Variant's SKU, price and Image, so that I can correct it or change the price, with the new price applying at once.
21. As a Seller, I want to set a Variant's On-hand quantity, so that Buyers can buy only what I have.
22. As a Seller, I want a negative On-hand quantity refused, and one below the quantity Reservations hold refused, so that Stock never goes negative.

### Publishing
23. As a Seller, I want to publish my Product, so that Buyers can find it.
24. As a Seller, I want publishing refused while my Product has no Variant or no Image, or while my Shop isn't active, with the reason, so that I know what to fix.
25. As a Seller, I want publishing an already active Product to succeed and change nothing, so that a retried request does no harm.
26. As a Seller, I want the first publication time set once, when the Product is first published, so that "newest" means newly listed.
27. As a Seller, I want emptying the Image list of an active Product refused, so that a listed Product always has a picture.

### Option edits and Variant removal
28. As a Seller, I want to rename an Option and its values, and add values, at any time, so that I can fix typos and offer new combinations.
29. As a Seller, I want to remove a value no Variant uses, and that removal refused while a Variant uses it, so that no Variant loses its combination.
30. As a Seller, I want to remove an Option while my Product has no Variant, and that refused once it has one, so that I can restructure a Product before I build its Variants.
31. As a Seller, I want to delete a Variant of a Product I have never published, so that I can clean up mistakes before listing.
32. As a Seller, I want deleting a Variant refused once the Product has ever been published, so that a Variant a Buyer may have seen never disappears. I set its On-hand quantity to 0 instead.

### Hiding and archiving
33. As a Seller, I want to hide an active Product, and publish it again later, so that I can pause one listing.
34. As a Seller, I want to archive a Product, so that I retire it for good while orders that name it stay intact.
35. As a Seller, I want every change to an archived Product refused, so that it stays exactly as it was retired.
36. As a Seller, I want hiding, archiving, and repeating an action my Product already has, to behave the same as publishing does, so that every status action is safe to retry.

### Listing and my Shop's status
37. As a Seller, I want to filter my list by status and search it by part of the name, so that I can find one Product among many.
38. As a Seller whose Shop is deactivated, I want to keep creating and editing Products, though not publish them, so that I can prepare while paused.
39. As a Seller, I want deactivating my Shop to leave my Products' statuses as they are, so that reactivating it brings my listings back.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built. "A Seller" is made with `SellerSupport` (register, verify, become a Seller, create a Shop), and Images with `ConfirmedImages`.

| Stories | Priority | Independent test |
|---|---|---|
| 1 | P1 | `GET /api/v1/categories` without a token: 200, the roots in `position` order, each with nested `children`, no node deeper than 3 levels, and every seeded Category present once. |
| 2, 3, 7 | P1 | `POST /api/v1/seller/products` with a name, a description, a leaf Category and two Images: 201 with `status: HIDDEN`, `firstPublishedAt: null`, the Images in order with `urls` equal to `ImageUrls.of(id)`, and empty `options` and `variants`. `GET /{id}` returns the same body. |
| 4 | P1 | A random UUID and a root Category each return 422 `CATALOG_CATEGORY_NOT_USABLE`, and nothing is stored. |
| 5 | P1 | Each boundary returns 400 `VALIDATION_FAILED` on `POST` and on `PUT`, and nothing is stored. |
| 6 | P1 | Another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, on `POST` and on `PUT`. |
| 8 | P1 | Create three Products: `GET /api/v1/seller/products` returns them newest first with `page` metadata, and not another Seller's. `size=101` returns 400, and an unknown sort returns 400. |
| 9 | P1 | `PUT /{id}` with a new name, no description, another leaf Category and the Images reversed: 200, and `GET` shows exactly that. |
| 10 | P1 | Another Seller's Product ID returns 404 `CATALOG_PRODUCT_NOT_FOUND` on every `/api/v1/seller/products/{id}/**` endpoint, and nothing changes. |
| 11 | P1 | A Seller without a Shop gets 404 `SHOP_NOT_FOUND` on `POST` and on the list. |
| 12 | P1 | A verified User without `SELLER` gets 403 on every `/api/v1/seller/products/**` endpoint. |
| 13 | P1 | `POST /{id}/options` with `{ name: "Colour", values: ["Red","Blue"] }`: 201 with the Option and its value IDs. A value repeated in another case returns 400. |
| 14 | P1 | With Options colour and size, `POST /{id}/variants` with one value of each, a SKU, a price, an own Image and `onHand: 5`: 201, and the detail shows the Variant with `onHand: 5`. Without `onHand` it shows 0. The `stocks` row has `available` 5 and `reserved` 0. |
| 15 | P1 | On a Product with no Options, a Variant with no values: 201. A second one: 409 `CATALOG_COMBINATION_TAKEN`. |
| 16 | P1 | A Variant missing a value, with two values of one Option, or with another Product's value: 422 `CATALOG_COMBINATION_INVALID`. A repeated combination: 409 `CATALOG_COMBINATION_TAKEN`. |
| 17 | P1 | A SKU used on another Product of the same Shop, in another case: 409 `CATALOG_SKU_TAKEN`. The same SKU in another Seller's Shop: 201. |
| 18 | P1 | After one Variant exists, `POST /{id}/options` returns 409 `CATALOG_OPTIONS_LOCKED`. |
| 19 | P1 | A 4th Option and a 101st Variant each return 422 `CATALOG_LIMIT_EXCEEDED`. An Option sent with 21 values returns 400 `VALIDATION_FAILED`: the value count is the shape of one request, like the 9-Image limit (review finding F-04, 2026-12-14). |
| 20 | P1 | `PUT /{id}/variants/{variantId}` with a new SKU, price, no Image and the same `onHand`: 200, and the detail shows them. |
| 21 | P1 | `PUT /{id}/variants/{variantId}` with its SKU, price and Image unchanged and `onHand: 12`: 200, and the detail shows 12. |
| 22 | P1 | `onHand: -1` returns 400. With `reserved` set to 4 by SQL arrangement, `onHand: 3` returns 409 `INVENTORY_ON_HAND_BELOW_RESERVED` and `onHand: 4` returns 200 with `available` 0. |
| 23, 26 | P1 | With a Variant and an Image, `POST /{id}/publish`: 200 with `status: ACTIVE` and `firstPublishedAt` equal to the test `Clock`'s instant. |
| 24 | P1 | Publishing with no Variant, with no Image, and with the Shop deactivated each return 409 `CATALOG_PRODUCT_NOT_PUBLISHABLE`, with a `detail` that names the reason, and the status stays `HIDDEN`. |
| 25 | P1 | Publishing twice: both 200, and the second leaves `firstPublishedAt` unchanged after the `Clock` moves on. |
| 27 | P1 | On an active Product, `PUT /{id}` with `imageIds: []` returns 422 `CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE`, and the Images are unchanged. On a hidden Product it returns 200. |
| 28 | P2 | After Variants exist, `PUT /{id}/options/{optionId}` renaming the Option and one value, and adding a value: 200, and the Variants still show their value IDs. |
| 29 | P2 | `PUT` without a value a Variant uses: 409 `CATALOG_OPTION_VALUE_IN_USE`, nothing changed. Without an unused value: 200, and it's gone. |
| 30 | P2 | `DELETE /{id}/options/{optionId}` with no Variants: 204. With a Variant: 409 `CATALOG_OPTIONS_LOCKED`. |
| 31, 32 | P2 | `DELETE /{id}/variants/{variantId}` on a never-published Product: 204, and its `stocks` row is gone. After publish, then hide: 409 `CATALOG_VARIANT_PUBLISHED`. |
| 33 | P2 | Publish, then `POST /{id}/hide`: 200 `HIDDEN`. Publish again: 200 `ACTIVE`, `firstPublishedAt` unchanged. |
| 34, 35 | P2 | `POST /{id}/archive`: 200 `ARCHIVED`. Then `PUT /{id}`, an Option, Variant or stock write, `publish` and `hide` each return 409 `CATALOG_PRODUCT_ARCHIVED`, and `GET` still returns the Product. |
| 36 | P2 | `hide` on a hidden Product and `archive` on an archived one each return 200 unchanged. |
| 37 | P2 | `?status=HIDDEN` returns only hidden Products, `?name=` matches part of the name in any case, and an unknown status returns 400. |
| 38 | P2 | With the Shop deactivated, `POST`, `PUT` and a Variant create return 2xx, and publish returns 409 `CATALOG_PRODUCT_NOT_PUBLISHABLE`. |
| 39 | P2 | Publish, deactivate the Shop, reactivate it: the Product is `ACTIVE` throughout. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | `GET /api/v1/categories` is public (`permitAll`). Every `/api/v1/seller/products/**` endpoint needs `SELLER`. | `SecuredEndpointsIT` (401, with the categories endpoint added to its public list), story 12 test (403). |
| Security | The Seller's Shop is always resolved from the caller (security.md, "Seller shop ID"). A Product is loaded scoped to that Shop, so another Shop's Product, Option or Variant returns 404 `CATALOG_PRODUCT_NOT_FOUND`, never 403. | Story 10 test. |
| Security | A refused Product or Variant Image returns one code, `MEDIA_IMAGE_NOT_USABLE`, whether it is unknown, another User's or `PENDING`. | Story 6 test, and the Variant case in ticket 03. |
| Limits | Name: trimmed, 1–200. Description: trimmed, at most 5000, optional, blank stored as null. Images: 0–9 per Product, no repeats. Option name: trimmed, 1–30. Option value: trimmed, 1–50, unique within its Option ignoring case. Options: at most 3. Values: at most 20 per Option. Variants: at most 100 per Product. SKU: trimmed, 1–64. Price: VND, above 0, whole đồng, at most 17 integer digits (`Money`). On-hand: 0 to 1,000,000. List `size` defaults to 20, maximum 100. A field over its limit returns 400 `VALIDATION_FAILED`, and a price with a fraction of a đồng returns 400 `MALFORMED_REQUEST` (`Money` refuses it while the body is read). The Option and Variant counts are state rules: 422 `CATALOG_LIMIT_EXCEEDED`. | API tests on each boundary: story 5's test for Product fields, `ProductVariantIT.invalidInputIsRejectedAtEachBoundary` and `ProductOptionIT.invalidInputIsRejectedAtEachBoundary` for the rest. |
| Timing | none | |
| Concurrency | Every write to a Product, its Images, Options or Variants, its status, and every stock write, first locks the Product row (`SELECT … FOR UPDATE`, scoped to the caller's Shop). That serialises the limits, the Options-locked, value-in-use, Variant-published and publish rules on one Product. | Race tests below. |
| Concurrency | SKU uniqueness is decided by the unique index on `(shop_id, lower(sku))`. Concurrent creates of one SKU on different Products of one Shop give one 201 and the rest 409 `CATALOG_SKU_TAKEN`. | `VariantSkuRaceIT` (story 17). |
| Concurrency | The Variant cap holds under concurrency: with 99 Variants, N concurrent creates give exactly one 201 and N−1 × 422 `CATALOG_LIMIT_EXCEEDED`. A combination is unique by the index on `(product_id, combination_key)`. | `VariantLimitRaceIT` (stories 15, 19). |
| Concurrency | Concurrent Option create and Variant create on a Product with no Variant leave either the Option with no Variant, or the Variant and a 409 `CATALOG_OPTIONS_LOCKED`, never a Variant missing a value. | `OptionsLockRaceIT` (story 18). |
| Concurrency | `first_published_at` is written only `WHERE first_published_at IS NULL`. N concurrent publishes all return 200 and leave one value; N concurrent re-publishes of a hidden Product keep the first value. | `PublishRaceIT` (stories 25, 26). |
| Concurrency | Setting on-hand is one conditional UPDATE: `available = :onHand - reserved WHERE variant_id = :v AND reserved <= :onHand`. A row count of 0 means 409 `INVENTORY_ON_HAND_BELOW_RESERVED`. `available` never goes negative, and concurrent sets leave `available + reserved` equal to one of the values sent. | `StockSetRaceIT` (stories 21, 22). |
| Concurrency | Product, Option and Variant edits are last-write-wins. The aggregate roots (Product, Option, Variant) carry `version` (persistence.md), but no endpoint takes `If-Match`, and writes serialise on the Product row, so none returns 409 `CONCURRENT_MODIFICATION`. | none (stated so no `If-Match` is added by accident) |
| Performance | The Category tree, the seller Product list and the seller Product detail each run a constant number of queries, whatever the size of the tree, the page or the Product. | `QueryCounter` tests in tickets 01, 02 and 03. |
| Retention | Products are never deleted, only archived. A Variant is hard-deleted, with its `stocks` row and option links, only while its Product has never been published. Removing an Image from a Product or Variant never deletes the Image (ADR-0009: no history kept). | Story 31–35 tests. |
| Observability | Creating, publishing and archiving a Product log the Product ID and Shop ID at INFO. Prices, SKUs and quantities are not logged. | Review. |

## Implementation Decisions

### Modules and edges
- **`catalog`** is a new module. It owns Categories, Products, Product Images, Options, Option values, Variants and prices, and serves `GET /api/v1/categories` (`web.buyer`, where architecture.md puts public endpoints; the first public read) and `/api/v1/seller/products/**` (`web.seller`). It allows `shared`, `media::api`, `identity::api` (`CurrentUserApi`, how every module reads the caller), `identity::id`, `shop::api`, `shop::id`, `inventory::api` (ADR-0016, ADR-0037) and `platform::exception` (the 400 for an Option value that is not the Option's).
- **`inventory`** is a new module. It owns Stock, serves no endpoint and depends only on `shared`. Its `InventoryApi` (`inventory::api`) takes plain Variant `UUID`s, since `inventory` can't see `catalog`'s types:
  - `create(UUID variantId, int onHand)`: inserts `available = onHand, reserved = 0`.
  - `setOnHand(UUID variantId, int onHand)`: the conditional UPDATE in the NFRs, throwing `INVENTORY_ON_HAND_BELOW_RESERVED`.
  - `onHand(Collection<UUID> variantIds)`: `Map<UUID, Integer>` of `available + reserved`, in one query.
  - `delete(UUID variantId)`: for a deleted Variant.
  Each runs inside the caller's transaction. Reservations, the availability-changed event and the reserve statement are left for `order-lifecycle`.
- **`shop`** gains its first public types:
  - `shop::id`: a new `ShopId` (`TypedId`). The Shop uses a plain UUID today.
  - `shop::api`: `ShopApi.sellerShop(UserId owner)` returns `SellerShop(ShopId id, boolean active)`, or throws `SHOP_NOT_FOUND`. `active` is `status == ACTIVE`, so the planned `SUSPENDED` will count as not active without a change here.
- architecture.md's `catalog`, `inventory` and `shop` rows become built rows with these edges, in the commit that creates each module. `catalog` depends on `shop` and `inventory`, and neither depends back, so the graph stays acyclic.

### Product rules
- **Create** (`POST`): trim and validate, check the Category is a leaf, check the Images with `MediaApi.requireUsable(imageIds, caller)`, insert with `status = HIDDEN`. Returns 201 with the detail.
- **Edit** (`PUT /{id}`, full replace): `name`, `description`, `categoryId`, `imageIds` (ordered). Omitted and `null` clear `description`; an omitted `imageIds` is `[]`. An active Product with `imageIds: []` is refused (`CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE`). The Image rows are replaced as a whole.
- **Status actions** are `POST /{id}/publish`, `/hide` and `/archive` (api.md, URL space), each returning 200 with the detail. Repeating the current status changes nothing.
  - `publish` (from `HIDDEN`): needs at least one Variant, at least one Image and `SellerShop.active`, else `CATALOG_PRODUCT_NOT_PUBLISHABLE` with a `detail` naming the first missing one, checked in that order. Sets `first_published_at` with the injected `Clock` when it is null.
  - `hide` (from `ACTIVE`): no precondition.
  - `archive` (from `HIDDEN` or `ACTIVE`): no precondition, and final.
  - Any write to an `ARCHIVED` Product, including `publish` and `hide`, returns `CATALOG_PRODUCT_ARCHIVED`. Reads still work.
- A Shop's deactivation doesn't touch its Products. Buyer visibility (an active Shop with at least one active Product) is `storefront`'s rule.
- Stock is not a publish condition: a sold-out Product stays listed.

### Option and Variant rules
- `POST /{id}/options` `{ name, values: [string] }` (1–20 values) creates an Option with its values, refused with `CATALOG_OPTIONS_LOCKED` once a Variant exists.
- `PUT /{id}/options/{optionId}` `{ name, values: [{ id?, value }] }` is a full replace: a value with an `id` keeps it and may rename it, one without adds it, and an existing value left out is removed. Removing a value a Variant uses is `CATALOG_OPTION_VALUE_IN_USE`. Allowed with Variants, since it never changes the set of Options.
- `DELETE /{id}/options/{optionId}`: 204, refused with `CATALOG_OPTIONS_LOCKED` once a Variant exists.
- `POST /{id}/variants` `{ optionValueIds: [uuid], sku, price, imageId?, onHand? }`: exactly one value of each of the Product's Options, else `CATALOG_COMBINATION_INVALID`. With no Options, `optionValueIds` is empty. `onHand` defaults to 0. The Variant and its `stocks` row are created in one transaction (`InventoryApi.create`). `imageId` is checked with `MediaApi.requireUsable` and is independent of the Product's Images.
- `PUT /{id}/variants/{variantId}` `{ sku, price, imageId?, onHand }`: full replace, `onHand` required. The combination never changes: a different combination is a new Variant. The Variant row and `InventoryApi.setOnHand` run in one transaction, so a refused On-hand leaves the SKU, price and Image unchanged too. There is no separate stock endpoint: api.md allows one level of nesting (review finding F-02, option (a), 2026-12-14).
- `DELETE /{id}/variants/{variantId}`: 204 while `first_published_at` is null, else `CATALOG_VARIANT_PUBLISHED`.
- **Combination key:** each Variant stores `combination_key`, its option value IDs sorted and joined with `,` (empty for a Product with no Options). The unique index `(product_id, combination_key)` makes each combination unique, and makes a second Variant of a Product with no Options a `CATALOG_COMBINATION_TAKEN`.
- **SKU:** unique per Shop ignoring case, archived Products included. A SKU stays taken after its Product is archived.

### Category tree
- A `catalog` migration (ADR-0018) inserts the tree with fixed UUIDv7 literals, so `demo` and tests can refer to them. About 8 roots and 30–50 leaves, at most 3 levels, Vietnamese names, adapted from the Tiki category list on `legacy/reference` (`data-collector/docs/tiki-catalog.md`). No Category image.
- `GET /api/v1/categories` returns `[{ id, name, children: [...] }]` for the whole tree, ordered by `position`, built from one query. A leaf has `children: []`.

### Schema
`catalog` migration folder (one Flyway history):
- `categories`: `id uuid` PK, `parent_id uuid NULL` FK to `categories`, `name varchar(100) NOT NULL`, `position int NOT NULL`, unique `(parent_id, name)` `NULLS NOT DISTINCT`, so two roots can't share a name either. Reference data: no auditing columns and no `version`.
- `products`: `id uuid` PK, `shop_id uuid NOT NULL` FK to `shops`, `category_id uuid NOT NULL` FK to `categories` (index `ix_products_category_id`), `name varchar(200) NOT NULL`, `description varchar(5000) NULL`, `status varchar(20) NOT NULL` with `CHECK (status IN ('ACTIVE','HIDDEN','ARCHIVED'))`, `first_published_at timestamptz NULL`, auditing columns and `version`. Index `(shop_id, created_at DESC)` for the seller list.
- `product_images`: `product_id` FK `ON DELETE CASCADE`, `image_id uuid NOT NULL` (no FK, as `users.avatar_image_id`), `position int NOT NULL`, PK `(product_id, position)`, unique `(product_id, image_id)`.
- `product_options`: `id`, `product_id` FK, `name varchar(30)`, `position`, auditing columns and `version` (an aggregate root, with its values as children, so it has its own repository), unique `(product_id, lower(name))`.
- `product_option_values`: `id`, `option_id` FK `ON DELETE CASCADE`, `value varchar(50)`, `position`, `created_at`, `updated_at` (a child row), unique `(option_id, lower(value))`.
- `variants`: `id`, `product_id` FK, `shop_id uuid NOT NULL` (copied from the Product, for the SKU index), `sku varchar(64)`, `price_amount numeric(19,2) NOT NULL CHECK (price_amount > 0)`, `price_currency char(3) NOT NULL CHECK (price_currency = 'VND')`, `image_id uuid NULL`, `combination_key varchar(200) NOT NULL`, auditing columns and `version`. Unique `(shop_id, lower(sku))` and `(product_id, combination_key)`.
- `variant_option_values`: `variant_id` FK `ON DELETE CASCADE`, `option_value_id` FK `ON DELETE RESTRICT`, PK `(variant_id, option_value_id)`.

`inventory` migration folder:
- `stocks`: `variant_id uuid` PK (no FK: `inventory` can't depend on `catalog`), `available int NOT NULL CHECK (available >= 0)`, `reserved int NOT NULL DEFAULT 0 CHECK (reserved >= 0)`, `updated_at timestamptz NOT NULL`. Not an aggregate root, so no `version`.

All new tables join persistence.md's table ownership map and `TableOwnershipTest`. **Money** moves from persistence.md#planned into the rules with this feature: `numeric(19,2)` plus `currency char(3)`, through one `@Embeddable` that converts to and from `shared`'s `Money`. concurrency.md#planned's Inventory section moves up as far as this feature builds it (the stock columns and the on-hand update). Reserving stays planned.

### API contract

| Method and path | Module | Body | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/categories` | catalog | — | 200 tree | — |
| `POST /api/v1/seller/products` | catalog | `{ name, description?, categoryId, imageIds }` | 201 detail | 400, 404 `SHOP_NOT_FOUND`, 422 `CATALOG_CATEGORY_NOT_USABLE`, 422 `MEDIA_IMAGE_NOT_USABLE` |
| `GET /api/v1/seller/products` | catalog | `?page&size&sort&status&name` | 200 page | 400, 404 `SHOP_NOT_FOUND` |
| `GET /api/v1/seller/products/{id}` | catalog | — | 200 detail | 404 |
| `PUT /api/v1/seller/products/{id}` | catalog | as `POST` | 200 detail | 400, 404, 409 `CATALOG_PRODUCT_ARCHIVED`, 422 (category, image, `CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE`) |
| `POST /api/v1/seller/products/{id}/publish` · `/hide` · `/archive` | catalog | — | 200 detail | 404, 409 `CATALOG_PRODUCT_NOT_PUBLISHABLE` (publish), 409 `CATALOG_PRODUCT_ARCHIVED` (publish, hide) |
| `POST /api/v1/seller/products/{id}/options` | catalog | `{ name, values }` | 201 option | 400, 404, 409 `CATALOG_OPTIONS_LOCKED`, 409 archived, 422 `CATALOG_LIMIT_EXCEEDED` |
| `PUT /api/v1/seller/products/{id}/options/{optionId}` | catalog | `{ name, values: [{ id?, value }] }` | 200 option | 400, 404, 409 `CATALOG_OPTION_VALUE_IN_USE`, 409 archived, 422 limit |
| `DELETE /api/v1/seller/products/{id}/options/{optionId}` | catalog | — | 204 | 404, 409 `CATALOG_OPTIONS_LOCKED`, 409 archived |
| `POST /api/v1/seller/products/{id}/variants` | catalog | `{ optionValueIds, sku, price, imageId?, onHand? }` | 201 variant | 400, 404, 409 `CATALOG_SKU_TAKEN`, 409 `CATALOG_COMBINATION_TAKEN`, 409 archived, 422 `CATALOG_COMBINATION_INVALID`, 422 limit, 422 image |
| `PUT /api/v1/seller/products/{id}/variants/{variantId}` | catalog | `{ sku, price, imageId?, onHand }` | 200 variant | 400, 404, 409 SKU, 409 `INVENTORY_ON_HAND_BELOW_RESERVED`, 409 archived, 422 image |
| `DELETE /api/v1/seller/products/{id}/variants/{variantId}` | catalog | — | 204 | 404, 409 `CATALOG_VARIANT_PUBLISHED`, 409 archived |

- **Detail:** `{ id, name, description, categoryId, status, images: [ImageResponse], options: [option], variants: [variant], firstPublishedAt, createdAt, updatedAt }`.
- **Option:** `{ id, name, values: [{ id, value }] }`, in `position` order.
- **Variant:** `{ id, optionValueIds, sku, price: Money, image: ImageResponse | null, onHand }`. `onHand` comes from `InventoryApi.onHand` in one call per response.
- **List item:** `{ id, name, status, image: ImageResponse | null (the first), variantCount, createdAt, firstPublishedAt }`. Offset pagination (api.md). Sort whitelist: `createdAt,asc|desc` (default desc). `status` is exact, and `name` is a case-insensitive part match of 1–200 characters.
- An unknown Option or Variant ID under a Product, or one of another Product, is 404 `CATALOG_PRODUCT_NOT_FOUND`. Limit and state checks report against the caller's own Product only.
- No idempotency key: edits are full replaces, status actions are idempotent, and a repeated create makes a second row, as for Addresses.
- **`CatalogErrorCode`** (new): `CATALOG_PRODUCT_NOT_FOUND` (404), `CATALOG_CATEGORY_NOT_USABLE` (422), `CATALOG_PRODUCT_ARCHIVED` (409), `CATALOG_PRODUCT_NOT_PUBLISHABLE` (409), `CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE` (422), `CATALOG_SKU_TAKEN` (409), `CATALOG_COMBINATION_TAKEN` (409), `CATALOG_COMBINATION_INVALID` (422), `CATALOG_OPTIONS_LOCKED` (409), `CATALOG_OPTION_VALUE_IN_USE` (409), `CATALOG_VARIANT_PUBLISHED` (409), `CATALOG_LIMIT_EXCEEDED` (422).
- **`InventoryErrorCode`** (new): `INVENTORY_ON_HAND_BELOW_RESERVED` (409).
- Reused: `SHOP_NOT_FOUND` (thrown by `ShopApi`), `MEDIA_IMAGE_NOT_USABLE`, `VALIDATION_FAILED`.
- `platform`'s catch-all `apiFilterChain`, where its own comment says public catalog reads go, gains a `permitAll` matcher for `GET /api/v1/categories`, and security.md's public-read line names it. `SecuredEndpointsIT`'s comment that only `AuthSecurityConfiguration` makes endpoints public is corrected.
- The committed OpenAPI spec is regenerated in each ticket that changes the API.

### Configuration
None. No new properties and no rate limits.

## Testing Decisions

### What a good test is here
A test checks what a client sees: the status, the Problem Details `code`, and the bodies of the tree, the list and the detail. It makes a Seller and a Shop through `SellerSupport`, Images through `ConfirmedImages`, and Products through the API. It reads the database only for what a client can't see, such as a `stocks` row's `available` and `reserved`, and arranges by SQL only state no endpoint can make yet: a non-zero `reserved`.

### Seams
1. **The HTTP API in the full app (main seam).** `@IntegrationTest` with MockMvc, the shared Postgres container, MinIO and the test `Clock`. It covers every story.
2. **Race tests** with `RaceSupport.raceAll` for each contended write path in the NFRs.
3. **Architecture tests:** `ModularityTest` for the two new modules and the new `shop` named interfaces, and `TableOwnershipTest` for the new tables.

No unit-test seam: the rules sit behind the Product row lock and are cheapest to check through the API. No Modulith `Scenario` test: this feature publishes and handles no event.

### Prior art
- `SellerShopIT`, `ShopProfileIT` and `SellerSupport` for seller endpoints, 403 for a non-Seller and 422 Image cases.
- `AdminShopListIT` and `AdminUserListIT` for the page, the `size` limit, the sort whitelist and `QueryCounter`.
- `ShopCreateRaceIT`, `ShopNameRaceIT` and `RaceSupport.raceAll` for the race tests.
- `AddressDetailIT` for the 404-for-another-owner test.
- `SecuredEndpointsIT` for its public-endpoint list.

## Out of Scope

| What | Where it goes |
|---|---|
| Public Product list, Product detail, Shop page, Category page and Category filter | `storefront-browse` (step 8). |
| Product, Variant and Stock events (published, changed, availability changed) | `storefront-browse`, which designs the projection (Q11). |
| Reserving, releasing and fulfilling Stock | `order-lifecycle` (steps 11–13). |
| Keyword search and relevance sort | `keyword-search` (step 19). |
| Admin Category endpoints | Rejected: the tree is reference data (ADR-0018). |
| Category images | Rejected: a migration can't produce an Image, which needs an uploader (Q8). |
| A `DRAFT` status | Rejected: a never-published Product is just `HIDDEN` (Q3). |
| Unarchiving | Rejected: `ARCHIVED` is final (Q5). |
| A per-Variant enabled flag, or deleting a published Variant | Rejected: set On-hand to 0 (Q14). |
| Generating every combination automatically | Rejected: the Seller creates each Variant (Q6). |
| Adding or removing an Option after Variants exist | Rejected: Options are locked (Q13). |
| Stock as a publish condition | Rejected: a sold-out Product stays listed (Q4). |
| Variant weight | Removed by the roadmap (ticket 08, ticket 10's flat fee). |
| Price history and scheduled prices | Not designed. Order items keep the price paid. |
| `If-Match` on edits | Rejected: last-write-wins under the Product row lock (Q16). |
| Reusing an archived Product's SKU | Rejected for now: one plain unique index; revisit if Sellers ask. |
| Admin Product moderation | Not designed. |
| A Product slug | `storefront-browse`, with the public product page (api.md planned slug addressing). |
| Shop suspension's effect on Products | The planned Shop suspension: `SellerShop.active` already treats it as not active. |

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Each ticket carries its Requirements → tests table and its Contended writes line (specs.md#tickets).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-category-tree.md) | Category tree (`catalog` is born) | none | 1 | none (reference data) |
| [02](issues/02-create-edit-and-read-products.md) | Create, edit and read my Products (`ShopApi`) | 01 | 2–12 | none (no limit or uniqueness yet) |
| [03](issues/03-options-variants-and-stock.md) | Options, Variants and Stock (`inventory` is born) | 02 | 13–22 | SKU, combination, limits, Options lock, on-hand (`VariantSkuRaceIT`, `VariantLimitRaceIT`, `OptionsLockRaceIT`, `StockSetRaceIT`) |
| [04](issues/04-publish-products.md) | Publish Products | 03 | 23–27 | first publication (`PublishRaceIT`) |
| [05](issues/05-edit-options-and-delete-variants.md) | Edit Options and delete Variants | 04 | 28–32 | value in use, Variant published (under the Product lock: `OptionsLockRaceIT` and `PublishRaceIT`, extended) |
| [06](issues/06-hide-archive-and-list-filters.md) | Hide, archive, list filters and Shop status | 04, 05 | 33–39 | none (status actions are unguarded sets under the Product lock) |

06 depends on 05: its archived-Product test covers 05's Option and Variant writes, and both edit the same Product service and controller.

## Further Notes

- `cart` (step 9) will need a read of a Variant's price, Product status and Shop through a `CatalogApi`, and `InventoryApi` will gain reservation calls in `order-lifecycle`. Neither is built here: each arrives with its first caller.
- The roadmap's step 7 scope ("Category tree migration; seller products, variants, options, images, stock") is unchanged.
