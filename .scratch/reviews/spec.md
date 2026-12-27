# Reviews

Status: ready-for-agent
Agreed with the user (2026-12-24) over two rounds of grilling (Q1–Q18). Every recommendation was accepted except Q1, where the user chose the branch and its timing. Decision log: [reviews-decisions.md](reviews-decisions.md). Settled while writing the spec (2026-12-25):
- **Test seams** confirmed by the user: the HTTP API, plus the two listeners driven by direct events.
- **Storefront ratings** (user decision): the Product rating and review count go on the product card and product page, and the Shop rating and review count on the shop page. The product list gains `sort=ratingDesc`. There is no rating filter. storefront-browse had handed these to this feature (its Out of Scope).
- **`OrderCompletedEvent` also gains `completedAt`.** The Review window is counted from the Order's completion, not from when the event arrives, so a delayed delivery doesn't extend it.
- **Reviewer snapshot through a read-only Profile interface** (ticket-review F-01, user decision 2026-12-25): `identity` gains the named interface `identity::profile-read` with `ProfileReadApi.profileOf`, which `review` may use. `ProfileApi` keeps only the writes and stays `user`-only, as the Profile placement ADR requires.
- **Ticket-review fixes** (2026-12-25): no `review` schema (F-02); `varchar` columns (F-03); every invalidated document listed (F-04); the edit repeat test (F-05); bad-cursor tests (F-06); `id` primary keys (F-07); 07 waits on 03 (F-08); NFR 6 in seconds and story 20's setup path (F-09); ticket 02 takes no key (F-10). Entries: `error-log/`, moving to `docs/error-log/` with the branch.
- **Edit takes no `Idempotency-Key`:** a full-replace `PUT` already gives the same result when repeated, and concurrency.md's key list names only review creation.

