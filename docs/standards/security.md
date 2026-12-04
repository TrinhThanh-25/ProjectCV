# Security standards

Rationale:
- [ADR-0006](../adr/0006-jwt-with-rotating-refresh-tokens.md): tokens
- [ADR-0011](../adr/0011-self-service-seller-registration.md): seller registration
- [ADR-0026](../adr/0026-email-secrets-travel-in-events.md): verification codes and reset tokens in events

## Authentication

### Access token
- A self-issued JWT, valid for 15 minutes. *(review)*
- Signed with RS256 and verified by Spring `oauth2-resource-server`. *(review)*
- Tokens carry a `kid` header so keys can be rotated. *(review)*
- Claims: `sub` (User ID), `roles`, `sid` (the Session), `iss`, `iat`, `exp`. No email or other PII. *(auto: `JwtAccessTokenIssuerTest`)*
- The current Session is read from `sid`. Logout, password change and the sessions list's `current` flag rely on it, because the refresh cookie never reaches those endpoints. *(review)*
- Revocation is not checked per request: an access token stays valid until it expires, at most 15 minutes after its Session is revoked. This includes the Sessions a Suspension revokes: a suspended User's access token works until it expires. This is an accepted risk. *(review)*

### Refresh token
- Opaque and random. *(review)*
- Valid for 30 days, sliding: each rotation issues a token valid for another 30 days, so a Session idle for 30 days expires. *(auto: `RefreshIT`)*
- Stored hashed in the database. *(review)*
- Rotated on every use. *(auto: `RefreshIT`)*
- Reuse detection: a refresh token presented a second time revokes its whole Session. There is no grace window: two concurrent refreshes with the same token count as reuse, so clients MUST run one refresh at a time. *(auto: `RefreshIT`)*
- Logout revokes the current Session. Password change revokes every Session except the caller's current one. *(auto: `SessionsIT`, `ChangePasswordIT`)*

