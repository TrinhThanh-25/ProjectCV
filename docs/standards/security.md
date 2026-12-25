# Security standards

Rationale:
- [ADR-0006](../adr/0006-jwt-with-rotating-refresh-tokens.md): tokens
- [ADR-0011](../adr/0011-self-service-seller-registration.md): seller registration
- [ADR-0026](../adr/0026-email-secrets-travel-in-events.md): verification codes and reset tokens in events
- [ADR-0028](../adr/0028-google-sign-in-by-id-token-exchange.md): Google sign-in

## Authentication

### Access token
- A self-issued JWT, valid for 15 minutes. `identity` owns the issue and verify code and the keys, and `platform` takes the decoder and the converter as plain Spring beans. *(review)*
- Signed with RS256 and verified by Spring `oauth2-resource-server`. *(review)*
- Carries a `kid` header so keys can be rotated. *(review)*
- Claims: `sub` (User ID), `roles`, `sid` (the Session), `iss`, `iat`, `exp`. No email or other PII. *(auto: `JwtAccessTokenIssuerTest`)*
- The decoder requires `iss` to equal the configured issuer under every profile, and refuses a token with none. The issuer is `marketplace.security.jwt.issuer`. It defaults to `marketplace` outside `prod`, and under `prod` the application does not start without it. *(auto: `KidJwtDecoderTest`, `JwtIssuerProfileTest`)*
- The current Session is read from `sid`, because the refresh cookie never reaches logout, password change or the sessions list. *(review)*
- Revocation is not checked per request: an access token, including a suspended User's, stays valid until it expires. This is an accepted risk. *(review)*

### Refresh token
- Opaque and random, stored hashed. *(review)*
- Valid for 30 days, sliding: each rotation issues a token valid for another 30 days. *(auto: `RefreshIT`)*
- Rotated on every use. *(auto: `RefreshIT`)*
- A refresh token presented a second time revokes its whole Session. There is no grace window, so clients run one refresh at a time. *(auto: `RefreshIT`)*
- Logout revokes the current Session. Password change revokes every Session except the current one. *(auto: `SessionsIT`, `ChangePasswordIT`)*