Roadmap: step 16 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It creates the `review` module and settles the review halves of OD-05 (rate limit) and OD-12 (eligibility window).
Branch: `feat/reviews`, cut from `feat/marketplace-foundation` once the user says that branch is ready (Q1).
Blocked by: [Order lifecycle](../order-lifecycle/spec.md) ticket 06 (Confirm receipt, `OrderCompletedEvent`) and ticket 08 (Auto-completion), and [Storefront browse](../storefront-browse/spec.md) (the projection and pages).
Dispositions: [Decide the fate of review, wishlist, follow and discovery features](../backend-rebuild/issues/11-dispose-engagement-and-discovery.md), [Re-check the module table](../backend-rebuild/issues/16-recheck-module-table.md).
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [security.md](../../docs/standards/security.md), [ADR-0014](../../docs/adr/0014-storefront-read-model.md), [ADR-0022](../../docs/adr/0022-edges-from-the-module-table-recheck.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [ADR-0037](../../docs/adr/0037-module-edges-declared-in-code.md), [versioned snapshots (draft ADR)](../../docs/adr/draft-projection-events-are-versioned-snapshots.md), [two idempotency paths (draft ADR)](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md), [Review eligibility from OrderCompletedEvent (draft ADR)](../../docs/adr/draft-review-eligibility-from-order-completed-events.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Review**, **Pending review**, **Review window**, **Product rating**, **Shop rating**, **Order**, **Order item**, **Confirm receipt**, **Auto-completion**, **Buyer**, **Product**, **Variant**, **Shop**, **Image**, **Suspension**).

## Problem Statement

A Buyer who received an Order has no way to say what they thought of it. A Buyer deciding what to buy sees no ratings and no other Buyers' words or photos, so every Product and Shop looks the same however good or bad it is. Sellers who do well get no credit for it. Legacy had reviews, but anyone could review an Order that was only delivered, edit it forever, and see reviews only when signed in.

## Solution

Once an Order is completed, by Confirm receipt or by Auto-completion, each of its Order items becomes a Pending review for its Buyer. The Buyer sees their Pending reviews, soonest deadline first. For 30 days after completion, the Review window, they can review each Order item once: a rating from 1 to 5, an optional comment, and up to 10 of their own photos. Until the window closes they can edit a review as often as they like, each time replacing it whole. They can't delete it. Their own reviews are listed newest first.

Anyone, signed in or not, can read a Product's reviews, newest first, with the reviewer's name and avatar, the Variant bought, the comment and the photos. They can narrow the list to some star ratings or to reviews with photos. Each Product shows its rating: the average, how many reviews it has, and how many of each star. The product card, the product page and the shop page show the Product rating or Shop rating and the review count a moment after a review is written or edited, and the product list can be sorted by rating.

## User Stories

### Pending reviews (ticket 01)

1. [P1] As a Buyer, I want each Order item of a completed Order to become a Pending review, so that I know what I can review.
   - Independent test: place, confirm, ship and Confirm receipt an Order with two Order items → `GET /api/v1/me/pending-reviews` lists both (Awaitility), each with its Order item ID, Order ID, Product ID, product name, option values, Image URL, completion time and window end.
2. [P1] As a Buyer, I want an Order completed by Auto-completion to give Pending reviews too, so that I can review even if I never confirmed receipt.
   - Independent test: ship an Order, move `TestClock` past Auto-completion and run the job → both Order items are listed.
3. [P1] As a Buyer, I want an Order that is not completed to give no Pending review, so that I can't review what I haven't received.
   - Independent test: a `SHIPPED` Order and a cancelled Order → the list is empty.
4. [P1] As a Buyer, I want my Pending reviews soonest deadline first, a page at a time, so that I review what's about to expire before it does.
   - Independent test: complete three Orders at different `TestClock` times, `size=2` → the two oldest completions, then the cursor gives the third and `nextCursor: null`.
5. [P1] As a Buyer, I want an Order item to leave my Pending reviews once its window closes, so that the list shows only what I can still do.
   - Independent test: move `TestClock` 30 days and 1 minute past completion → the item is gone. At 30 days minus 1 minute it is still listed.
6. [P1] As a Buyer, I want only my own Pending reviews, so that nobody sees what I bought.
   - Independent test: another Buyer's list doesn't include my Order items.
7. [P1] As a Buyer with nothing to review, I want an empty list, so that a new account just works.
   - Independent test: a new User's `GET /api/v1/me/pending-reviews` → 200, `content: []`, `nextCursor: null`.

### Write a review (tickets 02 and 03: story 14 is 03)

8. [P1] As a Buyer, I want to review a Pending review's Order item with a rating, an optional comment and up to 10 photos, so that other Buyers learn from my purchase.
   - Independent test: `POST /api/v1/me/reviews` with `{orderItemId, rating: 4, comment, imageIds: [a, b]}` and an `Idempotency-Key` → 201 with the review, and the item leaves the Pending reviews.
9. [P1] As a Buyer, I want the rating required and limited to 1–5, the comment trimmed and up to 2,000 characters, and a blank comment stored as none, so that every review is well-formed.
   - Independent test: rating 0, 6 or missing, and a 2,001-character comment → 400 `VALIDATION_FAILED`; comment `"   "` → 201 with `comment: null`.
10. [P1] As a Buyer, I want only my own confirmed photos accepted, at most 10 and none twice, so that nobody posts someone else's pictures.
    - Independent test: another User's Image, a `PENDING` Image and a repeated ID → 422 `REVIEW_IMAGE_INVALID`; 11 IDs → 400 `VALIDATION_FAILED`.
11. [P1] As a Buyer, I want to review each Order item only once, so that one purchase counts once.
    - Independent test: a second `POST` for the same Order item with a new key → 409 `REVIEW_ALREADY_EXISTS`.
12. [P1] As a Buyer, I want reviewing someone else's Order item, an unknown one, or one whose Order isn't completed refused the same way, so that nothing reveals another Buyer's Orders.
    - Independent test: each → 404 `REVIEW_ORDER_ITEM_NOT_FOUND`, with identical bodies.
13. [P1] As a Buyer, I want writing a review after the window closes refused, so that ratings reflect recent purchases.
    - Independent test: move `TestClock` 30 days and 1 minute past completion → 422 `REVIEW_WINDOW_CLOSED`.
14. [P1] As a Buyer, I want a retried create with the same key to give the same review, so that a lost response never makes two.
    - Independent test: the same key and body twice → the same 201 body, one review. The same key with another body → 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. No key → 400 `VALIDATION_FAILED` on the header, as checkout does.
15. [P1] As a Buyer, I want my review to show my current display name and avatar, so that readers see who wrote it.
    - Independent test: the 201 body's `reviewer` has my display name and avatar URL. Rename myself afterwards → the review keeps the old name.

### Read reviews and ratings (ticket 04)

16. [P1] As a Buyer, I want my own reviews newest first, a page at a time, each with the Product bought and its window end, so that I can find and edit them.
    - Independent test: write three reviews, `size=2` → the two newest with product ID, name, option values, Image URL, rating, comment, image URLs, created and updated times and `windowEndsAt`; the cursor gives the third.
17. [P1] As anyone, I want a Product's reviews newest first, a page at a time, without signing in, so that I can judge it before buying.
    - Independent test: unauthenticated `GET /api/v1/products/{productId}/reviews` → 200 with each review's ID, rating, comment, image URLs, reviewer name and avatar URL, option values and created and updated times.
18. [P1] As anyone, I want a Product with no reviews, or an unknown Product ID, to give an empty list, so that a new Product just works.
    - Independent test: both → 200, `content: []`, `nextCursor: null`.
19. [P1] As anyone, I want a Product's rating statistics, so that I see at a glance how Buyers rated it.
    - Independent test: reviews rated 5, 4 and 4 → `GET /api/v1/products/{productId}/review-statistics` gives `average: 4.3`, `count: 3`, `breakdown: {1:0, 2:0, 3:0, 4:2, 5:1}`. No reviews → `average: null`, `count: 0` and all zeros.
20. [P1] As anyone, I want a review of a Product to stay readable whatever its Product or Shop status is now, and a Suspended reviewer's reviews to stay, so that reviews aren't lost.
    - Independent test: archive the Product and suspend the reviewer by hand → the review list and statistics are unchanged.

### Ratings on storefront pages (ticket 05)

21. [P1] As a Buyer, I want each product card and product page to show the Product rating and review count, so that I can compare Products.
    - Independent test: write two reviews (5 and 4) → the product page and its card in the list show `rating: 4.5`, `reviewCount: 2` (Awaitility). A Product with no reviews shows `rating: null`, `reviewCount: 0`.
22. [P1] As a Buyer, I want a shop page to show the Shop rating and review count over all its Products, so that I can judge the Shop.
    - Independent test: Product A rated 5 and 5, Product B rated 2 → the shop page shows `rating: 4.0` (12 ÷ 3, not the 3.5 mean of the two Product ratings) and `reviewCount: 3`.

### Edit a review (ticket 06)

23. [P2] As a Buyer, I want to edit my review until its window closes, replacing the rating, comment and photos whole, so that I can correct it.
    - Independent test: `PUT /api/v1/me/reviews/{id}` with a new rating, no comment and one image → 200 with exactly those values, and the product's statistics follow.
24. [P2] As a Buyer, I want an edit after the window closes refused, so that old reviews stay settled.
    - Independent test: move `TestClock` past the window end → 422 `REVIEW_WINDOW_CLOSED`, review unchanged.
25. [P2] As a Buyer, I want editing someone else's review or an unknown one refused the same way, so that I can't touch others' reviews.
    - Independent test: both → 404 `REVIEW_NOT_FOUND`, identical bodies.
26. [P2] As a Buyer, I want each edit to refresh my display name and avatar on the review, so that it reflects who I am now.
    - Independent test: rename, then edit → the review shows the new name.
27. [P2] As a Buyer, I want the edit checked like a create (rating, comment, images), so that an edit can't make a malformed review.
    - Independent test: rating 6 → 400; another User's Image → 422 `REVIEW_IMAGE_INVALID`.

### Filters, rating sort and limits (ticket 07)

28. [P2] As anyone, I want to narrow a Product's reviews to some star ratings, so that I can read the bad ones first.
    - Independent test: `?rating=1&rating=2` → only 1- and 2-star reviews; `?rating=0` → 400.
29. [P2] As anyone, I want to narrow a Product's reviews to those with photos, so that I see the Product in real use.
    - Independent test: `?withImages=true` → only reviews with at least one image.
30. [P2] As a Buyer, I want to sort the product list by rating, so that I can find the best-rated Products.
    - Independent test: `GET /api/v1/products?sort=ratingDesc` → highest Product rating first, ties newest first, Products with no reviews last, stable across cursor pages.
31. [P2] As a Buyer, I want writing reviews limited per hour, so that nobody floods the platform.
    - Independent test: the 21st create within an hour → 429 `RATE_LIMITED` with `Retry-After`; edits aren't counted.

## Non-Functional Requirements

| # | Area | Requirement | How it is tested |
|---|---|---|---|
| 1 | Security | Public review responses never carry a User ID, email, Order ID or Order item ID. The reviewer is shown only by the display name and avatar snapshot. My reviews and Pending reviews belong to the caller alone, scoped by query. | Response records hold no such field (review); `ProductReviewListIT` asserts the field set; `PendingReviewListIT` and `ReviewEditIT` cover another Buyer's 404. |
| 2 | Security | Every `/me/reviews` and `/me/pending-reviews` endpoint needs a token. The product review list and statistics are public. | `SecuredEndpointsIT` (the two public endpoints are added to its list). |
| 3 | Limits | Rating 1–5; comment ≤ 2,000 characters after trimming; 0–10 distinct images; `size` defaults to 20, max 100. | `ReviewCreateIT`, `ReviewEditIT`, each list IT. |
| 4 | Limits | Review creation: 20 per User per hour (Bucket4j, `marketplace.rate-limit` entry `review-create`). Edits aren't limited. Settles the review half of OD-05. | `ReviewCreateRateLimitIT`. |
| 5 | Timing | Review window: 30 days after the Order's completion (`marketplace.review.window`, default `P30D`). A review can be created or edited while `now < windowEndsAt`. The window end is fixed when the Order item is recorded. Settles the review half of OD-12. | `PendingReviewListIT`, `ReviewCreateIT`, `ReviewEditIT` with `TestClock`. |
| 6 | Timing | A review shows on storefront pages at most 5 s after its write. A create can briefly answer 404 before the `OrderCompletedEvent` listener has run (draft ADR). | `StorefrontRatingIT`. |
| 7 | Concurrency | Two creates for one Order item make one review and one 409. Two edits of one review apply at most one per version, and the other gets 409 `CONCURRENT_MODIFICATION`. N parallel creates and edits on one Product leave its statistics equal to a recount of its reviews. | `ReviewCreateRaceIT`, `ReviewEditRaceIT`, `ProductStatisticsRaceIT`. |
| 8 | Idempotency | Create needs an `Idempotency-Key` (service path, `IdempotencyApi.execute`). Edit takes none. Delivering the same `OrderCompletedEvent` twice, or the same `ProductRatingChangedEvent` twice or out of order, leaves the same state. | `ReviewIdempotencyIT`, `ReviewableItemListenerIT`, `RatingProjectionIT`. |
| 9 | Performance | Each list is served by an index matching its filter and keyset order. Every list runs a fixed number of queries whatever the page size. | Review of the migration; `QueryCounter` in each list IT. |
| 10 | Retention | Reviews, their images and reviewable Order items are never deleted. A confirmed Image is never deleted (backend-rebuild ticket 12). | Review. |
| 11 | Observability | One INFO line per create and per edit (review ID, User ID, Product ID, rating). The comment is never logged. An ignored stale or repeated rating snapshot logs the Product ID and both versions at DEBUG, as the other storefront listeners do. | Review. |

## Implementation Decisions

### Modules and edges

- `review` is born. Its declared edges become `media::api` (`MediaApi.requireUsable`), `order::event` (the `OrderCompletedEvent` listener), `identity::profile-read` (`ProfileReadApi.profileOf` for the reviewer snapshot), `identity::id` and `platform::api` (idempotency and rate limit).
- `identity` gains the named interface `identity::profile-read`: `ProfileReadApi.profileOf(UserId)` and the `ProfileView` it returns move there from `identity::profile`. `ProfileApi` keeps `rename` and `changeAvatar` and stays `user`-only (Profile placement ADR, amended by a dated note). `user` depends on both and reads through `ProfileReadApi`. The `review → catalog` edge in the module table is removed, because nothing in `review` reads `catalog` (draft ADR). The architecture.md row loses "admin hiding of reviews", which moves to its Planned section (Q4).
- `order` changes only its event: `OrderCompletedEvent` gains `buyerId` and `completedAt`, and each item gains `orderItemId`, `productName`, `optionValues` and `imageId`. Only fields are added (architecture.md).
- `storefront` listens to `ProductRatingChangedEvent`. Its row already lists `review` as an event source.

### Reviewable Order items

- The `OrderCompletedEvent` listener records one reviewable Order item per event item. Each record holds the Order item ID, Order ID, Buyer ID, Shop ID, Product ID, Variant ID, product name, option values, Image ID, completion time and window end (`completedAt + marketplace.review.window`). It inserts with `ON CONFLICT (id) DO NOTHING`, the `id` being the Order item ID, so a repeated event changes nothing.
- A Pending review is a reviewable Order item of the caller that has no review and whose window end is after now.
- Eligibility to create is: the record exists for the caller, there is no review yet, and its window is open. Order of checks: not found → 404, already reviewed → 409, window closed → 422, images → 422.

### Writing and editing

- Create: a `ReviewService` orchestrator, with no transaction, calls a `ReviewWriter` whose one transaction runs `IdempotencyApi.execute`, checks eligibility, checks images with `MediaApi.requireUsable`, takes the profile snapshot, inserts the review and its images, and updates the Product statistics. The race loser's unique violation on `order_item_id` is caught in the orchestrator, outside any transaction, and answers 409 `REVIEW_ALREADY_EXISTS` (transactions.md#propagation-and-isolation). That is why create takes the service path, not `@Idempotent` (concurrency.md).
- Edit loads the caller's review by ID and User (404 otherwise), checks the window from its reviewable Order item, replaces the rating, comment and images (the image children are cleared and re-added in order), refreshes the profile snapshot and updates the statistics if the rating changed. `@Version` guards the review; the client sends no version.
- Lock order for every writer: the review row first, then the Product statistics row. Hibernate flushes the review before the statistics statement runs, so the order holds without extra code.
- Product statistics: one row per reviewed Product holds the Shop ID, rating sum, rating count, one count per star and a version. Create is one `INSERT … ON CONFLICT (id) DO UPDATE` that adds 1 to the count, the rating to the sum and 1 to its star. A rating-changing edit is one `UPDATE` that adds the difference to the sum, moves 1 between the two stars and keeps the count. Each statement increments the version and `RETURNING` gives the new values (ADR-0029: no read-then-write).
- After each statistics change, in the same transaction, `review` publishes `ProductRatingChangedEvent(productId, shopId, ratingSum, ratingCount, version)`, a versioned snapshot.

### Reads

- Averages are computed from the sum and the count and rounded half-up to one decimal place in the response; nothing rounded is stored. With no reviews, `average` and `rating` are `null`.
- The public list keysets on `(created_at desc, id desc)`. `rating` is a repeatable parameter (1–5). `withImages=true` keeps reviews whose stored `image_count > 0`. An unknown parameter answers 400, like the product list.
- My reviews keyset on `(created_at desc, id desc)`. Pending reviews keyset on `(window_ends_at asc, order_item_id asc)`.
- Image URLs are derived from Image IDs (ADR-0030).

### Storefront

- The listener applies a `ProductRatingChangedEvent` only if its version is newer than the one stored on the Product's projection row, in one conditional statement, as the other storefront listeners do. It stores the Product's rating sum and count and a computed rating used by the sort.
- The Shop rating and review count are summed over the Shop's Product projection rows when the shop page is read. No separate Shop row is kept.
- The product card and product page gain `rating` and `reviewCount`, and the shop page gains `rating` and `reviewCount`. The list's `sort` whitelist gains `ratingDesc`: rating descending with nulls last, then newest first, served by an index.

### API

| Method and path | Auth | Body or query | Success |
|---|---|---|---|
| `GET /api/v1/me/pending-reviews` | Buyer | `size`, `cursor` | 200 page |
| `POST /api/v1/me/reviews` | Buyer, `Idempotency-Key` required | `{orderItemId, rating, comment?, imageIds?}` | 201 review |
| `PUT /api/v1/me/reviews/{reviewId}` | Buyer | `{rating, comment?, imageIds?}` | 200 review |
| `GET /api/v1/me/reviews` | Buyer | `size`, `cursor` | 200 page |
| `GET /api/v1/products/{productId}/reviews` | public | `rating*`, `withImages`, `size`, `cursor` | 200 page |
| `GET /api/v1/products/{productId}/review-statistics` | public | — | 200 `{average, count, breakdown}` |

The public paths are added to the public chain and to `SecuredEndpointsIT`'s public list.

### Error codes (`ReviewErrorCode`)

| Code | Status | When |
|---|---|---|
| `REVIEW_ORDER_ITEM_NOT_FOUND` | 404 | The Order item is unknown, someone else's, or its Order isn't completed. |
| `REVIEW_NOT_FOUND` | 404 | Edit of an unknown review or someone else's. |
| `REVIEW_ALREADY_EXISTS` | 409 | The Order item already has a review. |
| `REVIEW_WINDOW_CLOSED` | 422 | Create or edit after the window end. |
| `REVIEW_IMAGE_INVALID` | 422 | An Image that isn't the caller's, isn't confirmed, or is repeated. |

### Schema (tables owned by `review`, in the one `public` schema)

- `reviewable_items(id PK = the Order item ID, order_id, buyer_id, shop_id, product_id, variant_id, product_name varchar(200), option_values text[], image_id, completed_at, window_ends_at, created_at, updated_at)`. Indexed on `(buyer_id, window_ends_at, order_item_id)`.
- `reviews(id, order_item_id unique → reviewable_items, buyer_id, product_id, shop_id, rating smallint check 1–5, comment varchar(2000), image_count smallint check 0–10, reviewer_name varchar(100), reviewer_avatar_image_id, created_at, updated_at, created_by, updated_by, version)`. Indexed on `(product_id, created_at desc, id desc)`, `(product_id, rating, created_at desc, id desc)` and `(buyer_id, created_at desc, id desc)`.
- `review_images(review_id → reviews, position, image_id, created_at, updated_at)`, primary key `(review_id, position)`, unique `(review_id, image_id)`.
- `product_rating_stats(id PK = the Product ID, shop_id, rating_sum, rating_count, stars_1 … stars_5, version, created_at, updated_at)`, each count ≥ 0 and `rating_count = stars_1 + … + stars_5`.
- Storefront: the Product projection gains `rating_sum`, `rating_count`, `rating numeric(2,1)` nullable and `rating_version`, with an index for `ratingDesc`.

### Documents changed, each with the ticket that makes it true

- `CONTEXT.md` (ticket 01): **Review** reworded to be for one Order item of a completed Order, editable until the Review window closes, with admin hiding marked planned; **Pending review** reworded; new **Review window**, **Product rating** and **Shop rating** ([reviews-decisions.md](reviews-decisions.md)).
- `docs/adr/` (ticket 01): the draft ADR on review eligibility moves in from this folder.
- `architecture.md` (ticket 01): the `review` row's status, edges (no `catalog`) and planned admin hiding; the `order` row (the new `OrderCompletedEvent` fields, and its listener in `review`). (Ticket 02): the `identity` and `user` rows name `identity::profile-read`. (Ticket 05): the `storefront` row takes `review` from planned to built.
- `persistence.md` (ticket 01 for `reviewable_items`, ticket 02 for the other three): the table ownership map gains `review`'s tables.
- `security.md` (ticket 04): the public reads on line 61 gain the two public review paths.
- The Profile placement draft ADR (ticket 02): an `Amended:` line and a dated `## Note` for `identity::profile-read`.
- `open-decisions.md` (tickets 01 and 07): the review halves of OD-12 and OD-05 resolved.
- `security.md` (ticket 07): the review creation limit moves out of Planned. `concurrency.md` (ticket 03): review creation moves from planned to built in the key list.
- `docs/api/openapi.yaml` (every ticket with an endpoint).

## Testing Decisions

### What a good test is here
Each story is checked through the HTTP API against real Postgres, asserting what the caller sees. Orders are completed through the real endpoints (`OrderSupport` checkout, then Seller confirm and ship, then Confirm receipt) or by Auto-completion with `TestClock`, never by SQL. Pending reviews and storefront values are awaited with Awaitility. Images come from `ConfirmedImages`, profile changes from the profile endpoint. The one exception is Suspension, which has no endpoint yet: story 20 suspends the reviewer through the identity test-database helper, as the suspension ITs do. Tests assert behaviour, never which repository or statement ran.

### Seams
Three seams, confirmed by the user (2026-12-25), all of a kind that already exists:
- **The HTTP API** in `*IT` classes: the reviews endpoints and the storefront pages.
- **The `review` listener**, given `OrderCompletedEvent` directly, to check that a repeated event changes nothing.
- **The storefront listener**, given `ProductRatingChangedEvent` directly, to check that stale and repeated snapshots change nothing.
The new event fields get no test of their own: Pending reviews show every one of them. `ModularityTest` checks the edges.

### Test classes

| Class | Covers |
|---|---|
| `PendingReviewListIT` | stories 1–7: confirm receipt and Auto-completion, not completed, order, paging, window close, other Buyer, empty, `size` limit, `QueryCounter` |
| `ReviewableItemListenerIT` | the same event twice → one record (direct event) |
| `ReviewCreateIT` | stories 8–13, 15: success, validation, images, already exists, the 404 body comparison, window |
| `ReviewIdempotencyIT` | story 14 |
| `ReviewCreateRaceIT` | two creates for one Order item |
| `MyReviewListIT` | story 16: fields, order, paging, `size` limit, `QueryCounter` |
| `ProductReviewListIT` | stories 17, 18, 20, 28, 29: fields, public access, empty and unknown, filters, bad parameters, paging, `QueryCounter` |
| `ReviewStatisticsIT` | story 19 and the statistics after edits |
| `ProductStatisticsRaceIT` | parallel creates and edits on one Product equal a recount |
| `StorefrontRatingIT` | stories 21, 22, 30: card, page, shop page, `ratingDesc` |
| `RatingProjectionIT` | stale and repeated snapshots (direct events) |
| `ReviewEditIT` | stories 23–27 |
| `ReviewEditRaceIT` | two edits of one review |
| `ReviewCreateRateLimitIT` | story 31 |

### Prior art
- `ConfirmReceiptIT`, `AutoCompletionIT`, `OrderSupport`: completing an Order through the API and with `TestClock`.
- `FollowProjectionIT`, `ProductProjectionOrderingIT`: direct-event ordering and duplicate tests on storefront.
- `VoucherClaimRateLimitIT`, `CheckoutRateLimitIT`: Bucket4j limits through the API.
- `CheckoutIdempotencyIT`: a required key on the service path.
- `OrderTransitionRaceIT`, `FollowRaceIT`: `RaceSupport.raceAll`.
- `WishlistListIT`: keyset lists with `QueryCounter`.

## Out of Scope

- **Admin hiding of reviews:** the planned admin features (Q4). There is no hidden flag until then.
- **Recommendations' review signal** (`recommendations-and-feed`, step 18): a per-review event is added there.
- **Seed reviews** (`demo-seeder`).
- **Rejected:**
  - A Seller's list of their Shop's reviews: Sellers read the public list (Q18).
  - Seller replies (backend-rebuild ticket 11).
  - Buyer deletion of a review (ticket 11).
  - Review emails or notifications, helpful votes, and reporting a review (Q18).
  - One review per Product per Order instead of per Order item: it leaves the Variant ambiguous (Q2).
  - Reviewing a `SHIPPED` Order: only completion proves receipt (Q3).
  - Masked or anonymous reviewer names (Q6).
  - Variant, has-comment and date-range filters on the public list (Q7).
  - A visibility check on the public list: `review` can't see `storefront`'s rule, and reviews exist only for Products once listed (Q7).
  - A public Shop statistics endpoint: shop pages get the Shop rating from `storefront` (Q14).
  - A mean of Product ratings as the Shop rating: it over-weights Products with few reviews (Q8).
  - Asking `order` or `catalog` on each request for eligibility or display data (draft ADR, Q9 and Q13).
  - A client-sent version on edit (Q16).
  - A rating filter on the product list (user decision, 2026-12-25).

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Each carries its Requirements → tests table and its Contended writes line (specs.md#tickets). Ticket 02 was split into a core and its hardening (user decision, 2026-12-25), as order-lifecycle split checkout.

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-pending-reviews.md) | Reviewable Order items and Pending reviews (`review` is born; `OrderCompletedEvent` fields) | none | 1–7 | none (the listener's insert is idempotent) |
| [02](issues/02-write-a-review.md) | Write a review (images, snapshot through `identity::profile-read`, statistics, `ProductRatingChangedEvent`) | 01 | 8–13, 15 | two creates for one Order item (`ReviewCreateRaceIT`) |
| [03](issues/03-review-create-hardening.md) | Review create hardening (required key, statistics race) | 02 | 14 | parallel creates on one Product (`ProductStatisticsRaceIT`) |
| [04](issues/04-review-reads.md) | My reviews, product reviews and statistics | 02 | 16–20 | none |
| [05](issues/05-storefront-ratings.md) | Ratings on storefront pages | 02 | 21–22 | none (the projection's conditional update) |
| [06](issues/06-edit-a-review.md) | Edit a review | 03, 04 | 23–27 | two edits of one review (`ReviewEditRaceIT`); edits in `ProductStatisticsRaceIT` |
| [07](issues/07-filters-sort-and-limit.md) | Filters, rating sort and the create limit | 03, 04, 05 | 28–31 | none |

## Further Notes

- Legacy's eligibility was `DELIVERED` or `COMPLETED` with no window, and edits were allowed forever. `DELIVERED` doesn't exist in the rebuild, where Confirm receipt stands in for delivery.
- The legacy inventory lists variant, comment and date filters that the code removed at `e4437c0^` doesn't have. This spec follows Q7, not either of them.
- An Order completed before ticket 01 ships never reaches `review`. The rebuild is greenfield, so no backfill is needed (draft ADR).