### Token delivery
- The client type comes from the `X-Client-Type` request header: `mobile` means a mobile client; a missing header or any other value means a browser client. *(auto: `RegisterAndLoginIT`)*
- **Browser clients:**
  - The refresh token goes in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`. The body's `refreshToken` is `null`.
  - The access token goes in the response body, and the client keeps it in memory.
  -   - *(auto: `RegisterAndLoginIT`, `RefreshIT`)*
- **Mobile clients:** receive both tokens in the response body. *(auto: `RegisterAndLoginIT`)*

### Login and account
- **Login methods:** email + password, and Google sign-in by ID-token exchange ([ADR-0028](../adr/0028-google-sign-in-by-id-token-exchange.md)). The client sends a Google ID token. The backend checks its signature, `iss`, `aud` (an allowlist of our client IDs), `exp` and `email_verified`, then issues our own tokens. There is no server-side OAuth2 redirect flow. *(review)*
  - A Linked Google account is matched by Google `sub`, never by email. *(auto: `GoogleSignInIT`)*
  - A verified Google email that matches an existing User links to it. If that User is unverified, their password and Login lockout are cleared and every Session is revoked before linking, which closes pre-account takeover. *(auto: `GoogleLinkExistingUserIT`, `GoogleTakeoverRaceIT`)*
- **Email verification:** required before checkout and seller registration (403 `USER_EMAIL_NOT_VERIFIED`). *(review: checkout and seller registration are not built yet)*
  - A Verification code is 6 digits, valid for 5 minutes, and burned after 5 wrong attempts. *(auto: `VerificationCodeRulesIT`, `EmailVerificationIT`)*
  - It's stored as an HMAC-SHA256 with a server secret, never as a plain hash. *(review)*
  - Only the newest code a User was sent is valid. *(auto: `VerificationCodeRulesIT`)*
- **Password reset tokens:** 256-bit random, single-use, valid for 30 minutes, stored as SHA-256. Only the newest one is valid. *(auto: `PasswordResetIT`)*
- **Secrets in events:** the plaintext code or token travels only in its `*RequestedEvent` to `notification`. Completed event publications are deleted, and a code or token is never logged. *(review)*
- **Password hashing:** Argon2id behind `DelegatingPasswordEncoder`. *(review)*

## Authorization

- **Roles:** `BUYER`, `SELLER`, `ADMIN`.
  - One `User` account holds roles. There is no separate seller account type.
  - No API grants or removes `ADMIN`. The property `user.admin.bootstrap-emails` lists Admin emails. An `ACTIVE` User on the list with a verified email is granted `ADMIN` at startup, and when they complete Email verification or a Password reset. Removing an email from the list keeps the role. An operator removes an Admin with `DELETE FROM identity.user_roles WHERE user_id = ? AND role = 'ADMIN'`, then suspends them if needed. *(auto: `AdminBootstrapServiceIT`)*
  - An Admin can't be suspended, including by themselves (422 `USER_ADMIN_NOT_SUSPENDABLE`). *(auto: `AdminSuspensionIT`)*
- **Coarse checks:** URL rules in `SecurityFilterChain`. Anything not matched is denied by default. *(auto: `SecurityFilterChainIT`)*
  - `/api/v1/admin/**` → `ADMIN`
  - `/api/v1/seller/**` → `SELLER`
  - `/api/v1/me/**` → authenticated
  - public catalog reads → `permitAll`
- **Method level:** `@PreAuthorize` is used for role checks only. *(review)*
- **Ownership:** enforced by query scoping, e.g. `findByIdAndShopId`. A resource that exists but belongs to someone else returns **404**, never 403. *(review: each endpoint has the test, e.g. `AddressDetailIT`)*
- **Seller shop ID:** always resolved from the authenticated principal, never from a path, query or body parameter. *(review)*
- **`CurrentUser`:** business code reads the caller through the `shared` interface `CurrentUser`, implemented in `platform`. *(auto: `ArchitectureRulesTest` rule 19)*
- **Negative tests:** every ownership rule has a test proving that another user gets 404 (e.g. seller A reading seller B's order). *(review: the test must exist)*

## Abuse protection

- **Application rate limits:** Bucket4j (in memory, single instance), per IP and per account, on login, register, password reset, refresh, Image upload slots, review creation, and checkout. Values are configuration properties; a hit returns 429 `RATE_LIMITED` with `Retry-After`. *(config: `marketplace.rate-limit`; auto: `AuthRateLimitIT`, `PasswordResetRateLimitIT`, `VerificationSendRateLimitIT`, `SlotRateLimitIT`)*

  | Endpoint | Per IP | Per account |
  |---|---|---|
  | login | 20 / minute | 10 / minute per email |
  | register | 5 / hour | — |
  | refresh | 60 / minute | 10 / minute per Session |
  | password reset request | 10 / hour | 3 / hour per email |
  | password reset submit | 20 / hour | — |
  | send Verification code (including the one sent at register) | 20 / hour | 1 / minute and 5 / hour per User |
  | request an Image upload slot | — | 30 / hour per User |

  A wrong Verification code needs no separate limit: 5 wrong attempts burn the code, and a new one costs a send.

  Review creation and checkout values are open ([OD-05](open-decisions.md)). Admin endpoints have no application rate limits: only Admins can call them.
- **Client IP:** the per-IP limits key on `request.getRemoteAddr()`. Behind the reverse proxy the TCP peer is the proxy, so Tomcat's `RemoteIpValve` (`server.tomcat.remoteip`) takes the client from `X-Forwarded-For` only when the peer is an internal proxy (loopback and private ranges, which covers the Docker network). From any other peer the header is ignored, so a client cannot choose its own IP. *(config: `server.tomcat.remoteip`)*
- **Login lockout:** after 5 consecutive failed login attempts on one account, login is blocked for a fixed 15 minutes, even with the right password (423 `USER_LOGIN_LOCKED` with `Retry-After`). A success resets the count. A wrong current password on password change counts as a failed attempt, and a locked account can't change its password. An unknown email returns the same 401 as a wrong password, after a dummy hash so the timing matches. A Password reset clears the lockout. *(auto: `LoginLockoutIT`, `LoginAttemptServiceIT`)*
  - **Accepted risks:** the lockout is keyed only by account, so anyone who knows an email can keep that account locked out of login. Existing Sessions keep working and a Password reset lifts the lock. A 423 also tells the caller that the email has an account, as register's 409 already does. Both are accepted at this scale. *(review)*
- **Request size:** a JSON body is at most 1 MB (413 `PAYLOAD_TOO_LARGE`), and header and form sizes are capped. *(config: `marketplace.http.max-request-body-size`, `server.*` sizes; auto: `ChunkedBodyLimitIT`, `RequestSizeLimitFilterTest`)*

## Secrets

- **Local development:** `.env.example` with fake values. *(review)*
- **Git:** no secret is ever committed. *(auto: gitleaks in CI check 7 and the lefthook pre-commit hook)*
- **JWT signing keys:** generated once, stored as secrets, identified by `kid`. Configured as a list of keys with one active `kid`: every listed key verifies, only the active one signs. Under `local`, if no key is configured, the app generates an ephemeral key pair at startup, so no private key is ever committed. *(review)*

## Uploads

Images use presigned S3 uploads:
1. The client requests an upload slot.
2. The API returns a presigned PUT URL that enforces content type and size: the client declares the exact byte size, and the URL signs both `Content-Type` and `Content-Length`.
3. The client uploads directly to S3.
4. The client Confirms.
5. The server verifies the object (magic bytes, dimensions), applies the EXIF orientation, re-encodes it to WebP without any metadata, generates the fixed sizes, and deletes the raw upload.

*(auto: `UploadSlotIT`, `ConfirmImageIT`)*

- Max 5 MB. JPEG, PNG and WebP only. Each edge 100–10,000 px, and at most 50 megapixels, checked from the header before decoding. *(auto: `ConfirmFailuresIT`, `UploadSlotIT`)*
- At most 20 unconfirmed Images per User (a soft cap). *(auto: `PendingCapIT`)*
- The bucket is private. In `prod`, CloudFront with Origin Access Control serves only the `images/` prefix. Uploads under `pending/` are never publicly readable. An Image URL is derived from its ID and configuration through `ImageUrls` in `shared`, never signed ([ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)). *(review)*
- Presigned URLs are never logged. *(auto: `UploadSlotIT`, `ConfirmImageIT`)*
- A scheduled job removes uploads that were never confirmed. *(auto: `PendingImageCleanupIT`)*

## Transport and exposure

- **CORS:** a strict allowlist of frontend origins. The production allowlist is open ([OD-07](open-decisions.md)). *(config: `marketplace.cors.allowed-origins`)*
- **Headers:** Spring Security's default security headers plus a Content-Security-Policy. *(config: `StatelessApiSecurity`)*
- **Actuator:** runs on a separate management port and exposes only `health` and `info`. *(config: `management` in `application.yml`; auto: `ManagementEndpointsIT`)*
- **API docs:** `/v3/api-docs` and Swagger UI are disabled in `prod`. The committed spec ([api.md](api.md#openapi-contract)) is the published contract. *(auto: `ApiDocsDisabledInProdIT`)*

## Sensitive data in logs

- Never logged: passwords, tokens, Verification codes, presigned URLs, MoMo signatures. *(review)*
- **PII** is email addresses, phone numbers and postal addresses. A log line carries PII only masked, never the full value. *(review)*

## Outbound calls

- Every client that calls an external system (Google's keys endpoint, S3, the mail server, MoMo) sets an explicit connect timeout and read timeout in configuration. *(review)*

## Planned

These apply when the thing they describe is built.

- **Seller registration:** an authenticated User is granted `SELLER` by calling the seller registration API, owned by the `user` module. No admin approval is involved. The endpoint's shape is open ([OD-04](open-decisions.md)).
- **Shop membership:** one shop per user (`shops.owner_id` unique). Membership is stored in `shop_members(shop_id, user_id, shop_role)`, with `OWNER` as the only shop role for now.
- **Edge:** Caddy terminates TLS (automatic Let's Encrypt) and applies coarse per-IP rate limits ([OD-05](open-decisions.md)).
- **Secrets in production:** secrets live in AWS SSM Parameter Store (SecureString). The deploy step renders `.env` on the VM from it.
- **Actuator port:** Docker Compose never publishes the management port.

### MoMo IPN webhook

- The endpoint is `permitAll`, and is trusted only after these checks:
  - HMAC-SHA256 signature verification over the documented field order, compared in constant time.
  - Amount and order ID match our own record.
- Duplicates are rejected on MoMo `transId`: see [concurrency.md](concurrency.md#momo-ipn).
- Always respond 204 quickly, then process.