### Token delivery
- The client type comes from the `X-Client-Type` header: `mobile` is a mobile client, and anything else, or no header, is a browser client. *(auto: `RegisterAndLoginIT`)*
- A browser client gets the refresh token in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`, with `refreshToken: null` in the body. *(auto: `RegisterAndLoginIT`, `RefreshIT`)*
- A browser client gets the access token in the body and keeps it in memory. *(auto: `RegisterAndLoginIT`)*
- A mobile client gets both tokens in the body. *(auto: `RegisterAndLoginIT`)*

### Passwords
- A password is 8 to 128 characters, with no composition rules (NIST SP 800-63B). *(review)*
- The same limits apply on register, password change and Password reset. *(review)*
- Passwords are hashed with Argon2id behind `DelegatingPasswordEncoder`. *(review)*

### Login and account
- Login is by email and password, or by Google sign-in through ID-token exchange. There is no server-side OAuth2 redirect flow. *(review)*
- The backend checks a Google ID token's signature, `iss`, `aud` (an allowlist of our client IDs), `exp` and `email_verified`, then issues our own tokens. *(review)*
- A Linked Google account is matched by Google `sub`, never by email. *(auto: `GoogleSignInIT`)*
- A verified Google email that matches an existing unverified User clears that User's password and Login lockout and revokes every Session before linking, which closes pre-account takeover. *(auto: `GoogleLinkExistingUserIT`, `GoogleTakeoverRaceIT`)*
- Email verification is required before checkout and seller registration (403 `IDENTITY_EMAIL_NOT_VERIFIED`). *(auto: `SellerRegistrationIT.unverifiedUserIsRefused`, `CheckoutIT.unverifiedEmailIs403`)*
- A Verification code is 6 digits, valid for 5 minutes, and burned after 5 wrong attempts. *(auto: `VerificationCodeRulesIT`, `EmailVerificationIT`)*
- A Verification code is stored as HMAC-SHA256 with a server secret, never as a plain hash. *(review)*
- Only the newest Verification code a User was sent is valid. *(auto: `VerificationCodeRulesIT`)*
- A Password reset token is 256-bit random, single-use, valid for 30 minutes, stored as SHA-256, and only the newest is valid. *(auto: `PasswordResetIT`)*
- The plaintext code or token travels only in its `*RequestedEvent` to `notification`, and is never logged. *(review)*

## Authorization

- **Seller registration:** `POST /api/v1/me/seller-registration`, owned by `identity`, with no body and no admin approval. It needs Email verification and answers 200 with a `TokenResponse`, delivered like login ([token delivery](#authentication)). It reissues the caller's Session tokens so they carry `SELLER`: the Session's unused Refresh tokens are deleted (not marked used, so the old token fails without Reuse detection) and the Session's expiry does not slide. Repeating it is harmless. *(auto: `SellerRegistrationIT`, `SellerRegistrationRaceIT`)*
- Roles are `BUYER`, `SELLER` and `ADMIN`, held by one `User` account. There is no separate seller account type. *(review)*
- No API grants or removes `ADMIN`. *(review)*
- An `ACTIVE` User whose verified email is listed in `marketplace.admin.bootstrap-emails` is granted `ADMIN` at startup, and when they complete Email verification or a Password reset. *(auto: `AdminBootstrapServiceIT`)*
- Removing an email from the list keeps the role. An operator removes an Admin by hand: [docs/runbooks/admin.md](../runbooks/admin.md). *(review)*
- `SecurityFilterChain` URL rules deny anything not matched. *(auto: `SecurityFilterChainIT`)*
  - `/api/v1/admin/**` → `ADMIN`
  - `/api/v1/seller/**` → `SELLER`
  - `/api/v1/me/**` → authenticated
  - `/api/v1/auth/**` and public reads (`GET /api/v1/categories`, `GET /api/v1/products`, `GET /api/v1/products/{slug}`, `GET /api/v1/products/{productId}/reviews`, `GET /api/v1/products/{productId}/review-statistics`, `GET /api/v1/shops/{slug}`) → `permitAll`
- `@PreAuthorize` is used for role checks only. *(review)*
- Ownership is enforced by query scoping (`findByIdAndUserId`). A resource that belongs to someone else returns 404, never 403. *(review: each endpoint has the test, e.g. `AddressDetailIT`)*
- Every ownership rule has a negative test where another user gets 404. *(review)*
- Business code reads the caller through `CurrentUserApi` from `identity`, which implements it. *(auto: `ArchitectureRulesTest` rule 19)*

## Abuse protection

- Bucket4j rate limits (in memory, single instance), per IP and per account. Values are configuration properties. A hit returns 429 `RATE_LIMITED` with `Retry-After`. *(config: `marketplace.rate-limit`; auto: `AuthRateLimitIT`, `PasswordResetRateLimitIT`, `VerificationSendRateLimitIT`, `SlotRateLimitIT`, `GoogleRateLimitIT`, `CheckoutRateLimitIT`, `VoucherClaimRateLimitIT`, `ReviewCreateRateLimitIT`)*

  | Endpoint | Per IP | Per account |
  |---|---|---|
  | login | 20 / minute | 10 / minute per email |
  | register | 5 / hour | — |
  | refresh | 60 / minute | 10 / minute per Session |
  | password reset request | 10 / hour | 3 / hour per email |
  | password reset submit | 20 / hour | — |
  | send Verification code (including the one sent at register, and an Email change start) | 20 / hour | 1 / minute and 5 / hour per User |
  | request an Image upload slot | — | 30 / hour per User |
  | Google sign-in (ID-token exchange) | 20 / minute | — |
  | checkout, the Cart path and buy now alike (taken before the `Idempotency-Key` is claimed, so a replay counts too) | — | 10 / minute per User |
  | voucher Claim (success and failure alike; the entered code is never logged) | — | 10 / 15 minutes per User |
  | create a Review (taken before the `Idempotency-Key` is claimed, so a replay counts too; edits aren't counted) | — | 20 / hour per User |

- **Rate-limit names:** each name a caller takes from `RateLimitApi` is checked against `marketplace.rate-limit.limits` when the caller's bean is built, and a missing name stops startup. *(auto: `Bucket4jRateLimiterTest`, `AuthRateLimitTest`, `SlotRateLimitConfigTest`)*
- The Google sign-in limit is checked before the ID token is, so a rejected token uses up the allowance as well. It is per IP only, because the account is unknown until the token is verified. *(auto: `GoogleRateLimitIT`)*
- A wrong Verification code needs no separate limit: 5 wrong attempts burn the code, and a new one costs a send. *(review)*
- Admin endpoints have no rate limits. *(review)*
- Per-IP limits key on `request.getRemoteAddr()`. Tomcat's `RemoteIpValve` takes the client from `X-Forwarded-For` only when the peer is an internal proxy (loopback and private ranges), so a client cannot choose its own IP. *(config: `server.tomcat.remoteip`)*
- **Login lockout:** after 5 consecutive failed logins on one account, login is blocked for 15 minutes, even with the right password (423 `IDENTITY_LOGIN_LOCKED` with `Retry-After`). *(auto: `LoginLockoutIT`, `LoginAttemptServiceIT`)*
  - A success resets the count, and a Password reset clears the lockout.
  - A wrong current password on password change counts as a failure, and a locked account can't change its password.
  - An unknown email returns the same 401 as a wrong password, after a dummy hash so the timing matches.
  - Accepted risks: anyone who knows an email can keep that account locked out of login, and a 423 reveals that the email has an account. *(review)*
- A JSON body is at most 1 MB (413 `PAYLOAD_TOO_LARGE`), and header and form sizes are capped. *(config: `marketplace.http.max-request-body-size`, `server.*` sizes; auto: `ChunkedBodyLimitIT`, `RequestSizeLimitFilterTest`)*

## Secrets

- Local development uses `.env.example` with fake values. *(review)*
- No secret is ever committed. *(auto: gitleaks in CI check 7 and the lefthook pre-commit hook)*
- JWT signing keys are configured as a list with one active `kid`: every listed key verifies, only the active one signs. *(review)*
- Under `local`, with no key configured, the app generates an ephemeral key pair at startup. *(review)*

## Uploads

Images use presigned S3 uploads: the client requests a slot, uploads directly to S3 with the presigned PUT, and Confirms. *(auto: `UploadSlotIT`, `ConfirmImageIT`)*

- The presigned URL signs both `Content-Type` and `Content-Length`, from the exact byte size the client declares. *(auto: `UploadSlotIT`)*
- On Confirm the server verifies the object (magic bytes, dimensions), applies the EXIF orientation, re-encodes it to WebP without metadata, generates the fixed sizes, and deletes the raw upload. *(auto: `ConfirmImageIT`)*
- Max 5 MB. JPEG, PNG and WebP only. Each edge 100–10,000 px, at most 50 megapixels, checked from the header before decoding. *(auto: `ConfirmFailuresIT`, `UploadSlotIT`)*
- At most 20 unconfirmed Images per User. *(auto: `PendingCapIT`)*
- The bucket is private. In `prod`, CloudFront with Origin Access Control serves only `images/`, and `pending/` is never publicly readable ([ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)). *(review)*
- An Image URL is derived from its ID through `ImageUrls` in `shared`, never signed. *(review)*
- Presigned URLs are never logged. *(auto: `UploadSlotIT`, `ConfirmImageIT`)*
- A scheduled job removes uploads that were never confirmed. *(auto: `PendingImageCleanupIT`)*

## Transport and exposure

- CORS is a strict allowlist of frontend origins. The production list is open ([OD-07](open-decisions.md)). *(config: `marketplace.cors.allowed-origins`)*
- Spring Security's default security headers plus a Content-Security-Policy. *(config: `StatelessApiSecurity`)*
- Actuator runs on a separate management port and exposes only `health` and `info`. *(config: `management` in `application.yml`; auto: `ManagementEndpointsIT`)*
- `/v3/api-docs` and Swagger UI are disabled in `prod`. *(auto: `ApiDocsDisabledInProdIT`)*

## Logs

- Never logged: passwords, tokens, Verification codes, presigned URLs, MoMo signatures. *(review)*
- Logs identify a User by ID, never by email, phone or address. A value that really must appear is masked (`t***@example.com`). *(review)*

## Outbound calls

- Every client of an external system (Google's keys endpoint, S3, the mail server, MoMo) sets an explicit connect and read timeout. *(config: `marketplace.google.connect-timeout` and `read-timeout`, `marketplace.media.s3.api-call-timeout` and `api-call-attempt-timeout`, `spring.mail.properties.mail.smtp.*`; a new client: review)*

## Planned

These apply when the thing they describe is built.

- **Seller shop ID:** always resolved from the authenticated principal, never from a path, query or body parameter.
- **Shop membership:** one shop per user (`shops.owner_id` unique), with no members table: the owner is the sole member ([ADR-0041](../adr/0041-one-shop-per-seller-without-a-members-table.md)).
- **Edge:** Caddy terminates TLS (automatic Let's Encrypt) and applies coarse per-IP rate limits ([OD-05](open-decisions.md)).
- **Secrets in production:** AWS SSM Parameter Store (SecureString). The deploy renders `.env` on the VM from it.
- **Actuator port:** Docker Compose never publishes the management port.

### MoMo IPN webhook

- The endpoint is `permitAll`, and trusted only after an HMAC-SHA256 signature check over the documented field order, compared in constant time.
- The amount and order ID match our own record.
- Duplicates are rejected on MoMo `transId` ([concurrency.md](concurrency.md#planned)).
- The endpoint responds 204 quickly, then processes.
