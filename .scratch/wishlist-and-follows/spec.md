# Wishlist and follows

Status: ready-for-agent
Agreed with the user (2026-12-23) over two rounds of grilling (Q1–Q13). Every recommendation was accepted, and the test seams were confirmed. Settled while writing the spec:
- **Followed-shops list reads Shop fields from its join** (Q11): the read-only join to `shops` that filters out inactive Shops also selects the name, Slug and logo. `ShopApi.shops` has no logo, and one query beats a join plus a call.
- **Ticket order** (Q13): the P2 stories (reason precedence, the own-Product and own-Shop rules) move into a last ticket, so every P1 story is covered before any P2 story (specs.md#tickets).
- **Saving again checks the row first:** an add reads the caller's row before the visibility check, so saving a Product that is already saved answers 204 even if it was hidden since (Q5).

Roadmap: step 17 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders), moved up to run right after `cart` (Q1, user decision 2026-12-23). It creates the `engagement` module. Its "must settle" column is empty.
Blocked by: [Cart](../cart/spec.md) ticket 01, which adds `CatalogApi`, `ShopApi.shops` and `InventoryApi.available`, and [Storefront browse](../storefront-browse/spec.md) ticket 04, which adds the shop page.
Dispositions: [Decide the fate of review, wishlist, follow and discovery features](../backend-rebuild/issues/11-dispose-engagement-and-discovery.md), [Re-check the module table](../backend-rebuild/issues/16-recheck-module-table.md).
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [security.md](../../docs/standards/security.md), [ADR-0014](../../docs/adr/0014-storefront-read-model.md), [ADR-0022](../../docs/adr/0022-edges-from-the-module-table-recheck.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [ADR-0037](../../docs/adr/0037-module-edges-declared-in-code.md), [versioned snapshots (draft ADR)](../../docs/adr/draft-projection-events-are-versioned-snapshots.md), [Follows kept as a status (draft ADR)](../../docs/adr/draft-follows-kept-as-a-status-for-ordered-snapshots.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Wishlist**, **Follow**, **Follower count**, **Buyer**, **Seller**, **Product**, **Shop**, **Shop deactivation**, **Slug**, **Variant**, **Stock**, **Image**, **Suspension**).

## Problem Statement

A Buyer who likes a Product but isn't ready to buy it has nowhere to keep it. The Cart holds Variants with quantities for checkout, not a list of things to come back to. A Buyer who likes a Shop can't follow it, and a Shop's page doesn't show how many people follow it, so new Shops have no social proof. The storefront pages show only Slugs, so a client has no ID for the Product or Shop it would save or follow.

## Solution

A signed-in Buyer saves a Product to their Wishlist from its page and removes it again. Saving twice, or removing something that isn't there, changes nothing and never fails. The Wishlist lists saved Products newest first, a page at a time, with each one's current name, Image, price range and Shop. A Product that was hidden, archived, sold out, or whose Shop was deactivated stays on the list, marked as not purchasable with the reason, until the Buyer removes it.

A Buyer follows and unfollows a Shop the same way. Their followed Shops are listed newest-followed first. A deactivated Shop drops out of that list and comes back if its Seller reactivates it. A Seller can't follow their own Shop. Each Shop's page shows its Follower count a moment after a follow or unfollow. The product page, product card and shop page gain the IDs these calls take, and two small checks tell the client whether to show a Product as saved or a Shop as followed.

## User Stories

### Wishlist (ticket 02)

1. [P1] As a Buyer, I want to save a Product to my Wishlist, so that I can come back to it.
   - Independent test: `PUT /api/v1/me/wishlist/products/{productId}` → 204, and `GET /api/v1/me/wishlist` lists that Product.
2. [P1] As a Buyer, I want saving a Product I already saved to change nothing, even if it has been hidden since, so that pressing the heart twice never fails.
   - Independent test: save, then save again → 204, one item, `addedAt` unchanged. Hide the Product, save again → 204.
3. [P1] As a Buyer, I want a Product that is hidden, archived, unknown, or whose Shop isn't active to be refused the same way, so that I can't save what isn't listed and hidden Products stay hidden.
   - Independent test: hide a Product I never saved → `PUT` returns 404 `ENGAGEMENT_PRODUCT_NOT_FOUND`, the same body as an unknown ID.
4. [P1] As a Buyer, I want to remove a Product from my Wishlist, and removing one that isn't there to succeed too, so that "remove" always leaves it gone.
   - Independent test: `DELETE /api/v1/me/wishlist/products/{productId}` → 204, and the list no longer has it. `DELETE` again → 204.
5. [P1] As a Buyer, I want my Wishlist newest-saved first, a page at a time, each item with its Product ID, Slug, name, first Image, min and max price, Shop ID, Slug and name, and when I saved it, so that I can find and open what I saved.
   - Independent test: save three Products, `size=2` → the two newest with those fields and a `nextCursor`; the cursor returns the third and `nextCursor: null`.
6. [P1] As a Buyer with nothing saved, I want an empty Wishlist, so that a new account just works.
   - Independent test: a new User's `GET /api/v1/me/wishlist` → 200, `content: []`, `nextCursor: null`.
7. [P1] As a Buyer, I want a saved Product that can't be bought any more to stay on my Wishlist, marked with why, so that I decide what to do with it.
   - Independent test: after saving, hide the Product → `purchasable: false, unavailableReason: PRODUCT_UNAVAILABLE`. Deactivate the Shop → `SHOP_UNAVAILABLE`. Set every Variant's On-hand to 0 → `OUT_OF_STOCK`. Otherwise `purchasable: true, unavailableReason: null`.
8. [P1] As a Buyer, I want each saved Product to show its current name, Image and prices, so that I'm never shown stale details.
   - Independent test: the Seller changes a Variant's price → `GET` shows the new `minPrice`/`maxPrice` at once, with no wait.
9. [P1] As a Buyer, I want to know whether a Product is on my Wishlist, so that its page shows the heart filled or empty.
   - Independent test: `GET /api/v1/me/wishlist/products/{productId}` → `{saved: true}` after saving, `{saved: false}` after removing, and `{saved: false}` for an unknown ID.
### Storefront IDs (ticket 01)

10. [P1] As a client, I want the product page, product card and shop page to carry the Product's and Shop's IDs, so that I can save or follow what the Buyer is looking at.
    - Independent test: `GET /api/v1/products/{slug}` has `id` equal to the Seller's Product ID and `shop.id` equal to its Shop's ID. The product list's cards and `GET /api/v1/shops/{slug}` carry the same IDs.

### Follows (ticket 03)

11. [P1] As a Buyer, I want to follow a Shop, so that I can find it again and later see its new Products.
    - Independent test: `PUT /api/v1/me/followed-shops/{shopId}` → 204, and `GET /api/v1/me/followed-shops` lists it.
12. [P1] As a Buyer, I want following a Shop I already follow to change nothing.
    - Independent test: follow twice → 204 both times, one entry, `followedAt` unchanged.
13. [P1] As a Buyer, I want an unknown or inactive Shop to be refused the same way.
    - Independent test: deactivate a Shop → `PUT` returns 404 `ENGAGEMENT_SHOP_NOT_FOUND`, the same body as an unknown ID.
14. [P1] As a Buyer, I want to unfollow a Shop, and unfollowing one I don't follow to succeed too.
    - Independent test: `DELETE /api/v1/me/followed-shops/{shopId}` → 204, and the list no longer has it. `DELETE` again → 204.
15. [P1] As a Buyer, I want my followed Shops newest-followed first, a page at a time, each with its Shop ID, Slug, name, logo and when I followed it, so that I can open them.
    - Independent test: follow three Shops, `size=2` → the two newest and a `nextCursor`. Unfollow and follow the oldest again → it comes first, with a new `followedAt`.
16. [P1] As a Buyer, I want a deactivated Shop to drop out of my list and come back when it's reactivated, so that I only see Shops I can visit and don't lose my Follow.
    - Independent test: deactivate a followed Shop → the list leaves it out. Reactivate it → it is back, with its old `followedAt`.
17. [P1] As a Buyer following nobody, I want an empty list.
    - Independent test: a new User's `GET /api/v1/me/followed-shops` → 200, `content: []`.
18. [P1] As a Buyer, I want to know whether I follow a Shop, so that its page shows "Following" or "Follow".
    - Independent test: `GET /api/v1/me/followed-shops/{shopId}` → `{following: true}` after following, `{following: false}` after unfollowing, and `{following: false}` for an unknown ID.

### Follower count (ticket 04)

19. [P1] As a Buyer, I want a Shop's page to show its Follower count, so that I can see how popular it is.
    - Independent test: two Buyers follow a Shop → `GET /api/v1/shops/{slug}` shows `followerCount: 2` (Awaitility). One unfollows → `1`.
20. [P1] As a Seller, I want my new Shop's page to show a Follower count of 0, not an empty field.
    - Independent test: a Shop nobody follows → `followerCount: 0`.

### Remaining rules (ticket 05)

21. [P2] As a Seller, I want to be stopped from following my own Shop, so that its Follower count is honest.
    - Independent test: a Seller follows their own Shop → 422 `ENGAGEMENT_OWN_SHOP`, and the Follower count is unchanged.
22. [P2] As a Seller, I want to save my own Shop's Products to my Wishlist like anyone else, since that harms nobody.
    - Independent test: a Seller saves their own active Product → 204, and it is listed.
23. [P2] As a Buyer, I want one reason shown when several apply, the one I can't fix first, so that the message is clear.
    - Independent test: hide the Product and set every On-hand to 0 → `PRODUCT_UNAVAILABLE`. Deactivate the Shop with every On-hand 0 → `SHOP_UNAVAILABLE`.

## Non-Functional Requirements

| # | Area | Requirement | How it is checked |
|---|---|---|---|
| 1 | Security | Every `/api/v1/me/wishlist/**` and `/api/v1/me/followed-shops/**` endpoint needs a signed-in User (401 without a token). The storefront pages stay public. | `SecuredEndpointsIT` (automatic). |
| 2 | Security | A hidden, archived or unknown Product, or one of an inactive Shop, answers the same 404 `ENGAGEMENT_PRODUCT_NOT_FOUND` body. An inactive or unknown Shop answers the same 404 `ENGAGEMENT_SHOP_NOT_FOUND` body. | `WishlistAddIT`, `FollowIT`. |
| 3 | Security | The checks answer `false` for an unknown ID, never 404, and say nothing about a Product or Shop the caller hasn't saved or followed. | `WishlistCheckIT`, `FollowCheckIT`. |
| 4 | Security | Responses never carry a Product's or Shop's status, a Seller's User ID, a SKU, or a Stock quantity. Only `purchasable` and `unavailableReason` say what is wrong. The Follower count never names followers. | Response records hold no such field (review); `WishlistListIT` and `FollowedShopListIT` assert the field set. |
| 5 | Limits | No cap on either list: uniqueness per (User, Product) and (User, Shop) bounds them. No rate limits (OD-05 covers checkout and review creation only). | n/a |
| 6 | Limits | Both lists are keyset pages: `size` defaults to 20, at most 100. A larger `size` or a tampered cursor → 400 `VALIDATION_FAILED`. The order is fixed and there is no `sort` parameter. | `WishlistListIT`, `FollowedShopListIT` (required test: paginated endpoint). |
| 7 | Concurrency | N parallel saves of one Product leave one Wishlist row. N parallel follows of one Shop leave one `FOLLOWING` row and publish exactly one `FollowChangedEvent`. Racing follows and unfollows leave a Follower count that matches the row's final status. | `WishlistAddRaceIT`, `FollowRaceIT`. |
| 8 | Idempotency | No endpoint takes an `Idempotency-Key`: `PUT` and `DELETE` already mean "make sure it's there" and "make sure it's gone", and a repeat writes nothing. concurrency.md's list is unchanged. | Stories 2, 4, 12, 14. |
| 9 | Consistency | The Wishlist reads Products, Shops and Stock through their modules' APIs at request time, never from `storefront`. The Follower count is eventually consistent: tests wait with Awaitility, at most 5 s. `storefront` applies a Follow snapshot only if its version is newer, so a repeated or late event changes nothing. | Story 8; `FollowerCountIT`; `FollowProjectionIT` (required test: event listener). |
| 10 | Performance | Both lists and the shop page are built in a fixed number of queries, whatever the page holds. The Follower count is one indexed count. | `QueryCounter` guards in `WishlistListIT` and `FollowedShopListIT` (required test: heavy read endpoint). |
| 11 | Retention | A removed Wishlist item is hard-deleted. A Follow row is never deleted: unfollowing sets `UNFOLLOWED` (draft ADR). `storefront`'s Follow rows are never deleted. | `WishlistRemoveIT`; `FollowIT`. |
| 12 | Observability | No new INFO lines. A stale or repeated Follow snapshot that is ignored logs the User and Shop IDs and both versions at DEBUG, as the other storefront listeners do. Wishlist contents are never logged. | Review. |

## Implementation Decisions

### Modules and edges
- **`engagement`** is a new module. Its edges, declared in its `package-info` (ADR-0037): `shared`, `identity::api` and `identity::id` (the caller), `catalog::api`, `shop::api` and `shop::id`, `inventory::api`. It serves `/api/v1/me/wishlist/**` and `/api/v1/me/followed-shops/**` through the buyer filter chain. It has an `event` named interface for `FollowChangedEvent`. architecture.md's `engagement` row becomes `built`, with these edges and a one-line reason each.
- **`catalog`** gains `CatalogApi.wishlistProducts(Collection<UUID> productIds) → Map<UUID, WishlistProduct>`, one fixed set of queries for the batch. An unknown ID is absent. `WishlistProduct`: Product ID, Shop ID (`ShopId`), name, Slug, whether it is `ACTIVE`, the first Image ID (or null), min and max price (`Money`, null when it has no Variant), and its Variant IDs.
- **`shop`**: no API change. `ShopApi.shops` (from `cart`) gives a Shop's active flag, name, Slug and owner.
- **`inventory`**: no API change. `InventoryApi.available` (from `cart`) gives each Variant's available quantity.
- **`storefront`** listens to `engagement::event` too, and to `identity::id` for the `UserId` the event carries, declared in its `package-info`. Its responses gain IDs: `id` on the product page and the product card, `shop.id` in both, and `id` on the shop page. The shop page gains `followerCount`.
- `engagement` never reads `storefront`: it is events only, and its projection may lag.

### Wishlist rules
- **Save** (`PUT`, no body), in this order:
  1. If the caller already has a row for the Product → 204, nothing written.
  2. Read the Product through `wishlistProducts` and its Shop through `shops`. If either is missing, the Product isn't `ACTIVE`, or the Shop isn't active → 404 `ENGAGEMENT_PRODUCT_NOT_FOUND`.
  3. Insert the row with `ON CONFLICT (user_id, product_id) DO NOTHING`. Its `created_at`, from the injected `Clock`, is when it was saved. → 204.
  The visibility check is advisory: a Product hidden between step 2 and the insert is simply saved and shows as flagged.
- **Remove** (`DELETE`): deletes the caller's row if there is one. → 204 either way.
- **Check:** `{saved}` is whether the caller has a row, whatever the Product's status.
- **List:** a keyset page of the caller's rows ordered by `created_at` desc, then ID desc. Then one batch call each to `wishlistProducts`, `shops` and `available` for the page.
- **Purchasable:** an item is purchasable when its Product is `ACTIVE`, its Shop is active, and at least one of its Variants has available > 0. Otherwise `unavailableReason` is the first that applies: `PRODUCT_UNAVAILABLE`, `SHOP_UNAVAILABLE`, `OUT_OF_STOCK`. A purchasable item's reason is `null`. Legacy's `NO_VALID_PRICE` is dropped, since an `ACTIVE` Product always has a priced Variant.
- A Seller may save their own Products. There is no own-Product check.

### Follow rules
- **Follow** (`PUT`, no body), in this order:
  1. If the caller's row is `FOLLOWING` → 204, nothing written.
  2. Read the Shop through `shops`. Missing or not active → 404 `ENGAGEMENT_SHOP_NOT_FOUND`.
  3. Owned by the caller → 422 `ENGAGEMENT_OWN_SHOP`.
  4. One guarded upsert: insert as `FOLLOWING` at version 0, or on conflict set `FOLLOWING`, `version + 1` and `followed_at` to now, only `WHERE status <> 'FOLLOWING'`. It returns the row if it changed it. If it did, publish `FollowChangedEvent` in the same transaction. → 204.
- **Unfollow** (`DELETE`): one guarded update sets `UNFOLLOWED` and `version + 1` only `WHERE status = 'FOLLOWING'`. If a row changed, publish the event. → 204 either way.
- The guards are the conditional-update rule (concurrency.md, ADR-0029). They make a race leave one row and one event per real change, with no lock. Both statements are native, so they set `updated_at` and `updated_by` themselves, from the `Clock` and the caller.
- **Check:** `{following}` is whether the caller's row is `FOLLOWING`, whatever the Shop's status.
- **List:** a keyset page of the caller's `FOLLOWING` rows ordered by `followed_at` desc, then Shop ID desc, through a read-only join to `shops` with `status = 'ACTIVE'`. The same join selects the Shop's name, Slug and logo Image ID. The query's Javadoc names `shop` as the owner of the join (persistence.md). A Shop that becomes inactive drops out, and its row is untouched.
- Times come from the injected `Clock`.

### Events and the projection
- `FollowChangedEvent`: `userId` (`UserId`), `shopId` (`ShopId`), `following` (boolean), `version`. It is published after every change of a Follow row's status, and never for a no-op ([Follows kept as a status](../../docs/adr/draft-follows-kept-as-a-status-for-ordered-snapshots.md)). Like the other snapshot events, it is published with `ApplicationEventPublisher` in the writer, inside the write's transaction.
- `storefront`'s listener upserts `storefront_shop_follows` only if the snapshot's version is newer than the stored one, in one statement (versioned-snapshot ADR).
- `followerCount` on the shop page is `count(*)` of that Shop's rows with `following = true`, read when the page is served. Follows of a suspended User still count, since a Suspension changes nothing about a User's other data by itself. Nothing sorts or filters by it.
- The Wishlist publishes no event until `recommendations-and-feed` (18) needs one.

### API

| Call | Body | Success |
|---|---|---|
| `GET /api/v1/me/wishlist?cursor&size` | | 200 `KeysetPage<WishlistItem>` |
| `PUT /api/v1/me/wishlist/products/{productId}` | | 204 |
| `DELETE /api/v1/me/wishlist/products/{productId}` | | 204 |
| `GET /api/v1/me/wishlist/products/{productId}` | | 200 `{saved}` |
| `GET /api/v1/me/followed-shops?cursor&size` | | 200 `KeysetPage<FollowedShop>` |
| `PUT /api/v1/me/followed-shops/{shopId}` | | 204 |
| `DELETE /api/v1/me/followed-shops/{shopId}` | | 204 |
| `GET /api/v1/me/followed-shops/{shopId}` | | 200 `{following}` |

- **`WishlistItem`:** `productId`, `slug`, `name`, `image` (`shared`'s image response record, or `null`), `minPrice`, `maxPrice` (`Money`, or `null`), `shop { id, slug, name }`, `purchasable`, `unavailableReason`, `addedAt`.
- **`FollowedShop`:** `shopId`, `slug`, `name`, `logo` (`shared`'s image response record, or `null`), `followedAt`.
- A malformed UUID in the path → 400 `VALIDATION_FAILED`.
- The storefront responses gain `id` and `shop.id` (product page, product card), and `id` and `followerCount` (shop page). Each field is only added.

### Error codes (`EngagementErrorCode`)

| Code | Status | When |
|---|---|---|
| `ENGAGEMENT_PRODUCT_NOT_FOUND` | 404 | save: unknown Product, Product not `ACTIVE`, or Shop not active |
| `ENGAGEMENT_SHOP_NOT_FOUND` | 404 | follow: unknown or inactive Shop |
| `ENGAGEMENT_OWN_SHOP` | 422 | follow: the Shop is the caller's own |

### Schema
New migration folder `db/migration/engagement`:
- **`wishlist_items`:**
  - Columns: `id` (UUIDv7) PK, `user_id`, `product_id`, plus the aggregate-root columns (`created_at` is when it was saved).
  - `uk_wishlist_items_user_id_product_id`. `ix_wishlist_items_user_id_created_at_id` for the list, and `ix_wishlist_items_product_id`.
  - `fk_wishlist_items_user_id → users(id)` and `fk_wishlist_items_product_id → products(id)`, neither with a cascade.
- **`shop_follows`:**
  - Columns: `id` (UUIDv7) PK, `user_id`, `shop_id`, `status varchar(20) CHECK (status IN ('FOLLOWING', 'UNFOLLOWED'))`, `followed_at`, plus the aggregate-root columns. `version` is the snapshot version.
  - `uk_shop_follows_user_id_shop_id`. `ix_shop_follows_user_id_followed_at` for the list.
  - `fk_shop_follows_user_id → users(id)` and `fk_shop_follows_shop_id → shops(id)`, neither with a cascade.

New migration in `db/migration/storefront`:
- **`storefront_shop_follows`:**
  - Columns: `user_id`, `shop_id`, `version`, `following`, `created_at`, `updated_at`. PK `(user_id, shop_id)`.
  - A partial index on `shop_id WHERE following` for the count.
  - No foreign key, as for the other projections.

persistence.md's table ownership map gains `engagement → wishlist_items, shop_follows` and `storefront → storefront_shop_follows`. Its business-status list gains Follow `FOLLOWING`/`UNFOLLOWED`, and Wishlist items join the hard-deleted rows.

### Documents changed, each with the ticket that makes it true
- architecture.md: the `engagement` row is built with its edges (02, 03). The `catalog` row names `CatalogApi.wishlistProducts` (02). The `storefront` row lists `engagement` among its built event sources (04).
- persistence.md: the ownership map and business statuses (02, 03, 04).
- `docs/api/openapi.yaml`, regenerated (01–05).
- [backend-rebuild spec](../backend-rebuild/spec.md) §6: step 17's row notes it was moved up to after `cart`. Done with this spec.
- CONTEXT.md (**Wishlist**, **Follow**, **Follower count**) and the draft ADR were written during grilling.
- security.md and concurrency.md: no change. `/api/v1/me/**` is already authenticated, and no endpoint takes a key.

## Testing Decisions

### What a good test is here
Each story is checked through the HTTP API against real Postgres, asserting what the Buyer sees in the response. Setup goes through the public APIs: Sellers with `SellerSupport`, Products, Variants and Stock with `CatalogSupport` and `CatalogFixtures`, and Buyers with `AuthSupport`. Hiding a Product, deactivating a Shop and setting On-hand go through their Seller endpoints, never through SQL. The Follower count is read from the public shop page, waiting with Awaitility. Tests assert behaviour, never which repository ran.

### Seams
Two seams that already exist, confirmed by the user (2026-12-23):
- **The HTTP API:** `/api/v1/me/wishlist`, `/api/v1/me/followed-shops`, and the public storefront pages, in `*IT` classes.
- **The storefront listener:** ordering and duplicates of `FollowChangedEvent` are checked by publishing the event directly, as the existing storefront listener tests do.
The new `CatalogApi.wishlistProducts` gets no test of its own: every field and flag of the list runs through it. `ModularityTest` checks the new edges with no change.

### Test classes

| Class | Covers |
|---|---|
| `WishlistAddIT` | save, save again (also after hiding), refused Products, the 404 body comparison, malformed ID |
| `WishlistRemoveIT` | remove, remove when absent, no row left |
| `WishlistListIT` | fields, order, keyset paging, size limit, tampered cursor, empty list, current prices, `QueryCounter` |
| `WishlistAvailabilityIT` | flags and reasons after the fact, reason precedence |
| `WishlistCheckIT` | `{saved}` true, false and for an unknown ID |
| `StorefrontIdsIT` | `id` and `shop.id` on the product page, card and shop page |
| `FollowIT` | follow, follow again, refused Shops, own Shop, unfollow, unfollow when absent, the row kept as `UNFOLLOWED` |
| `FollowedShopListIT` | fields, order, re-follow moves first, inactive Shop dropped and back, paging, size limit, empty list, `QueryCounter` |
| `FollowCheckIT` | `{following}` true, false and for an unknown ID |
| `FollowerCountIT` | count after follows and unfollows, a new Shop's 0 |
| `FollowProjectionIT` | a repeated and an older snapshot change nothing (direct events) |
| `WishlistAddRaceIT`, `FollowRaceIT` | the contended writes, via `RaceSupport.raceAll` |

### Prior art
- `CartAddIT`, `CartViewIT`, `CartAvailabilityIT`: live reads through `CatalogApi`, `ShopApi` and `InventoryApi`, flags and reasons, `QueryCounter`.
- The storefront listener ITs and `RecipientEventOrderingIT`: direct-event ordering and duplicate tests.
- The storefront shop page ITs: Awaitility on a public page after a Seller write.
- `CartAddRaceIT`, `PublishRaceIT`: `RaceSupport.raceAll`.
- `SellerSupport`, `CatalogSupport`, `CatalogFixtures`, `ConfirmedImages`, `AuthSupport`.

## Out of Scope

| What | Owner |
|---|---|
| The Followed-shops feed | `recommendations-and-feed` (18). It reads `storefront_shop_follows`. |
| Wishlist events, and recommendations built from the Wishlist | `recommendations-and-feed` (18) |
| A batch "saved?" check for product cards in lists | Rejected until a screen needs it (Q9) |
| Saved and following flags on the public storefront pages | Rejected: the pages are anonymous, and the checks cover them (Q9) |
| Saving a Variant instead of a Product | Rejected: Variants are chosen in the Cart (Q3) |
| Catalog filters and sorts on the Wishlist, sorting either list another way | Rejected (backend-rebuild ticket 11) |
| Legacy's 409 on a duplicate save and 404 on removing a missing item | Rejected: ensure present and ensure absent (Q4, ticket 11) |
| `POST` returning the card, an `Idempotency-Key` on these endpoints | Rejected: `PUT`/`DELETE` already repeat safely (Q4) |
| Following a Shop only when it has an active Product | Rejected: that visibility rule belongs to `storefront` (ADR-0022). An active Shop is enough (Q5) |
| Listing inactive followed Shops, flagged | Rejected: "active shops only" (ticket 11, Q11) |
| Refusing a Seller's own Products on the Wishlist | Rejected: it harms nobody (Q5) |
| A cap on either list, a User row lock, rate limits | Rejected: uniqueness bounds them; not in OD-05 (Q7) |
| Hard-deleting a Follow on unfollow | Rejected: the snapshot needs the row's version (draft ADR, Q10) |
| A per-Shop stored follower count and its event | Rejected: a lock hotspot, and the feed needs per-Buyer data (Q8) |
| Leaving suspended Users' Follows out of the count | Rejected: a Suspension changes nothing else by itself (Q12) |
| Sorting or filtering shops by Follower count | Rejected: no shop list exists (Q12) |
| Removing Wishlist items or Follows when a Product is archived or a Shop deactivated | Rejected: they stay, flagged or hidden |

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Each carries its Requirements → tests table and its Contended writes line (specs.md#tickets). They are developed on the integration branch `feat/wishlist-and-follows` (git.md).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-storefront-ids.md) | Storefront IDs | none in this spec (storefront-browse 04) | 10 | none |
| [02](issues/02-wishlist.md) | Wishlist (`engagement` is born; `CatalogApi.wishlistProducts`) | none in this spec (cart 01) | 1–9 | save of one Product (`WishlistAddRaceIT`) |
| [03](issues/03-follows.md) | Follows | 02 | 11–18 | follow and unfollow of one Shop (`FollowRaceIT`) |
| [04](issues/04-follower-count.md) | Follower count (`FollowChangedEvent`, `storefront` projection) | 03 | 19–20 | none new: the listener's upsert is guarded by version (`FollowProjectionIT`) |
| [05](issues/05-remaining-rules.md) | Own Shop, own Products, reason precedence | 04 | 21–23 | none |

01 touches only `storefront`'s responses, so it can run in parallel with 02. 02–05 share `engagement`'s service and web classes, so they run one after the other.

## Further Notes

- **Legacy conflict:** `main` just before legacy was removed (`e4437c0^`) answered 409 to a duplicate save or follow and 404 to removing a missing one. The legacy inventory describes ensure present and ensure absent. The private `legacy/reference` branch was not checked. Q4 decides: ensure present and ensure absent.
- **Hooks for step 18:** `storefront_shop_follows` already holds each Buyer's followed Shops, which is what the Followed-shops feed needs. If `recommendation` needs Wishlist events, it faces the same row-version choice as the Follow ADR.
- **Shop suspension:** when the planned `SUSPENDED` arrives, `ShopSummary.active` is false for it and the list's join (`status = 'ACTIVE'`) already leaves it out, so this feature needs no change.
- **Archived Products** stay on a Wishlist for good, flagged `PRODUCT_UNAVAILABLE`, until the Buyer removes them.
