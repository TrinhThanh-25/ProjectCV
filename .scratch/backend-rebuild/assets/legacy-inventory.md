# Legacy feature inventory

Answer asset for [Inventory the legacy features](../issues/01-inventory-legacy-features.md). It records facts only: no retain, redesign or remove judgement. It describes business behaviour and leaves out legacy architecture.

Paths are relative to `Backend/demo` unless they start with `../../`. `J/` is short for `src/main/java/com/example/demo/`, and `M/` for `src/main/resources/db/migration/`.

## Reading notes

- **Built**: an endpoint or job exists in legacy `src/`.
- **Schema only**: tables or enums exist, but no endpoint or job uses them.
- **Implied**: the Frontend, `TODOlist.md` or a legacy doc shows the feature, but the backend doesn't have it.
- The legacy API serves **buyers only**. It has no seller endpoints and no admin endpoints. `TODOlist.md` FLOW-06 says four admin controllers were deleted earlier.
- Only register, login, refresh, logout, `GET /api/csrf` and the OAuth2 routes are public. Every other endpoint needs authentication, including catalog browsing (`J/auth/config/SecurityConfig.java:107-122`).
- Money is `NUMERIC(38,2)` and responses label it `VND`. Phone numbers are 10 digits and start with `0`.

## Summary

| Area | Audience | State | Endpoints |
|---|---|---|---|
| 1. Accounts and authentication | public, buyer | built | 9 + OAuth2 |
| 2. Profile and addresses | buyer, public | built | 8 |
| 3. Roles and permissions | system | built (seed only) | 0 |
| 4. Shops (storefront) | buyer | built (read only) | 2 |
| 5. Catalog: products, variants, categories | buyer | built (read only); categories schema only | 2 |
| 6. Inventory | system | built (internal) | 0 |
| 7. Cart | buyer | built | 12 |
| 8. Vouchers | buyer | built (read and apply) | 5 + 4 cart |
| 9. Checkout and orders | buyer | built | 5 + checkout |
| 10. Payment | buyer | simulated | 1 |
| 11. Shipping and shipments | buyer (read) | schema only; read inside order detail | 0 |
| 12. Reviews | buyer | built | 4 |
| 13. Wishlist | buyer | built | 3 |
| 14. Followed shops | buyer | built | 3 |
| 15. Media (images) | buyer | built | 3 |
| 16. Cross-cutting: rate limiting, idempotency, filtering | system | built | — |
| 17. Seed data and crawler | ops | separate tools | — |
| 18. Implied but not built | buyer, seller, admin | implied | — |

---

## 1. Accounts and authentication

Audience: public (register, login, refresh), buyer (sessions, password).

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Register | Creates a user with username and password. Also creates the user's cart and signs them in. | Username 3–255 characters and not blank (DTO plus DB CHECK). Password at least 8 characters and at most 72 UTF-8 bytes. Username must be unique. The new account is `ACTIVE` with role `USER`. | `J/auth/controller/AuthenticationController.java:66`, `J/auth/service/impl/AuthServiceImpl.java`, `J/user/validator/UserValidator.java`, `J/auth/dto/request/RegisterRequest.java` |
| Login | Signs in with username and password and issues tokens. | Username at most 255, password at most 72. Login is refused for `SUSPENDED` or `BANNED` accounts. Only `ACTIVE` counts as enabled. | `AuthenticationController.java:76`, `J/auth/security/CustomUserDetails.java:63-75` |
| Google sign-in (OIDC) | Signs in with Google. On first login it creates a user and links the social account. Later logins update the stored provider email and `lastLoginAt`. | A new social user gets username `social_<uuid>`, email from Google (blank becomes null), and display name from Google. The email must not belong to another user. `provider_user_id` must not be blank and is unique per provider. The provider enum allows `GOOGLE` and `FACEBOOK`, but only Google is configured. FIX-03 notes there is no guard on Google's verified-email flag. | `J/auth/oauth2/service/impl/SocialLoginServiceImpl.java`, `J/user/service/impl/UserServiceImpl.java:138`, `M/V1…sql` (`social_accounts`), `application.properties` (google registration) |
| Access and refresh tokens | Issues a short-lived access JWT and a rotating refresh token, both as cookies. | Access token TTL is 900 s. A refresh token is 32 random bytes (base64url, 43 characters), stored only as its SHA-256 hash. Token TTL is 7 days, capped by the session's absolute TTL of 30 days. Tokens are single-use. Reusing a used token revokes the whole session. Refreshing re-checks the account: a missing or blocked user revokes the session. Cookies are HttpOnly with SameSite=Lax. | `J/auth/service/impl/RefreshTokenServiceImpl.java`, `J/auth/validator/RefreshTokenValidator.java`, `M/V6__refresh_sessions_and_tokens.sql`, `application.properties` (`security.jwt.*`) |
| Logout | Revokes the current refresh session. | An invalid or unknown token is a silent no-op. The access JWT stays valid until it expires (FIX-02, deferred). | `AuthenticationController.java:86` |
| List sessions | Lists the user's active sessions and marks the current one. | Needs a valid, unused, unexpired refresh cookie that belongs to the caller. Lists only sessions that are not revoked and not expired. The response has id, createdAt, expiresAt and current. | `AuthenticationController.java:102`, `RefreshTokenServiceImpl.getSessions` |
| Log out one session / other sessions | Revokes one session by id, or every session except the current one. | A session id that belongs to another user returns not found. Logging out other sessions needs a valid current refresh token. | `AuthenticationController.java:93,115` |
| Change password | Changes the password while logged in. | The current password must match. The new password must differ from the current one and follow the register rules. Existing refresh sessions are kept. This endpoint is idempotent (Idempotency-Key). | `AuthenticationController.java:128`, `UserValidator.validatePasswordChange`, `J/auth/application/PasswordCommandApplicationService.java` |
| CSRF token | Returns a CSRF token for cookie-authenticated writes. | Public. | `J/auth/controller/CsrfController.java` |
| Session cleanup job | Deletes expired refresh sessions on a schedule. | Runs hourly by default, after a 1-day retention period. | `J/auth/job/RefreshTokenCleanupJob.java` |

