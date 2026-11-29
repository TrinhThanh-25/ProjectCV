# Security standards

Rationale:
- [ADR-0006](../adr/0006-jwt-with-rotating-refresh-tokens.md): tokens
- [ADR-0011](../adr/0011-self-service-seller-registration.md): seller registration

## Authentication

### Access token
- A self-issued JWT, valid for 15 minutes. *(review)*
- Signed with RS256 and verified by Spring `oauth2-resource-server`. *(review)*
- Tokens carry a `kid` header so keys can be rotated. *(review)*

### Refresh token
- Opaque and random. *(review)*
- Valid for 30 days. *(auto: test)*
- Stored hashed in the database. *(review)*
- Rotated on every use. *(auto: test)*
- Reuse detection: a refresh token presented a second time revokes its whole token family. *(auto: test)*
- Logout revokes the current token family. Password change revokes every family except the caller's current one. *(auto: test)*

### Token delivery
- **Browser clients:**
  - The refresh token goes in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`.
  - The access token goes in the response body, and the client keeps it in memory.
  - *(API test)*
- **Mobile clients:** receive both tokens in the response body. *(API test)*

### Login and account
- **Login methods:** email + password, and Google login (OAuth2 client). The Google callback issues our own tokens. *(review)*
- **Email verification:** required before checkout. Verification tokens are valid for 5 minutes. *(auto: test)*
- **Password reset tokens:** single-use, valid for 30 minutes, stored hashed. *(auto: test)*
- **Password hashing:** Argon2id behind `DelegatingPasswordEncoder`. *(review)*

## Authorization

- **Roles:** `BUYER`, `SELLER`, `ADMIN`.
  - One `User` account holds roles. There is no separate seller account type.
  - An authenticated user is granted `SELLER` by calling the seller registration API, owned by the `user` module. No admin approval is involved.
  - One shop per user (`shop.owner_id` unique). Membership is stored in `shop_member(shop_id, user_id, shop_role)`, with `OWNER` as the only shop role for now.
- **Coarse checks:** URL rules in `SecurityFilterChain`. Anything not matched is denied by default. *(API tests)*
  - `/api/v1/admin/**` → `ADMIN`
  - `/api/v1/seller/**` → `SELLER`
  - `/api/v1/me/**` → authenticated
  - public catalog reads → `permitAll`
- **Method level:** `@PreAuthorize` is used for role checks only. *(review)*
- **Ownership:** enforced by query scoping, e.g. `findByIdAndShopId`. A resource that exists but belongs to someone else returns **404**, never 403. *(API tests)*
- **Seller shop ID:** always resolved from the authenticated principal, never from a path, query or body parameter. *(review + API tests)*
- **`CurrentUser`:** business code reads the caller through the `shared` interface `CurrentUser`, implemented in a security adapter. *(auto: ArchUnit rule 19)*
- **Negative tests:** every ownership rule has a test proving that another user gets 404 (e.g. seller A reading seller B's order). *(review: the test must exist)*

## Abuse protection

- **Edge rate limits:** coarse per-IP limits at Caddy. *(config)*
- **Application rate limits:** Bucket4j (in memory, single instance), per IP and per account, on login, register, password reset, refresh, review creation, and checkout. The limit values are still open. *(config + API tests)*
- **Progressive lockout:** after 5 failed login attempts, login is blocked for 15 minutes. *(auto: test)*
- **Request size:** maximum request size limits are configured. *(config)*

## Secrets

- **Production:** secrets live in AWS SSM Parameter Store (SecureString). The deploy step renders `.env` on the VM from it. *(review)*
- **Local development:** `.env.example` with fake values. *(review)*
- **Git:** no secret is ever committed. *(auto: gitleaks in CI and pre-commit)*
- **JWT signing keys:** generated once, stored as secrets, identified by `kid`. *(review)*

## Uploads

Images use presigned S3 uploads:
1. The client requests an upload slot.
2. The API returns a presigned PUT URL that enforces content type and size.
3. The client uploads directly to S3.
4. The client calls confirm.
5. The server verifies the object (magic bytes, dimensions), re-encodes it to WebP, strips EXIF data, and generates thumbnails.

*(auto: test)*

- Max 5 MB. JPEG, PNG and WebP only. *(auto: test)*
- The bucket is private. How images are served publicly is still open. *(review)*
- A scheduled job removes uploads that were never confirmed. *(auto: test)*

## MoMo IPN webhook

- The endpoint is `permitAll`, and is trusted only after these checks:
  - HMAC-SHA256 signature verification over the documented field order, compared in constant time.
  - Amount and order ID match our own record.
  - *(auto: tests)*
- Duplicates are rejected on MoMo `transId`: see [concurrency.md](concurrency.md#duplicate-delivery). *(auto: test)*
- Always respond 204 quickly, then process. *(API test)*

## Transport and exposure

- **TLS:** terminated at Caddy (automatic Let's Encrypt). *(config)*
- **CORS:** a strict allowlist of frontend origins. *(config + API test)*
- **Headers:** security headers are enabled. *(config)*
- **Actuator:** runs on a separate management port that Docker never publishes. *(config)*
- **API docs:** `/v3/api-docs` and Swagger UI are disabled in `prod`. The committed spec ([api.md](api.md#openapi-contract)) is the published contract. *(config)*

## Sensitive data in logs

These are never logged: passwords, tokens, MoMo signatures, PII. Emails and phone numbers are masked. *(review)*
