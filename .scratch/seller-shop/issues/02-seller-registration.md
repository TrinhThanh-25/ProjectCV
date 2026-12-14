# 02: Seller registration

**What to build:** a User with a verified email registers as a Seller with one call, and gets back tokens that already carry `SELLER`. Those tokens open `/api/v1/seller/**` straight away, without signing in again. The call is safe to repeat. It resolves OD-04. Covers stories 1–6 (P1).

**Blocked by:** 01 (both change `SessionService` and the sign-in paths)

**Status:** ready-for-agent

Spec: [Seller shop](../spec.md) (Modules and edges, API contract)

- [ ] `POST /api/v1/me/seller-registration` in `identity`'s `web.buyer`. It has no body and answers 200 with the existing `TokenResponse`.
- [ ] Tokens are delivered through the same path login and refresh use (`X-Client-Type`, `RefreshCookies`), as security.md's Token delivery rules require. A browser client gets the new Refresh token as the `HttpOnly` refresh cookie, scoped to `/api/v1/auth/refresh`, with `refreshToken: null` in the body. A `mobile` client gets both tokens in the body.
- [ ] One transaction:
  1. Require Email verification, or return 403 `IDENTITY_EMAIL_NOT_VERIFIED`.
  2. Insert the `SELLER` role with `ON CONFLICT DO NOTHING`.
  3. Call `SessionService.reissue(UserId, SessionId)` for the caller's Session.
- [ ] `SessionService.reissue`:
  - Checks the Session is the caller's, not revoked and not expired. If not, it gives the same 401 a refresh of a revoked Session gets.
  - Deletes the Session's unused Refresh tokens. It doesn't mark them used, so Reuse detection doesn't fire.
  - Reloads the roles and issues a new pair. It doesn't slide the Session's expiry.
- [ ] An existing `SELLER` gets 200 and fresh tokens, and the role rows don't change.
- [ ] No event is published. The User ID is logged at INFO, and tokens are never logged.
- [ ] security.md "Seller registration" gives the path, the empty body, the 200 `TokenResponse`, the idempotency, and that the Session's tokens are reissued. open-decisions.md moves OD-04 to Resolved with a pointer to it. security.md's email verification line drops "neither is built yet" for seller registration and cites `SellerRegistrationIT.unverifiedUserIsRefused`.
- [ ] `testsupport` gains `SellerSupport`, which registers, verifies and becomes a Seller over HTTP and returns the new tokens.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** the `SELLER` role insert

| Requirement | Test |
|---|---|
| Stories 1, 2 | `SellerRegistrationIT.registersAndNewTokensCarrySeller` |
| Stories 2, 5: token delivery per client type | `SellerRegistrationIT.browserGetsRefreshCookie`, `SellerRegistrationIT.mobileGetsTokensInBody` |
| Story 3 | `SellerRegistrationIT.unverifiedUserIsRefused` |
| Story 4 | `SellerRegistrationIT.registeringTwiceIsHarmless` |
| Story 5 | `SellerRegistrationIT.oldRefreshTokenFailsWithoutEndingTheSession` |
| Story 6 | `SellerRegistrationIT.otherSessionGetsSellerOnRefresh` |
| NFR: old tokens deleted, Reuse detection not fired | `SellerRegistrationIT.oldRefreshTokenFailsWithoutEndingTheSession` |
| NFR: concurrent registrations leave one role row | `SellerRegistrationRaceIT` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Required test: contended write path | `SellerRegistrationRaceIT` |