Account status enum: `ACTIVE, INACTIVE, SUSPENDED, BANNED`. No endpoint changes it. Gender enum: `MALE, FEMALE, OTHER`.

## 2. Profile and addresses

Audience: buyer. One endpoint is open to any authenticated user.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| View and update own profile | `GET/PUT /api/me` for display name, username, email, phone, gender, date of birth and avatar. | Username 3–255 and unique. Email must be valid and unique. Phone at most 30 characters. Date of birth must not be in the future. If the avatar field is omitted, the avatar is kept. An explicit null removes it. The avatar must be the caller's own completed image upload. The user row has an optimistic version. FIX-04 notes the null username/email policy is still unresolved. | `J/user/controller/MeController.java`, `J/user/dto/request/UserRequest.java`, `M/V8…sql` |
| Public user profile | `GET /api/users/{userId}` returns another user's public profile. | Needs authentication. | `J/user/controller/UserController.java` |
| Addresses (CRUD) | Create, list, get, update and delete delivery addresses. | Recipient name and address text are required, at most 255 characters. Phone is required and matches `0[0-9]{9}` (DTO plus DB CHECK). The first address becomes the default automatically. Setting a default clears the other defaults. You can't unset the default address directly. Deleting the default promotes the address with the highest remaining id. The user sees only their own addresses. Creating an address is idempotent. | `J/user/controller/AddressController.java`, `J/user/service/impl/AddressServiceImpl.java`, `J/user/validator/AddressValidator.java`, `M/V9…sql` |

## 3. Roles and permissions

Audience: system.

- There are two roles, `USER` and `ADMIN`, and 13 permissions. `USER` gets the 11 buyer permissions: profile, address, cart, wishlist, shop follow, order, payment, review, shipment read, platform voucher read and media. `ADMIN` gets all 13, which adds `USER_MANAGE` and `PLATFORM_VOUCHER_MANAGE`.
- Endpoints check permissions with `hasAuthority(...)`. No endpoint uses `USER_MANAGE`, `PLATFORM_VOUCHER_MANAGE` or `SHIPMENT_READ`.
- Nothing models a seller role. A shop is linked to its owner by `shops.owner_id`, which is unique, so each user owns at most one shop.
- Evidence: `M/V4__seed_reference_data.sql`, `J/user/enums/PermissionName.java`, `@PreAuthorize` on the controllers.

## 4. Shops (storefront)

Audience: buyer (read only).

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Shop page | `GET /api/shops/{shopId}` returns the shop profile and its stats: follower count, whether the caller follows it, rating, review count, active product count, and days since joining. | Only `ACTIVE` shops are visible. Any other status returns not found. A shop's rating is computed from the reviews of its products. | `J/shop/controller/ShopController.java`, `J/shop/service/impl/ShopServiceImpl.java` |
| Shop products | `GET /api/shops/{shopId}/products` lists the shop's products with the same filters as the catalog. | Only active products of an active shop are listed. | `ShopController.java:63` |

