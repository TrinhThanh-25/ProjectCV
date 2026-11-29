# Rate limiting

**Initial provisional limits — subject to benchmarking and production traffic evaluation.**

`PRE_AUTH` runs after CORS and before CSRF and bearer authentication. `POST_AUTH` runs after bearer authentication and before authorization. Both stages use the same local store. Endpoint rules use the HTTP method and Spring `PathPattern`. The most specific pattern wins within a stage and method, with configuration order breaking ties. Path variable values do not affect the quota key.

All requests under `/api/**` that reach `PRE_AUTH` use `api-global` and `api-ip`. Authenticated users who reach `POST_AUTH` also use `api-user`. The specialized policies below are additional. Catalog reads currently require authentication, and their IP quotas run before JWT processing.

| Policy | HTTP method and path | Stage | Scope | Algorithm | Capacity | Refill or window |
|---|---|---|---|---|---:|---|
| `api-global` | All applicable `/api/**` requests | `PRE_AUTH` | `GLOBAL` | Token Bucket | 60 | 20 tokens per 1s |
| `api-ip` | All applicable `/api/**` requests | `PRE_AUTH` | `IP` | Token Bucket | 90 | 15 tokens per 1s |
| `api-user` | All applicable `/api/**` requests | `POST_AUTH` | `USER` | Token Bucket | 30 | 5 tokens per 1s |
| `login-ip` | `POST /api/auth/login` | `PRE_AUTH` | `ENDPOINT_IP` | Sliding Window | — | 5 requests per 1m |
| `register-ip` | `POST /api/auth/register` | `PRE_AUTH` | `ENDPOINT_IP` | Token Bucket | 3 | 1 token per 10m |
| `refresh-ip` | `POST /api/auth/refresh` | `PRE_AUTH` | `ENDPOINT_IP` | Token Bucket | 15 | 1 token per 6s |
| `product-list-ip` | `GET /api/products`<br>`GET /api/shops/{shopId}/products` | `PRE_AUTH` | `ENDPOINT_IP` | Token Bucket | 40 | 5 tokens per 1s |
| `product-detail-ip` | `GET /api/products/{productId}` | `PRE_AUTH` | `ENDPOINT_IP` | Token Bucket | 60 | 10 tokens per 1s |
| `product-reviews-ip` | `GET /api/products/{productId}/reviews` | `PRE_AUTH` | `ENDPOINT_IP` | Token Bucket | 30 | 5 tokens per 1s |
| `cart-read-user` | `GET /api/me/cart` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 20 | 5 tokens per 1s |
| `cart-item-user` | `POST /api/me/cart/items`<br>`PUT /api/me/cart/items/{itemId}`<br>`DELETE /api/me/cart/items/{itemId}`<br>`PUT /api/me/cart/items/{itemId}/selection`<br>`PUT /api/me/cart/selection` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 10 | 2 tokens per 1s |
| `checkout-user` | `POST /api/me/cart/checkout` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 3 | 1 token per 20s |
| `checkout-global` | `POST /api/me/cart/checkout` | `POST_AUTH` | `ENDPOINT_GLOBAL` | Token Bucket | 10 | 2 tokens per 1s |
| `payment-user` | `POST /api/me/orders/{orderId}/pay` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 2 | 1 token per 30s |
| `payment-global` | `POST /api/me/orders/{orderId}/pay` | `POST_AUTH` | `ENDPOINT_GLOBAL` | Token Bucket | 6 | 1 token per 1s |
| `order-history-user` | `GET /api/me/orders` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 10 | 2 tokens per 1s |
| `order-detail-user` | `GET /api/me/orders/{orderId}` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 20 | 5 tokens per 1s |
| `voucher-apply-user` | `PUT /api/me/cart/platform-voucher`<br>`PUT /api/me/cart/shops/{shopId}/voucher` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 5 | 1 token per 10s |
| `review-create-user` | `POST /api/me/orders/{orderId}/items/{orderItemId}/review` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 3 | 1 token per 60s |
| `wishlist-write-user` | `POST /api/me/wishlist/products/{productId}`<br>`DELETE /api/me/wishlist/products/{productId}` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 10 | 1 token per 5s |
| `shop-follow-user` | `POST /api/me/followed-shops/{shopId}`<br>`DELETE /api/me/followed-shops/{shopId}` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 10 | 1 token per 5s |
| `profile-address-user` | `PUT /api/me`<br>`PUT /api/me/addresses/{addressId}` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 5 | 1 token per 10s |
| `upload-url-user` | `POST /api/image-uploads` | `POST_AUTH` | `ENDPOINT_USER` | Token Bucket | 5 | 1 token per 10s |

Policies shared across methods or routes in a row also share the same logical endpoint ID. Checkout and payment each use both the per-user and aggregate policies. Login retains a sliding window of five requests per minute.

## Endpoints with general limits only

| Area | Methods and paths |
|---|---|
| Auth and CSRF | `GET /api/csrf`, `POST /api/auth/logout`, `PUT /api/auth/password` |
| Users and addresses | `GET /api/users/{userId}`, `GET /api/me`, `GET /api/me/addresses`, `GET /api/me/addresses/{addressId}`, `POST /api/me/addresses`, `DELETE /api/me/addresses/{addressId}` |
| Cart and vouchers | `DELETE /api/me/cart/platform-voucher`, `DELETE /api/me/cart/shops/{shopId}/voucher`, `GET /api/platform-vouchers`, `GET /api/platform-vouchers/{voucherId}`, `GET /api/me/platform-vouchers`, `GET /api/shops/{shopId}/vouchers`, `GET /api/shops/{shopId}/vouchers/{voucherId}` |
| Shops and engagement | `GET /api/shops/{shopId}`, `GET /api/me/followed-shops`, `GET /api/me/wishlist`, `PUT /api/me/orders/{orderId}/items/{orderItemId}/review` |
| Media | `GET /api/images/{imageId}/download`, `POST /api/image-uploads/{imageId}/complete` |

The backend has no dedicated category list, product search, forgot-password, OTP or verification-email, voucher claim, or admin bulk endpoint. Product list query variants use the product-list quota. Methods without a specialized rule, including implicit `HEAD`, use the applicable general limits. OAuth2 browser redirects and callbacks are outside `/api/**`.

## Changing thresholds

Edit [rate-limits.yml](../src/main/resources/rate-limits.yml), imported by `application.properties`. Token Bucket uses `capacity`, `refill-tokens` and `refill-period`. Sliding Window uses `max-requests` and `window`. Keep rule references under `general` or `endpoint-rules`. The same policy ID belongs to one stage. Restart with the updated configuration. `app.rate-limit.enabled=false` bypasses enforcement. The test profile bypasses the default quotas so separate tests do not compete for quota.

## Storage and tuning

Caffeine stores state per application instance and resets on restart. Weighted size limits bound cache memory and can evict active buckets, which then restart at full capacity. Quota updates are atomic per key. Earlier policy charges remain when a later policy rejects the request. A shared store is required for a quota across multiple instances.

Track requests per second and HTTP 429 rejection rate by policy and endpoint, p95/p99 latency, CPU and memory utilization, database connection pool utilization, and rate limit cache size and evictions. Measure Redis latency when a Redis-backed store is introduced.
