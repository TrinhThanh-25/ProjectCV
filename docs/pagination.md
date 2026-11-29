# Pagination and sorting

> Implemented backend contract (2026-11-24). See [the ADR](pagination-filtering-adr.md), [implementation plan](pagination-filtering-implementation-plan.md) and [verification report](pagination-filtering-implementation-report.md). All searching and category filtering remain deferred. Existing name/number sorting remains supported. Full-suite release verification has baseline blockers documented in the report.

The following GET endpoints now return a page object instead of a JSON array.
Authentication and permissions are unchanged. Clients must read `content`.

| Endpoint | Default order | Allowed sort fields |
| --- | --- | --- |
| `/api/products` | `id,desc` | `id`, `productName`, `price`, `soldCount`, `rating`, `reviewCount`, `firstPublishedAt` |
| `/api/shops/{shopId}/products` | `id,desc` | `id`, `productName`, `price`, `soldCount`, `rating`, `reviewCount`, `firstPublishedAt` |
| `/api/products/{productId}/reviews` | `createdAt,desc` | `id`, `createdAt`, `rating` |
| `/api/me/orders` | `placedAt,desc` | `id`, `placedAt`, `payableTotal`, `orderNumber` |
| `/api/me/wishlist` | `addedAt,desc` | `id`, `addedAt`, `productName`, `price`, `soldCount`, `rating` |
| `/api/me/followed-shops` | `followedAt,desc` | `id`, `followedAt`, `shopName` |
| `/api/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue`, `savings` |
| `/api/shops/{shopId}/vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue`, `savings` |
| `/api/me/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `quantity`, `savings` |

## Request

Controllers receive Spring Data `Pageable` with `@PageableDefault`. A single
`PaginationSupport.prepare` call validates the original query parameters, maps
public fields and normalizes ordering. There is no pagination interceptor,
custom MVC configuration or custom argument resolver. Domain filter DTOs are bound separately from Pageable and validated before query execution.

The additional `@RequestParam MultiValueMap` is necessary to reject invalid input
that Spring has already normalized (for example, negative page or oversized size).
It is used only for validation; Spring still binds the actual Pageable.

```http
GET /api/products?page=0&size=20&sort=productName,asc
```

- `page` is zero-based and defaults to 0. Negative and non-integer values are rejected.
- `size` defaults to 20 and must be an integer from 1 through 100. It is not silently clamped.
- Repeat `sort` for multiple fields: `sort=productName,desc&sort=id,asc`.
  Each expression is `field,asc` or `field,desc`; a field alone means ascending.
- Sort fields are case-sensitive aliases; directions are case-insensitive.
- Whitespace in `sort` is rejected with 400. This stricter syntax was explicitly approved
  during the Spring Data Web refactor; use `sort=productName,desc`.
- Append root `id ASC` to resolve ties unless explicitly sorted already. Preserve explicit
  client field order/directions except mandatory secondary fields; repeated mapped properties use their first occurrence. Newest adds ID descending by default; savings uses voucher ID ascending.
- On wishlist/follow/user-voucher endpoints, the public `id` sort refers to the product/shop/voucher
  ID returned in the DTO. Internal membership IDs are used only as unique tie-breakers.
- Publication timestamps, missing prices and unrated products sort last in both directions. Voucher validUntil sorts place non-expiring vouchers last. Other existing nullable timestamp sorts retain PostgreSQL ordering.
- Unsupported fields, invalid directions and malformed sort expressions return 400.
- Computed sorts run in the database before pagination. Price means minimum qualifying variant price in either direction; rating requires reviewCount DESC; review rating requires createdAt DESC. Conflicting explicit secondary directions return 400. Sales count only quantities in COMPLETED orders.
- This is offset pagination. Separate requests do not promise an immutable snapshot while data changes.

## Response

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

An out-of-range page returns 200 with empty content, the requested page number and
the actual total/count metadata. Missing or inaccessible parent product/shop/user
resources retain their existing not-found behavior. Child collections such as
cart contents, variants, addresses, roles and shipments retain their current contracts.

## Existing eligibility rules

- Products must be ACTIVE and belong to ACTIVE shops; shop-product pages also restrict shop ID.
- Orders and wishlist entries remain restricted to their owner. Followed shops must be ACTIVE.
- Platform voucher lists exclude expired vouchers but include non-expiring and upcoming vouchers.
  Exhausted platform quota remains visible as `available=false`.
- Shop voucher lists require an ACTIVE shop, a non-expired/endless validity period and
  a positive or unlimited configured usage limit. Usage counters still determine response availability.
- User voucher lists require ownership, positive allocated quantity and a non-expired/endless
  platform voucher. Upcoming/global-quota-exhausted entries can still be returned as unavailable.

Filters run in SQL before offset, limit and count. Statistics are loaded only for
IDs in the requested page. Collection associations (product/review images, order
items) are fetched separately after the root page so Hibernate does not paginate
joined collection rows in memory. No schema migration is required.

## Postman

JWT remains in the `access_token` cookie. These GET requests do not require CSRF.
For example, page 2 of the review list (10 items per page):

```http
GET http://localhost:8080/api/products/123/reviews?page=1&size=10&sort=rating,desc
```

Read `content` for DTOs and `totalPages`/`last` to decide whether to request another page.


## Filter parameters

Unknown parameters, repeated scalar parameters, malformed/empty values, invalid enums/IDs and reversed ranges return 400 using ApiError. Repeated multi-value parameters are deduplicated: OR within a group, AND across groups. Boolean parameters accept exactly true or false. Positive nonexistent filter IDs produce no matches, except the existing parent-resource 404 checks.

| Endpoint family | Filters |
| --- | --- |
| Products / wishlist | minPrice, maxPrice (nonnegative), minRating (integer 1–5), inStock |
| Reviews | repeated rating (1–5), variantId, hasImages, hasComment, createdFrom, createdTo |
| Orders | repeated status, tab, placedFrom, placedTo, shopId, paymentStatus |
| Vouchers | availability=active/upcoming, discountType=FIXED_AMOUNT/PERCENTAGE, applicableToCart |

Search parameters keyword/orderNumber/productName and category filters are not accepted. This does not remove the existing productName/orderNumber sort aliases.

Price and inStock=true must match the same validly priced variant; stock is on-hand minus reserved, bounded at zero. inStock=false/omitted adds no stock restriction. Products with no valid price remain when neither filter applies, and sort last by price. minRating compares the unrounded average; unrated products do not match a supplied threshold. hasImages/hasComment=false requires absence; omitted means unrestricted. Whitespace-only comments are absent. An existing variant belonging to a different path product returns 400 with fieldErrors.variantId; a nonexistent variant yields an empty page.

Dates use YYYY-MM-DD and inclusive Vietnam calendar days (Asia/Ho_Chi_Minh); the database interval is [first-day start, day-after-last start). Either boundary may be omitted.

```http
GET /api/products?minPrice=100000&maxPrice=300000&inStock=true&sort=price,asc
GET /api/products/123/reviews?rating=1&rating=2&hasImages=true&createdFrom=2026-11-01&createdTo=2026-11-24
GET /api/me/orders?tab=AWAITING_SHIPMENT&shopId=12
```

## Statistics, order tabs and wishlist

GET /api/products/{productId}/reviews/statistics returns reviewCount, averageRating, ratingCounts for stars 1–5, reviewsWithImagesCount, and variants [{variantId,reviewCount}]. It enforces product visibility and accepts no list filters. With no reviews, counts and average are zero and variants is empty. Review pages expose variantId and their own filtered totalElements.

Order tab values: ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED. Omitted means ALL. Any explicit tab and status together return 400. Awaiting payment means PENDING with latest payment (highest ID) MOMO and PENDING/FAILED. Awaiting shipment groups PENDING/CONFIRMED/PROCESSING excluding awaiting-payment orders; remaining tabs map to SHIPPED, DELIVERED, COMPLETED respectively. Missing payment records match no explicit paymentStatus.

GET /api/me/orders/tab-counts returns a map keyed by those tab values. It accepts only placedFrom, placedTo, shopId and paymentStatus. Counts enforce ownership and apply those filters independently of selected list status/tab; page/size/sort/status/tab parameters are rejected. Separate list/statistics requests do not promise the same snapshot.

Wishlist cards add purchasable and unavailabilityReasons (OUT_OF_STOCK, PRODUCT_INACTIVE, SHOP_INACTIVE, NO_VALID_PRICE). Entries remain visible to their owner without granting hidden detail access; checkout still validates the chosen variant and quantity. Missing valid prices are represented as null in these wishlist cards. Ordinary catalog/mutation card DTOs retain their contracts.

## Cart-aware voucher queries

Ordinary voucher listings omit cartEvaluation. applicableToCart=true or sort=savings,asc|desc evaluates the authenticated user's selected saved-cart items. Contextual queries require authentication and a nonempty selection; they are read-only. applicableToCart=false/omitted adds no cart restriction unless savings sorting is requested.

Each candidate replaces its own slot; other selections follow checkout rules, including rejection of invalid retained vouchers. Platform vouchers use merchandise after shop discounts; shop vouchers use their shop subtotal and account for the retained platform voucher's effect. Savings is the exact signed difference between empty-slot and candidate final totals, not the voucher's nominal value; zero and negative results are not clamped. Only applicable candidates are returned. Evaluation happens in PostgreSQL before paging and matching counts.

Contextual cards include cartEvaluation={applicable:true,savings:decimal,currency:"VND"}. Savings sorting permits exactly one requested sort expression and uses voucher ID ASC as its tie-breaker. No inventory, allocations, selections or redemptions are modified. Checkout recalculates before purchase. Voucher validity is start-inclusive and end-exclusive everywhere; null expiry has no end restriction.

## Database dependencies

Apply forward migrations V11 (publication timestamp/history marker and lifecycle trigger), V12 (read-only voucher calculations) and V13 (measured latest-payment index). Historical rows retain unknown publication dates. New first ACTIVE publication receives a timestamp; reactivation preserves it, including SQL-import/update paths. No unaccent, pg_trgm, Querydsl or new runtime library is introduced.