- Shop data: name (required), address (required), description, profile image, join date, and status `PENDING, ACTIVE, SUSPENDED, CLOSED`.
- No endpoint creates, edits or changes the status of a shop. Shop members, banner and logo don't exist (only one profile image).
- Evidence: `M/V1…sql` (`shops`), `J/shop/enums/ShopStatus.java`.

## 5. Catalog: products, variants, categories

Audience: buyer (read only).

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Product list | `GET /api/products` returns product cards: name, primary image, min and max price, sold count and rating. | Only `ACTIVE` products of `ACTIVE` shops are listed. Filters: `minPrice`, `maxPrice` (≥ 0, and the range must not be reversed), `minRating` (1–5), `inStock`. Sort by id, productName, price, rating, soldCount, reviewCount or firstPublishedAt. The default sort is id descending. An unknown query parameter or sort key is rejected. Page size defaults to 20, with a maximum of 100. Sold count is the quantity on `COMPLETED` orders only. | `J/catalog/controller/ProductController.java`, `J/catalog/dto/request/ProductFilter.java`, `J/catalog/repository/query/ProductQueryRepository.java`, `application.properties` |
| Product detail | `GET /api/products/{productId}` returns the product, its variants, price range, sold count, rating and review count, total available stock, and the shop summary. | Only active products of active shops. | `ProductController.java:66`, `J/catalog/service/impl/ProductServiceImpl.java` |
| Variants | Each product has variants with SKU, price, weight, option combination and image. | SKU is unique and not blank. Price ≥ 0. Weight ≥ 0 (no unit). The option combination is free text and unique per product. A variant is purchasable when its product and shop are active, its price is valid, and its available stock is above 0. | `M/V1…sql` (`product_variants`), `J/catalog/util/ProductVariantUtils.java` |
| Product images | An ordered list of images per product. | Images are ordered by `display_order` (≥ 0). The same image may repeat. | `M/V3…sql`, `M/V5…sql` |
| First publication time | Records when a product first became `ACTIVE`. | A DB trigger sets it once and never changes it after that. It supports the "newest" sort. | `M/V11__product_first_publication.sql` |
| Categories | **Schema only.** Category tree with name, image and parent. | Products must have a category. No endpoint lists categories or filters by category. Category filtering is deferred (FILTER-FUTURE-01). | `M/V1…sql` (`categories`), `TODOlist.md` FILTER-FUTURE-01 |

- Product status enum: `DRAFT, ACTIVE, INACTIVE, DELETED`. No endpoint creates, edits or publishes a product.
- Search is deferred: no keyword, relevance or autocomplete search (SEARCH-FUTURE-01/02/03 in `TODOlist.md`).

## 6. Inventory

Audience: system (internal only, no endpoint).

- Each variant has one inventory row with `on_hand_quantity` and `reserved_quantity`. Both are ≥ 0, and reserved ≤ on hand (DB CHECK).
- Available stock is `max(on_hand − reserved, 0)`.
- Checkout **reserves** stock for each order item: reserved goes up.
- Confirming receipt **fulfils** the reservation: reserved and on hand both go down. Fulfilment still works if the product or shop has become inactive since the order.
- No path releases a reservation: there is no cancel and no expiry (FLOW-01).
- Payment success doesn't touch stock.
- Inventory rows are locked in variant-id order.
- Evidence: `J/catalog/service/impl/ProductVariantServiceImpl.java`, `J/catalog/validator/InventoryValidator.java`, `J/cart/service/impl/CartServiceImpl.java:254`, `TODOlist.md` "Payment, nhận hàng…".

## 7. Cart

