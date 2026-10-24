# Pagination and sorting

The following GET endpoints now return a page object instead of a JSON array.
Authentication and permissions are unchanged. Clients must read `content`.

| Endpoint | Default order | Allowed sort fields |
| --- | --- | --- |
| `/api/products` | `id,desc` | `id`, `productName` |
| `/api/shops/{shopId}/products` | `id,desc` | `id`, `productName` |
| `/api/products/{productId}/reviews` | `createdAt,desc` | `id`, `createdAt`, `rating` |
| `/api/me/orders` | `placedAt,desc` | `id`, `placedAt`, `payableTotal`, `orderNumber` |
| `/api/me/wishlist` | `addedAt,desc` | `id`, `addedAt`, `productName` |
| `/api/me/followed-shops` | `followedAt,desc` | `id`, `followedAt`, `shopName` |
| `/api/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue` |
| `/api/shops/{shopId}/vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `discountValue` |
| `/api/me/platform-vouchers` | `id,desc` | `id`, `title`, `validFrom`, `validUntil`, `quantity` |

## Request

Controllers receive Spring Data `Pageable` with `@PageableDefault`. A single
`PaginationSupport.prepare` call validates the original query parameters, maps
public fields and normalizes ordering. There is no pagination interceptor,
custom MVC configuration, custom argument resolver or request DTO.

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
  client field order/directions; repeated mapped properties use their first occurrence.
- On wishlist/follow/user-voucher endpoints, the public `id` sort refers to the product/shop/voucher
  ID returned in the DTO. Internal membership IDs are used only as unique tie-breakers.
- Null timestamps follow PostgreSQL ordering: ASC places null last; DESC places null first.
- Unsupported fields, invalid directions and malformed sort expressions return 400.
- Computed product price ranges, sold quantities and aggregate ratings are not sort options.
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