Audience: buyer. All endpoints are under `/api/me/cart`.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Get cart | Returns items grouped by shop, the selection, applied vouchers, totals and voucher availability. | Each user has one cart, created on registration or on first access. | `J/cart/controller/CartController.java`, `J/cart/service/impl/CartServiceImpl.java` |
| Add item | Adds a variant to the cart. | `quantity` is the **desired total**, not an increment: it upserts by user and variant. Quantity must be > 0 and ≤ available stock. The variant's product and shop must be active. An existing item keeps its selection and `addedAt`. | `J/cart/service/impl/CartItemServiceImpl.java`, `TODOlist.md` 2026-11-22 semantics |
| Update quantity | Sets an item's quantity. | Quantity > 0 and ≤ available stock. | `CartController.java:66` |
| Change variant | Swaps an item to another variant. | Quantity resets to 1 (FIX-08). Choosing the same variant re-validates and changes nothing. If the target variant is already in the cart, the two items merge into the existing one with quantity 1. The response says whether the item id changed. Idempotent. FLOW-04 notes that cross-product and cross-shop swaps are not restricted. | `CartItemServiceImpl.changeVariant`, `CartController.java:80` |
| Remove item | Deletes an item. | — | `CartController.java:90` |
| Select items | Selects or deselects one item, or all items. | Only selected items go to checkout. | `CartController.java:99,110` |
| Apply or remove platform voucher | Sets the cart's one platform voucher. | The user must hold an allocation with quantity > 0. The voucher must be active and have quota left. Minimum spend is checked against merchandise minus shop discounts. An ineligible voucher is silently not applied: the response is still 200 with the cart unchanged (FLOW-03). | `CartController.java:118-129`, `J/cart/validator/CartVoucherValidator.java` |
| Apply or remove shop voucher | Sets one voucher per shop in the cart. | The voucher must belong to that shop, be active, have quota left, and meet minimum spend against that shop's subtotal. Applying one replaces the shop's previous voucher. An ineligible voucher is silently not applied. | `CartController.java:133-145`, `J/cart/service/impl/CartShopVoucherServiceImpl.java` |
| Checkout | See [area 9](#9-checkout-and-orders). | — | `CartController.java:157` |

## 8. Vouchers

Audience: buyer (read and apply). No endpoints create or manage vouchers.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Voucher model | Platform vouchers (global code) and shop vouchers (code unique per shop). | Title and code are required. Discount type is `FIXED_AMOUNT` or `PERCENTAGE`. The value is > 0, and a percentage is ≤ 100. Minimum spend and maximum discount are optional and ≥ 0. Usage limit is optional and ≥ 0. The validity window is optional, and its end is ≥ its start. | `M/V1…sql` (`platform_vouchers`, `shop_vouchers`) |
| Discount calculation | Computes a voucher's discount on a base amount. | The discount is 0 if the base is ≤ 0 or below minimum spend. A percentage is `round(base × value / 100, 2)` HALF_UP. The discount is capped by the maximum discount and by the base. A voucher is active when `valid_from ≤ now < valid_until`. | `M/V12__voucher_read_evaluation.sql` (`voucher_read_discount`), `J/promotion/util/VoucherUtils.java` |
| Platform voucher allocation | A user holds a quantity of each platform voucher. | Allocation quantity is ≥ 0. Checkout uses up one allocation unit. The voucher's `usage_limit` is a global cap that is never decremented. Usage is counted from redemptions instead. Nothing grants allocations: no endpoint, no seed. | `M/V1…sql` (`user_platform_vouchers`), `J/promotion/service/impl/UserPlatformVoucherServiceImpl.java:132`, `PlatformVoucherRedemptionServiceImpl.java:73` |
| List platform vouchers | `GET /api/platform-vouchers` and its detail endpoint. | Filters: `availability` (`active` or `upcoming`), `discountType`, `applicableToCart`. Sort `savings` computes the savings against the caller's current cart and must be the only sort. | `J/promotion/controller/VoucherController.java`, `J/promotion/repository/query/VoucherQueryRepository.java` |
| My platform vouchers | `GET /api/me/platform-vouchers` lists the caller's allocated vouchers. | Same filters and savings sort as above. | `J/promotion/controller/UserPlatformVoucherController.java` |
| List shop vouchers | `GET /api/shops/{shopId}/vouchers` and its detail endpoint. | Same filters. An expired voucher is "not found or expired". | `J/promotion/controller/ShopVoucherController.java`, `ShopVoucherServiceImpl.java:76-94` |
| Redemption records | Records each voucher use. | A platform redemption is one per checkout. A shop redemption is one per order. The applied discount is > 0. A checkout can't redeem a different voucher than the one already recorded. | `M/V1…sql` (`*_voucher_redemptions`), `J/promotion/validator/*` |

## 9. Checkout and orders

Audience: buyer.

**Checkout** (`POST /api/me/cart/checkout`) takes `addressId` and `paymentMethod`, and is idempotent.

- The cart must have at least one selected item. The address must belong to the caller.
- Every selected item must have an active product and shop, a valid price, and stock for its quantity. If not, checkout fails. Unavailable items are never dropped silently.
- Checkout creates one **Checkout** with one **Order per shop**.
  - Each order gets an order number (UUID), placed time, status `PENDING`, and snapshots of the recipient name, phone and address text.
  - Each order item snapshots the product name, variant options, image, unit price and quantity. Its line total is unit price × quantity.
- Order totals:
  - merchandise total = sum of the line totals;
  - discount total = the shop voucher's discount on merchandise;
  - **shipping fee = fixed 10,000 per shop** (a demo value, FLOW-08);
  - payable = merchandise − discount + shipping.
- The platform voucher discount is computed on the sum of (merchandise − shop discount) across all orders.
  - It is split across orders in proportion to each order's amount, rounded down. The rounding remainder goes to orders in list order, within each order's cap.
  - Shipping is never discounted.
  - Each order's payable and its pending payment amount are updated to match.
- Checkout creates one `PENDING` payment per order with the chosen method. It records the voucher redemptions, uses up one platform allocation unit, and reserves stock.
- Selected items are removed from the cart. The shop vouchers of the checked-out shops and the platform voucher are cleared.
- Locks are taken in a fixed order: cart, platform voucher, shop vouchers by id, allocation, then inventory by variant id.
- DB checks: line total = price × quantity; discount ≤ merchandise; shipping ≤ payable ≤ merchandise − discount + shipping; all amounts ≥ 0. Each shop appears at most once per checkout.
- Evidence: `J/cart/service/impl/CartServiceImpl.java:194`, `J/order/service/impl/CheckoutServiceImpl.java`, `J/order/service/impl/OrderServiceImpl.java`, `J/order/service/impl/OrderItemServiceImpl.java`, `M/V1…sql`, `M/V7…sql`.
- Checkout status `PENDING, COMPLETED, EXPIRED` exists, but nothing changes it.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Order history | `GET /api/me/orders` returns order summaries. | Filters: `status` (set), `tab`, `placedFrom` and `placedTo` (dates), `shopId`, `paymentStatus`. `tab` and `status` can't be combined. Results are scoped to the caller. | `J/order/controller/OrderController.java:60`, `J/order/dto/request/OrderFilter.java` |
| Order tabs and counts | `GET /api/me/orders/tab-counts` counts orders per tab. | `AWAITING_PAYMENT`: order `PENDING` and the latest payment is MoMo with status `PENDING` or `FAILED`. `AWAITING_SHIPMENT`: `PENDING`, `CONFIRMED` or `PROCESSING`, and not awaiting payment. `IN_TRANSIT`: `SHIPPED`. `AWAITING_RECEIPT_CONFIRMATION`: `DELIVERED`. `COMPLETED`: `COMPLETED`. Plus `ALL`. | `J/order/repository/query/OrderSpecifications.java`, `J/order/enums/OrderTab.java` |
| Order detail | `GET /api/me/orders/{orderId}` returns the order with items, shipments and the latest payment. | Owner only. | `OrderController.java:94` |
| Confirm receipt | `POST /api/me/orders/{orderId}/confirm-receipt` | The order must be `SHIPPED` or `DELIVERED`, and its latest payment must be `SUCCESS`. The order becomes `COMPLETED` and the reservation is fulfilled. Repeating it on a `COMPLETED` order returns 204 and changes nothing. | `OrderServiceImpl.confirmReceipt`, `J/order/validator/OrderValidator.java` |

- Order status enum: `PENDING, CONFIRMED, PROCESSING, SHIPPED, DELIVERED, COMPLETED`.
- Nothing moves an order to `CONFIRMED`, `PROCESSING`, `SHIPPED` or `DELIVERED`. The seller, admin or carrier flow doesn't exist. There is no cancel, return or refund.

## 10. Payment

Audience: buyer.

- Methods are `COD` and `MOMO`. Status is `PENDING, SUCCESS, FAILED`.
- **Pay for order** (`POST /api/me/orders/{orderId}/pay`) needs `ORDER_MANAGE` and `PAYMENT_MANAGE`, and is idempotent.
  - The order must be `PENDING`, and its latest payment must be `PENDING`.
  - The gateway is **simulated**: it always succeeds, sets `SUCCESS` and stamps `paid_at` (FLOW-05). The order status doesn't change.
- A new payment for the same order is allowed only if the latest one `FAILED` (retry rule). No endpoint creates the retry.
- The amount is ≥ 0. A `SUCCESS` payment needs `paid_at`. Provider reference is unique.
- There is no MoMo integration: `PaymentProvider` and `MomoProvider` are empty. There is no webhook or callback, no refund, and nothing checks that the amount matches at the payment boundary (FLOW-09).
- Evidence: `J/payment/service/impl/PaymentServiceImpl.java`, `J/payment/validator/PaymentValidator.java`, `J/payment/provider/*`, `M/V1…sql`, `M/V7…sql`, `M/V13…sql`.

## 11. Shipping and shipments

Audience: buyer (read only, inside order detail). **Mostly schema only.**

- Carriers have a unique name.
- An order can have several shipments. Each shipment has a carrier, a unique tracking number, shipped, delivered and estimated delivery times, and status `PENDING, READY_TO_SHIP, SHIPPED, IN_TRANSIT, DELIVERED, FAILED`. Delivered must not be before shipped.
- Shipment items map a quantity of an order item into a shipment.
- Tracking events have a time, status, title, description, location and provider event id.
- The only use is listing an order's shipments in order detail. Nothing creates shipments or tracking events. The `SHIPMENT_READ` permission is unused.
- The shipping fee is not computed by shipping. It is the checkout constant (area 9).
- The Frontend shows a shipment-tracking timeline (`../../Frontend/components/order/shipment-tracking.html`, `shipment-event.html`).
- Evidence: `M/V1…sql` (`carriers`, `shipments`, `shipment_items`, `shipment_tracking_events`), `J/shipping/service/impl/ShippingServiceImpl.java`, `J/shipping/enums/ShipmentStatus.java`.

## 12. Reviews

Audience: buyer.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Write a review | `POST /api/me/orders/{orderId}/items/{orderItemId}/review` | Only the buyer of that order item can review it, and only if the order is `DELIVERED` or `COMPLETED`. There is one review per order item. Rating is 1–5. The comment is optional free text. Up to 10 images, each the caller's own completed upload. Idempotent. | `J/engagement/controller/OrderItemReviewController.java`, `J/engagement/service/impl/ReviewServiceImpl.java`, `J/order/validator/OrderItemValidator.java`, `J/engagement/validator/ReviewValidator.java` |
| Edit a review | `PUT` on the same path. | Same eligibility. The update replaces the rating, comment and image list. The review row has an optimistic version. FLOW-04 notes that replacement versus partial update is unresolved. | `ReviewServiceImpl.updateReviewForOrderItem`, `M/V8…sql` |
| Product reviews | `GET /api/products/{productId}/reviews` | Filters: `rating` (set of 1–5), `variantId` (must belong to the product), `hasImages`, `hasComment`, and `createdFrom`/`createdTo`. | `J/engagement/controller/ProductReviewController.java`, `J/engagement/dto/request/ReviewFilter.java` |
| Review statistics | `GET /api/products/{productId}/reviews/statistics` | Rating breakdown for the product. Product and shop ratings shown elsewhere are averages of these reviews. | `ProductReviewController.java:33`, `J/engagement/service/impl/ReviewStatisticsServiceImpl.java` |

## 13. Wishlist

Audience: buyer.

- **List**: `GET /api/me/wishlist` takes the catalog filters and sorts plus `addedAt` (default `addedAt` descending).
  - Each item has a `purchasable` flag and `unavailabilityReasons`: `PRODUCT_INACTIVE`, `SHOP_INACTIVE`, `OUT_OF_STOCK`, `NO_VALID_PRICE`.
  - Inactive products stay in the list.
- **Add**: `POST /api/me/wishlist/products/{productId}` ensures the product is present. Adding an existing item returns it unchanged. Only active products can be added.
- **Remove**: `DELETE` ensures the product is absent and returns 204 even if it wasn't there.
- Each product appears once per user.
- Evidence: `J/engagement/controller/WishlistController.java`, `J/engagement/service/impl/WishlistServiceImpl.java`.

## 14. Followed shops

Audience: buyer.

- **List**: `GET /api/me/followed-shops` returns shop summaries. Only `ACTIVE` shops are listed.
- **Follow** and **unfollow** (`POST`/`DELETE /api/me/followed-shops/{shopId}`) follow the same ensure-present and ensure-absent rules as the wishlist. Only active shops can be followed.
- Each shop appears once per user. Follower counts appear on shop pages.
- Evidence: `J/engagement/controller/FollowedShopController.java`, `J/engagement/service/impl/UserShopFollowServiceImpl.java`.

## 15. Media (images)

Audience: buyer (needs `MEDIA_MANAGE` to upload); any authenticated user can download.

| Feature | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Request an upload | `POST /api/image-uploads` returns a presigned S3 PUT URL for a staging key. | Content type must be `image/jpeg`, `image/png` or `image/webp`. The key is scoped to the user (`staging/users/{userId}/…`). The upload expires after the presign TTL. | `J/media/controller/ImageUploadController.java`, `J/media/service/impl/ImageUploadServiceImpl.java`, `J/media/validator/ImageUploadValidator.java` |
| Complete an upload | `POST /api/image-uploads/{imageId}/complete` | Owner only; anyone else gets not found. The object must exist, be non-empty, and match the declared content type. The bytes must decode as an image of the declared format. The file is copied to `images/…` and marked `COMPLETED`. The staging file is deleted after commit (best effort). Completing again returns the same result. An expired upload is marked `EXPIRED` and rejected. There is no size limit and no cleanup job for abandoned uploads (MEDIA-02). | same |
| Download | `GET /api/images/{imageId}/download` returns a presigned GET URL. | Any authenticated user can download any completed image (MEDIA-05). | `J/media/controller/ImageReferenceController.java` |
| Image references | User avatar, shop profile image, category image, variant image, order item image snapshot, product images and review images all point to uploads. | Referenced uploads can't be deleted (`ON DELETE RESTRICT`). | `M/V3__image_upload_references.sql` |

Upload status: `PENDING, COMPLETED, EXPIRED`. The `media_assets` table (id, user id) has no use.

## 16. Cross-cutting behaviour

| Behaviour | What it does | Rules visible in code | Evidence |
|---|---|---|---|
| Rate limiting | Limits requests to `/api/**` globally, per IP and per user, plus per-endpoint policies. | General: global 60 tokens refilling 20/s; IP 90 refilling 15/s; user 30 refilling 5/s. Endpoint examples: login 5/min per IP (sliding window); register 3, refilling 1 per 10 min per IP; checkout 3, refilling 1 per 20 s per user; pay 2, refilling 1 per 30 s per user; review create 3, refilling 1 per 60 s per user. Over the limit returns 429 with `Retry-After`. A limiter store failure returns 503. State lives in process memory (Caffeine). The OAuth2 routes are not limited (RATE-06). | `src/main/resources/rate-limits.yml`, `J/ratelimit/**`, `docs/rate-limiting.md` |
| Idempotency keys | Six writes accept an `Idempotency-Key` and replay the stored response: change cart variant, checkout, pay for order, create address, create review, change password. | The key is 1–128 characters from `[A-Za-z0-9._:-]`, scoped by principal and operation. The request fingerprint is a keyed hash. Reusing a key with a different payload is rejected. A duplicate waits for the first request to commit. Only 2xx responses are stored. Records never expire. Login, register and refresh are not covered. | `M/V10__idempotency_records.sql`, `J/idempotency/**`, `J/*/application/*CommandApplicationService.java`, `docs/idempotency.md` |
| List conventions | Every list is paged, filterable and sortable. | Default page size 20, maximum 100. Unknown filter or sort parameters are rejected. A reversed date range is rejected. | `J/common/pagination/*`, `J/common/validation/FilterParameters.java`, `docs/pagination.md` |
| Errors | One error response format. | Messages and stack traces are not exposed. Integrity and optimistic-lock failures return 409. | `J/common/exception/GlobalExceptionHandler.java`, `application.properties` |
| Ownership | Every `/api/me/**` resource is scoped to the caller. Another user's resource returns not found. | — | `findByUserIdAnd…` / `findByCheckoutUserIdAnd…` repositories |

## 17. Seed data and crawler

Audience: ops and demo.

- `data-collector/` is a standalone Python crawler. It collects real public product, shop and image data from Shopee, Lazada and Tiki into dataset files. It never writes to the database. Variants, reviews and vouchers are not implemented (Phase 2–7). Evidence: `data-collector/README.md`.
- `tools/import_data.py` imports the dataset into PostgreSQL. `M/V5…sql` widens the description and comment columns to hold crawled text.
- Migrations seed only roles and permissions. They seed no users, shops, products, vouchers, carriers or allocations (`M/V4…sql`).

## 18. Implied but not built

| Feature | Audience | Source |
|---|---|---|
| Category browsing: category list, category page, filter by category | buyer | `../../Frontend/pages/category.html`, `../../Frontend/components/catalog/category-card.html`, `filter-category` action; `TODOlist.md` FILTER-FUTURE-01 |
| Keyword search, relevance sort, autocomplete | buyer | `../../Frontend/pages/search.html`, `../../Frontend/assets/js/pages/search.js`; `TODOlist.md` SEARCH-FUTURE-01/02/03 |
| Forgot or reset password | public | `../../Frontend/pages/auth/forgot-password.html` (`request-password-reset`) |
| Email and SMS: sending, verifying email and phone | buyer | `TODOlist.md` ("apply email and SMS service") |
| My reviews and pending reviews (items still to review) | buyer | `../../Frontend/pages/account/reviews.html`, `../../Frontend/components/review/pending-review-card.html` |
| Recommendations ("Có thể bạn sẽ yêu", "Cũng có thể bạn sẽ thích") and a home feed of products from followed shops | buyer | `../../Frontend/pages/home.html`, `../../Frontend/pages/product-detail.html` (headings `recommended-heading`, `following-heading`) |
| Buy now (skip the cart) | buyer | `../../Frontend` `buy-now` action on product detail |
| Payment result page, real MoMo payment with callback, retrying a payment | buyer | `../../Frontend/pages/payment-result.html`, `../../Frontend/components/payment/payment-modal.html`; `TODOlist.md` FLOW-05, FLOW-09 |
| Order cancel, checkout expiry, releasing reserved stock and voucher quota | buyer, system | `TODOlist.md` FLOW-01 |
| Seller and admin moving orders through `CONFIRMED`/`PROCESSING`/`SHIPPED`/`DELIVERED`; carrier tracking | seller, admin, carrier | `TODOlist.md` (last 2026-11-22 item); order and shipment enums |
| Shipping fee policy instead of the fixed 10,000 | system | `TODOlist.md` FLOW-08; `CheckoutServiceImpl.java` TODO |
| Seller features: shop registration and profile, product and variant management, stock, shop vouchers, seller order handling | seller | Implied by the schema (`shops.owner_id`, `ShopStatus.PENDING`, `ProductStatus.DRAFT`, `shop_vouchers`); `ShopService.getOwnedShopEntity` exists with no caller |
| Admin features: user management and account status, platform vouchers and allocations, shop approval and status | admin | `USER_MANAGE`, `PLATFORM_VOUCHER_MANAGE` permissions; `AccountStatus`, `ShopStatus`; `TODOlist.md` FLOW-06 |
| Facebook login | public | `SocialProvider.FACEBOOK` and the DB enum; not configured |
| Terms and privacy pages | public | `terms`, `privacy-policy` actions in `../../Frontend` |
| Health checks and observability | ops | `TODOlist.md` OPS-07 |

---

## Behaviour with no home in the `architecture.md` module table

The module table lists `shared, user, media, shop, catalog, inventory, promotion, cart, order, payment, review, engagement, recommendation, notification`. These legacy behaviours have no obvious owner:

| Behaviour | Legacy location | Why it has no home |
|---|---|---|
| **Shipping**: carriers, shipments, shipment items, tracking events, and the per-order shipping fee | `J/shipping/**`, `M/V1…sql`, `CheckoutServiceImpl` | No module owns shipping or carriers. ADR-0003 gives each Order its own shipping fee but doesn't say who computes it. |
| **Rate limiting** | `J/ratelimit/**`, `rate-limits.yml` | Cross-cutting. `security.md` requires it, but no module or `shared` entry names it. |
| **Idempotency store** | `J/idempotency/**`, `M/V10…sql` | Cross-cutting. It has a table, and `shared` holds no business logic and no schema. |
| **Object storage (S3 client)** | `J/storage/**` | `media` owns image upload/storage, but the raw S3 client was a separate package. This is probably `media`'s `integration` layer; listed for confirmation. |
| **Authentication**: login, JWT and refresh sessions, OAuth2 social accounts, CSRF, session cleanup job | `J/auth/**`, `M/V6…sql` | `user` owns "accounts, credentials, roles", but the table doesn't name tokens, sessions, social login or the security filter chain. |
| **Permissions** (fine-grained authorities beyond roles) | `permissions`, `role_permissions` tables | `user` owns roles. Permissions aren't mentioned. |
| **Categories** | `categories` table | `catalog` owns "categories" in the table, so this one is homed. Listed only because legacy never exposed it. |
| **Checkout status / expiry** | `checkouts.checkout_status` | `order` owns checkouts, so it's homed. No lifecycle exists. |
| **Platform voucher allocation to users** | `user_platform_vouchers` | Probably `promotion` ("vouchers, redemption rules, usage counts"). Allocation (who holds which voucher, and how many) isn't stated. |
| **Statistics shown on other modules' screens**: sold count from completed orders, product and shop ratings, follower counts, product counts per shop | `ProductServiceImpl`, `ShopServiceImpl`, `ReviewStatisticsServiceImpl` | The data spans `order`, `review`, `engagement` and `catalog`/`shop`. The table doesn't say who aggregates it for product cards and shop pages. |
| **Public user profile** (`GET /api/users/{id}`) | `J/user/controller/UserController.java` | Homed in `user`. Listed because its audience (any authenticated user) and purpose aren't stated anywhere. |
| **Demo seeding and data import** | `tools/import_data.py`, `data-collector/` | Not a runtime module. The map's Notes say the rebuild uses a demo seeder, but no owner is named. |
