# Seller shop

> Amended 2026-12-14 after the code review: only the suspend and reinstate endpoints, their events and the codes `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE` are removed. The Account status, its migration (frozen on a shared branch), the suspension time and reason, the admin list `status` filter and fields, and every suspended check stay ([the draft ADR](../../docs/adr/draft-user-suspend-and-reinstate-endpoints-removed.md)). Story 32 and the parts of story 33 and ticket 01 that remove them are void; story 31 stands.

Status: ready-for-agent
Agreed with the user (2026-12-14) over three rounds of grilling (Q1–Q17). Changes from the recommendations: the Shop has no phone (Q3). Admin features are limited to the read-only shop list and detail, and Shop suspension is planned for later (Q6). User suspension and reinstatement are removed from the whole app (Q10, option b), as ticket 01 of this feature on the same branch. The Shop keeps an `ACTIVE`/`INACTIVE` status, set by the Seller, and `SUSPENDED` is kept back for the planned admin suspension (Q12, Q17 option c).
Roadmap: step 6 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It creates the `shop` module and resolves [OD-04](../../docs/standards/open-decisions.md).
Blocked by: none. It builds on [Accounts and auth](../accounts-and-auth/spec.md) (Sessions, refresh rotation), [Email verification and reset](../email-verification-and-reset/spec.md) (Email verification), [Admin user management](../admin-user-management/spec.md) (the admin list pattern) and [Media upload](../media-upload/spec.md) (`MediaApi.requireUsable`, `ImageResponse`, `ImageUrls`).
Rules: [architecture.md](../../docs/standards/architecture.md), [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [ADR-0011](../../docs/adr/0011-self-service-seller-registration.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [the identity ADR](../../docs/adr/draft-identity-owns-accounts-and-the-access-token.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Seller**, **Seller registration**, **Shop**, **Shop deactivation**, **Shop suspension**, **Email verification**, **Session**, **Refresh token**).

## Problem Statement

Every User is a Buyer, and nobody can sell. The `SELLER` role exists in the schema and the security chains, but no call grants it. There is no Shop to attach Products to, so `catalog-and-stock` (step 7) has nothing to build on. A User who wants to sell has no way to set up a shop name, an address or a logo, and an Admin can't see which Shops exist.

## Solution

A User with a verified email registers as a Seller with one call to `identity`. The response carries new tokens with the `SELLER` role, so the client can use the seller endpoints straight away without signing in again.

The Seller then creates their one Shop under `/api/v1/seller/shop`, giving a name, an optional description and an address line. They can add a logo and a banner from their own confirmed Images. The platform gives the Shop a slug made from its name, which never changes. The Seller reads and edits the Shop's profile, and can deactivate the Shop and reactivate it later.

An Admin can list Shops, filtered by part of the name and by status, and open a Shop's detail. Suspending a Shop is planned for later.

## User Stories

### Seller registration
1. As a User with a verified email, I want to register as a Seller, so that I can open a Shop.
2. As a new Seller, I want the registration response to give me tokens that already carry `SELLER`, so that I can call the seller endpoints without signing in again.
3. As a User without Email verification, I want seller registration refused with a clear code, so that I know to verify my email first.
4. As a Seller, I want registering again to succeed and change nothing except giving me fresh tokens, so that a retried request does no harm.
5. As a new Seller, I want the Refresh token I held before registering to stop working without ending my Session, so that a token without `SELLER` can't keep being renewed, and so that a client still holding it isn't logged out.
6. As a new Seller signed in on another device, I want that device to get `SELLER` on its next refresh, so that I don't have to sign in there again.

### Creating and reading my Shop
7. As a Seller, I want to create my Shop with a name, an optional description and an address line, so that I have a place to sell from.
8. As a Seller, I want to read my Shop, so that I can see its profile, slug and status.
9. As a Seller, I want a second Shop creation refused, so that I keep exactly one Shop.
10. As a Seller, I want a name that another Shop already uses, whatever its case, refused, so that Buyers can't confuse two Shops.
11. As a Seller, I want a clear error for invalid input (a blank name, a name over 100 characters, a description over 2000, an address line under 12 or over 255), so that I can correct it.
12. As a Seller who has not created a Shop yet, I want reading my Shop to say there is none, so that the client knows to show the create form.
13. As a Buyer who isn't a Seller, I want the seller Shop endpoints refused, so that only Sellers open Shops.
14. As a Seller, I want my Shop's slug made from its name, readable and in ASCII (for example `cua-hang-do-go` for "Cửa Hàng Đồ Gỗ"), so that links to my Shop are readable.
15. As a Seller whose name folds to a slug that's already taken (for example "Cà Phê" after "Ca Phe"), I want a numbered slug (`ca-phe-2`), so that my Shop is still created.

### Editing the profile
16. As a Seller, I want to replace my Shop's name, description and address line, so that I can keep the profile accurate.
17. As a Seller, I want my slug unchanged when I rename the Shop, so that links already shared keep working.
18. As a Seller, I want renaming to a name another Shop uses refused, so that names stay unique.
19. As a Seller, I want to set my Shop's logo and banner to my own confirmed Images, and get them back with their public URLs, so that my Shop has a recognisable look.
20. As a Seller, I want to remove the logo or the banner by sending `null`, so that I can go back to no image.
21. As a Seller, I want an Image that isn't mine, isn't confirmed or doesn't exist refused, without being told which, so that nobody can borrow another User's picture or probe Image IDs.

### Shop deactivation
22. As a Seller, I want to deactivate my Shop, so that I can pause selling without losing it.
23. As a Seller, I want to reactivate my deactivated Shop, so that I can sell again.
24. As a Seller, I want setting the status my Shop already has to succeed and change nothing, so that a retried request is harmless.
25. As a Seller, I want to keep editing my Shop's profile while it is deactivated, so that I can prepare it before reactivating.

### Admin
26. As an Admin, I want to list Shops newest first, with pages, so that I can see who sells on the platform.
27. As an Admin, I want to filter the list by part of the name and by status, so that I can find a Shop quickly.
28. As an Admin, I want to read a Shop's detail with its owner's User ID, so that I can open the owner through the admin user detail.
29. As an Admin, I want an unknown Shop ID to return 404, so that the client can show a clear message.
30. As a Seller or a Buyer, I want the admin Shop endpoints refused, so that only Admins see every Shop.

### Removing User suspension
31. As the platform, I want no way to suspend or reinstate a User until the admin features are designed, so that the app carries no admin action nobody uses yet.
32. As an Admin, I want the admin user list and detail to keep working without Account status, so that I can still look Users up.
33. As a User, I want sign-in, refresh, Google sign-in, Password reset, change password and Email change to behave as before, minus every suspended case, so that removing suspension breaks nothing else.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 31 | P1 | `POST` and `DELETE /api/v1/admin/users/{id}/suspension` are gone from the committed OpenAPI spec, and an Admin's request to either gets 404 `NOT_FOUND` (no route matched, api.md). `users` has no `status`, `suspended_at` or `suspension_reason` column (`IdentityDb`). |
| 32 | P1 | `GET /api/v1/admin/users` and `/{id}` as an Admin: 200, with no `status`, `suspendedAt` or `suspensionReason` field. `?status=SUSPENDED` no longer filters: the list returns the same Users as without it. |
| 33 | P1 | The existing auth, refresh, Google, reset, change-password and Email change ITs pass with only their suspended cases removed. |
| 1, 2 | P1 | Register and verify a User, `POST /api/v1/me/seller-registration`: 200 with `accessToken`, `expiresIn` and `refreshToken`. `GET /api/v1/me` with the new access token shows `roles: [BUYER, SELLER]`, and a request with it to a `/api/v1/seller/**` probe passes the role check. The old access token still gets 403 there. A browser client (no `X-Client-Type`) gets the new Refresh token as the refresh cookie with `refreshToken: null` in the body, and a `mobile` client gets both tokens in the body (security.md, Token delivery). |
| 3 | P1 | A registered but unverified User gets 403 `IDENTITY_EMAIL_NOT_VERIFIED`, and `GET /api/v1/me` still shows `roles: [BUYER]`. |
| 4 | P1 | Register as a Seller twice. Both calls return 200, `user_roles` holds one `SELLER` row (read through `IdentityDb`), and the second call's tokens work. |
| 5 | P1 | Register as a Seller, then refresh with the Refresh token from before: 401, and refreshing with the new Refresh token still returns 200, so the Session wasn't revoked. |
| 6 | P1 | Sign in on two devices and register as a Seller on the first. Refreshing on the second returns an access token whose roles include `SELLER`. |
| 7, 8, 12 | P1 | As a new Seller, `GET /api/v1/seller/shop` returns 404 `SHOP_NOT_FOUND`. `POST` with a name, a description and an address line returns 201 with `id`, `slug`, `status: ACTIVE`, `logo: null` and `banner: null`. The next `GET` returns the same body. |
| 9, 10 | P1 | A second `POST` by the same Seller returns 409 `SHOP_ALREADY_EXISTS`. Another Seller's `POST` with the first name in a different case returns 409 `SHOP_NAME_TAKEN`. |
| 11 | P1 | Each invalid field returns 400 `VALIDATION_FAILED` on `POST` and on `PUT`, and nothing is stored. |
| 13 | P1 | A verified User without `SELLER` gets 403 on `GET`, `POST` and `PUT /api/v1/seller/shop`. |
| 14, 15 | P1 | "Cửa Hàng Đồ Gỗ" gets slug `cua-hang-do-go`. "Ca Phe" then "Cà Phê", by two Sellers, get `ca-phe` and `ca-phe-2`. Unit test of the slug function on diacritics, `đ`, punctuation, repeated separators, length and a name with no letters. |
| 16–18 | P1 | `PUT /api/v1/seller/shop` with new values returns 200, and the next `GET` shows them with the slug unchanged. Renaming to another Shop's name returns 409 `SHOP_NAME_TAKEN` and leaves the profile unchanged. |
| 19–21 | P1 | Upload and Confirm two JPEGs through `media`, then `PUT` with them as `logoImageId` and `bannerImageId`: 200, and `logo.urls` equals `ImageUrls.of(id)`. A `PUT` with `null` clears each one. Another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, and the profile is unchanged. |
| 22–25 | P2 | `POST /api/v1/seller/shop/deactivate` returns 200 with `status: INACTIVE`. Calling it again returns 200 unchanged. A profile `PUT` while inactive returns 200. `POST /api/v1/seller/shop/reactivate` returns 200 with `status: ACTIVE`, and again 200 when repeated. |
| 26, 27 | P2 | Create three Shops (one deactivated) and `GET /api/v1/admin/shops` as an Admin: newest first, with `page` metadata. `?name=` matches part of the name in any case, and `?status=INACTIVE` returns only the deactivated Shop. `size=101` returns 400, and an unknown sort returns 400. |
| 28, 29 | P2 | `GET /api/v1/admin/shops/{id}` returns the full profile, `status` and `ownerId`. A random UUID returns 404 `SHOP_NOT_FOUND`. |
| 30 | P2 | A Seller and a Buyer each get 403 on both admin Shop endpoints. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every endpoint needs an access token. `/api/v1/me/seller-registration` needs any signed-in User, `/api/v1/seller/shop/**` needs `SELLER`, and `/api/v1/admin/shops/**` needs `ADMIN`. | `SecuredEndpointsIT` (401), and the story 13 and 30 tests (403). |
| Security | The Seller's Shop is always resolved from the caller. No seller endpoint takes a Shop ID, so there is nothing to probe and no ownership 404 test is needed (security.md#planned, "Seller shop ID"). | Review. |
| Security | A refused logo or banner returns one code, `MEDIA_IMAGE_NOT_USABLE`, whether the Image is unknown, another User's or `PENDING`. | Story 21 test. |
| Security | Seller registration needs Email verification (security.md). | Story 3 test. |
| Security | Removing User suspension removes security.md's accepted risk (a suspended User's access token lasting up to 15 minutes), since there is no suspended User any more. No other check is weakened: only tests of suspended behaviour are deleted (testing.md#test-integrity), each named in ticket 01. | Review of ticket 01's diff. |
| Security | Seller registration deletes the Session's unused Refresh tokens instead of marking them used, so an old token returns 401 without triggering Reuse detection. Tokens of other Sessions are untouched. | Story 5 and 6 tests. |
| Limits | Name: trimmed, 1–100 characters. Description: trimmed, at most 2000 characters, optional, and blank is stored as null. Address line: trimmed, 12–255 characters. Slug: at most 100 characters before its suffix. The admin list `size` defaults to 20, with a maximum of 100. | API tests on each boundary, and a unit test of the slug function. |
| Timing | none | |
| Concurrency | Seller registration inserts the role with `ON CONFLICT DO NOTHING`. Two concurrent registrations both return 200 and leave one `SELLER` row. | Race test `SellerRegistrationRaceIT` (story 4). |
| Concurrency | One Shop per Seller is decided by the unique `shops.owner_id`, never by an earlier read. N concurrent creates by one Seller give one 201 and N−1 × 409 `SHOP_ALREADY_EXISTS`. | Race test `ShopCreateRaceIT` (story 9). |
| Concurrency | Name uniqueness is decided by the unique index on `lower(name)`. Concurrent creates or renames to one name by different Sellers give exactly one success, and the rest get 409 `SHOP_NAME_TAKEN`. | Race test `ShopNameRaceIT` (stories 10 and 18). |
| Concurrency | Slug uniqueness is decided by the unique `slug` index. On a slug conflict the create retries once with the next free suffix, and on a second conflict it returns 409 `SHOP_NAME_TAKEN`. Two concurrent creates whose names fold to the same slug both succeed, with different slugs. | Race test `ShopSlugRaceIT` (story 15). |
| Concurrency | Profile and status writes are last-write-wins. They don't check `version` and never return 409 `CONCURRENT_MODIFICATION`. | none (stated so no `If-Match` is added by accident) |
| Performance | `GET /api/v1/seller/shop`, the admin detail and the admin list each run a constant number of queries, whatever the page size. | `QueryCounter` tests (tickets 03 and 05). |
| Retention | Replacing or removing a logo or banner never deletes its Image. No history of profile or status changes is kept (ADR-0009). | `ShopProfileIT`. |
| Observability | Seller registration logs the User ID at INFO. Creating a Shop, and changing its status, log the Shop ID and the owner's User ID at INFO. Tokens are never logged. The address line is a public business address, so it isn't masked, but it is not logged either. | Review. |

## Implementation Decisions

### Removing User suspension (ticket 01)
- Removed from `identity`:
  - the suspension endpoints and their request body
  - Account status and the suspension time and reason on the User
  - the `status` filter and the suspension fields of the admin user list and detail
  - `UserSuspendedEvent` and `UserReinstatedEvent`
  - the codes `IDENTITY_ACCOUNT_SUSPENDED`, `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE`
  - every suspended branch in sign-in, refresh, Session queries, Google sign-in, Password reset, change password and Email change
- No other module reads the events (checked: `notification` doesn't listen to them).
- The migration that added Account status is deleted rather than reversed by a new one. Nothing is deployed, and the user's standing decision allows editing migrations in place. Removing the four error codes was approved by the user in this grilling (the draft ADR on renaming error codes).
- Documents changed in the same commit:
  - CONTEXT.md: Suspension, Reinstatement and Account status are removed. **Shop suspension** stays as a planned term.
  - security.md: the accepted-risk line.
  - persistence.md#deletion: the user's business status.
  - ADR-0034 gets a "Superseded by" line pointing to a new ADR, "User suspension removed until the admin features", which records the Q6 and Q10 decision.
  - `.scratch/admin-user-management/spec.md` gets a dated "superseded in part" note, since it is a frozen record.
  - the committed OpenAPI spec.

### Modules and edges
- **`identity`** owns seller registration (ADR-0011, security.md). Its `web.buyer` package serves `POST /api/v1/me/seller-registration`. A service, in one transaction:
  1. Requires `email_verified_at` to be set, or throws `IDENTITY_EMAIL_NOT_VERIFIED`.
  2. Inserts the `SELLER` row into `user_roles` with `ON CONFLICT DO NOTHING`.
  3. Asks `SessionService` to reissue the tokens of the caller's Session (`CurrentUserApi.sessionId()`).
- **`SessionService` gains `reissue(UserId, SessionId)`**. It checks that the Session belongs to the User, isn't revoked and hasn't expired. If it fails that check, it throws the same 401 a refresh of a revoked Session gets. Otherwise it deletes the Session's refresh tokens that haven't been used, reloads the roles, and returns `IssuedTokens` through the existing private `issue`. It doesn't slide the Session's expiry: that stays a refresh concern.
- The response is the existing `TokenResponse`, delivered exactly as login and refresh deliver it (security.md, Token delivery). The `X-Client-Type` header decides it: a browser client gets the Refresh token in the `HttpOnly` refresh cookie, scoped to `/api/v1/auth/refresh`, with `refreshToken: null` in the body. A mobile client gets both tokens in the body. Without the cookie, a browser would keep the deleted token and be signed out at its next refresh.
- No event is published. Nothing listens for one.
- **`shop`** is a new module. It owns the Shop, the slug, the Seller's endpoints in `web.seller` and the admin endpoints in `web.admin`.
  - It reads the caller through `identity::api` (`CurrentUserApi`) and uses `identity::id` (`UserId`) for the owner.
  - It checks Images through `media` (`MediaApi.requireUsable(Set.of(logo, banner) without nulls, caller)`) in the same transaction as the write. It lets `MEDIA_IMAGE_NOT_USABLE` through unchanged.
  - It builds `logo` and `banner` with `shared`'s `ImageUrls` and `ImageResponse`.
- **New edge `shop → identity`** (`identity::api`, `identity::id`), declared in ticket 03 (ADR-0037).
  - `shop/package-info.java` allows `shared`, `media` and those two interfaces. There is no cycle: `identity` and `media` don't depend on `shop`.
  - architecture.md's `shop` row and the edge list in the identity ADR are changed in the same commit.
- **No public types yet.** `ShopApi` arrives with `catalog-and-stock` and the Shop events with `storefront-browse`, each with its first caller. `ShopId` stays internal to `shop` until then.

### Shop rules
- **Create:** trim and validate, then compute the slug and insert the row with `status = ACTIVE`, all in one transaction.
  - A unique violation on `owner_id` means `SHOP_ALREADY_EXISTS`, and on `lower(name)` it means `SHOP_NAME_TAKEN`.
  - On `slug`, retry the whole transaction once with the next suffix, and if that also fails, return `SHOP_NAME_TAKEN`.
  - The constraint name decides which error code is returned. Postgres names only the first index it checks, so after a name or slug violation one read of `owner_id` tells an owner who already has a Shop `SHOP_ALREADY_EXISTS`. The read only picks the code: uniqueness is still decided by `uk_shops_owner_id`.
- **Slug:**
  1. Lower-case the name, decompose it (NFD) and drop the combining marks. Map `đ` to `d`.
  2. Replace each run of characters other than `[a-z0-9]` with one `-`, and trim `-` from both ends.
  3. Cut it to 100 characters at a `-` boundary where possible. If nothing is left, use `shop`.
  4. If the slug is taken, append the lowest free suffix: `-2`, `-3` and so on, found with one `LIKE` query on the base.

  The slug is set once and never changed.
- **Edit** (`PUT`, full replace): `name`, `description`, `addressLine`, `logoImageId` and `bannerImageId`. Omitted and `null` both clear the optional fields. A rename can hit `SHOP_NAME_TAKEN`.
- **Shop deactivation** is a state transition, so it is two `POST` actions (api.md, URL space): `deactivate` sets `INACTIVE` and `reactivate` sets `ACTIVE`. Each returns 200 with the Shop, so the client sees the result. Each sets the value without a guard, because both are allowed from either state, and repeating one changes nothing.
  - `SUSPENDED` is not a value of the column yet. The planned Shop suspension adds it with its own transitions, and a Seller won't be able to lift it (CONTEXT.md: **Shop deactivation** vs **Shop suspension**).
- Buyer visibility (an active Shop with at least one active Product) is decided by `storefront`, not here.

### Schema
A new migration folder for `shop` in the one Flyway history (the draft one-schema ADR). Table `shops`:
- `id uuid` PK (UUIDv7)
- `owner_id uuid NOT NULL`, with the unique constraint `uk_shops_owner_id` and the foreign key `fk_shops_owner_id` to `users`, already indexed by the unique constraint
- `name varchar(100) NOT NULL`, with the unique index `uk_shops_lower_name` on `lower(name)`
- `slug varchar(110) NOT NULL`, with the unique constraint `uk_shops_slug`
- `description varchar(2000) NULL`
- `address_line varchar(255) NOT NULL`
- `logo_image_id uuid NULL` and `banner_image_id uuid NULL`, with no foreign key, for the same reason as `users.avatar_image_id`
- `status varchar(20) NOT NULL`, with `CHECK (status IN ('ACTIVE','INACTIVE'))`
- the aggregate-root auditing columns and `version` (persistence.md)

There is no `shop_members` table. One Shop per Seller is the unique `owner_id`, recorded in a new ADR, "One Shop per Seller without a members table", which changes security.md's "Shop membership" line. `shops` is added to persistence.md's table ownership map and `TableOwnershipTest`.

### API contract

| Method and path | Module | Body | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/me/seller-registration` | identity | — | 200 `TokenResponse`, refresh cookie for a browser | 401, 403 `IDENTITY_EMAIL_NOT_VERIFIED` |
| `POST /api/v1/seller/shop` | shop | `{ name, description?, addressLine, logoImageId?, bannerImageId? }` | 201 Shop (no `Location`) | 400 `VALIDATION_FAILED`, 409 `SHOP_ALREADY_EXISTS`, 409 `SHOP_NAME_TAKEN`, 422 `MEDIA_IMAGE_NOT_USABLE` |
| `GET /api/v1/seller/shop` | shop | — | 200 Shop | 404 `SHOP_NOT_FOUND` |
| `PUT /api/v1/seller/shop` | shop | same as `POST` (full replace) | 200 Shop | 400, 404 `SHOP_NOT_FOUND`, 409 `SHOP_NAME_TAKEN`, 422 `MEDIA_IMAGE_NOT_USABLE` |
| `POST /api/v1/seller/shop/deactivate` | shop | — | 200 Shop | 404 `SHOP_NOT_FOUND` |
| `POST /api/v1/seller/shop/reactivate` | shop | — | 200 Shop | 404 `SHOP_NOT_FOUND` |
| `GET /api/v1/admin/shops` | shop | `?page&size&sort&name&status` | 200 page of admin list items | 400 `VALIDATION_FAILED` |
| `GET /api/v1/admin/shops/{id}` | shop | — | 200 admin Shop detail | 404 `SHOP_NOT_FOUND` |

- **Shop** (seller view): `{ id, name, slug, description, addressLine, logo, banner, status, createdAt }`. `logo` and `banner` are `ImageResponse` or null.
- **Admin Shop detail:** the Shop view plus `ownerId`. It doesn't include the owner's email, so `shop` needs no lookup in `identity`.
- **Admin list item:** `{ id, name, slug, status, ownerId, createdAt }`, offset pagination (api.md). The sort whitelist is `createdAt` only, as `createdAt,asc` or `createdAt,desc` (the default); any other `sort`, including one without a direction, is 400 `VALIDATION_FAILED`. `name` is a case-insensitive part match of 1 to 100 characters after trimming, and `status` is exact: `ACTIVE` or `INACTIVE`, anything else is 400 `VALIDATION_FAILED`.
- **`ShopErrorCode`** (new): `SHOP_NOT_FOUND` (404), `SHOP_ALREADY_EXISTS` (409), `SHOP_NAME_TAKEN` (409). No `IdentityErrorCode` value is added.
- There is no idempotency key. Registration is idempotent by rule. A repeated create returns 409, and the edits are full replaces.
- OD-04 is resolved by this spec: its decision moves into security.md and becomes a resolved line in open-decisions.md.
- The committed OpenAPI spec is regenerated in each ticket that changes the API.

### Configuration
None. There are no new properties and no rate limits (OD-05 doesn't cover these endpoints).

## Testing Decisions

### What a good test is here
A test checks what a client can see: the status code and the Problem Details `code`, the token response and whether its tokens work, the Shop bodies, and the admin pages. A test gets a Seller by registering, verifying and calling seller registration over HTTP, and gets Images by uploading and Confirming them through `media`'s endpoints. `IdentityDb` (and a matching `ShopDb` helper if needed) reads only state a client can't see, such as the count of `SELLER` rows.

### Seams
1. **The HTTP API in the full app (main seam).** `@IntegrationTest` with MockMvc, the shared Postgres container, the MinIO Testcontainer and the recording `MailSender`, to read the verification code. It covers every story except the slug details.
2. **A unit test of the slug function.** It's pure logic with many edge cases, so it gets a fast `*Test` (story 14).
3. **Architecture tests.** `ModularityTest` for the new module and its declared edges, and `TableOwnershipTest` for `shops`.

No Modulith `Scenario` test is needed: this feature publishes no event and listens to none.

### Prior art
- `MeIT` and `SessionsIT` for `/me` calls in `identity`, and the refresh and Reuse detection ITs for the token checks in stories 5 and 6.
- `AuthSupport` and `RecordingMailSender` or `CapturedMail` for a verified User. A `SellerSupport` helper (register, verify, become a Seller, create a Shop) is added to `testsupport` in ticket 02 and grown in ticket 03.
- `ConfirmedImages` and the Avatar IT for logo and banner Images and the 422 cases.
- `AdminUserListIT` and `AdminUserDetailIT` for the admin page, the `size` limit, the sort whitelist and `QueryCounter`.
- `RaceSupport.raceAll` and the existing race ITs for the four race tests.

## Out of Scope

| What | Where it goes |
|---|---|
| Admin Shop suspension and reinstatement, and the `SUSPENDED` status | Planned admin feature, not scheduled (Q6, Q17). |
| Bringing User suspension and reinstatement back | Planned with the admin features (Q10). This feature only removes them (ticket 01). |
| `ShopApi` (the caller's Shop for `catalog`, `order`, `cart`, `promotion`) | `catalog-and-stock`, its first caller. |
| Shop events, and the public shop page by slug | `storefront-browse`. |
| Buyer visibility of a Shop (active, with an active Product) | `storefront-browse`. |
| A contact phone on the Shop | Rejected by the user (Q3). |
| A slug the Seller chooses, or one that follows renames | Rejected: a slug generated once keeps links stable (Q4). |
| Shop members other than the owner, and the `shop_members` table | Rejected: one owner and no invitations, so the unique `owner_id` is enough (Q13). |
| A draft Shop state, or the Seller closing a Shop for good | Rejected: a Shop is `ACTIVE` once created, and Shop deactivation covers pausing (Q2, Q17). |
| Structured addresses (province, ward) | Rejected, for the same reason as Addresses: the shipping fee is flat and there are no carriers. |
| Separate logo and banner endpoints | Rejected: they are fields of the profile `PUT` (Q3). |
| The owner's email in the admin detail | Rejected: an Admin opens `/admin/users/{ownerId}` (Q14). |
| Revoking `SELLER` | Not designed. No story needs it. |
| A seller registration event | Rejected: nothing listens for one (Q1). |

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Ticket 04 mixes P1 (16–21) and P2 (22–25) stories at the user's request: its P1 stories are built and tested first. Each ticket carries its Requirements → tests table and its Contended writes line (specs.md#tickets).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-remove-user-suspension.md) | Remove User suspension and reinstatement | none | 31–33 | none (removes the suspension guards) |
| [02](issues/02-seller-registration.md) | Seller registration | 01 | 1–6 | role insert (`SellerRegistrationRaceIT`) |
| [03](issues/03-create-and-read-my-shop.md) | Create and read my Shop (`shop` is born) | 02 | 7–15 | one Shop per Seller, name, slug (`ShopCreateRaceIT`, `ShopNameRaceIT`, `ShopSlugRaceIT`) |
| [04](issues/04-edit-shop-profile-and-deactivation.md) | Edit the Shop profile, logo, banner and status | 03 | 16–25 | rename to a taken name (`ShopNameRaceIT`, extended) |
| [05](issues/05-admin-shop-list-and-detail.md) | Admin Shop list and detail | 03 | 26–30 | none (read-only) |

04 and 05 both depend only on 03, but they edit the same Shop entity, response and controller, so they run one after the other: 04, then 05.

## Further Notes

- **Open from the ticket review (2026-12-14), deferred by the user:**
  - **F-03:** two concurrent seller registrations on one Session can leave one client holding a Refresh token the other call already deleted. It's still to decide whether to accept and state this (one registration at a time, like refresh) or to lock the Session row in `reissue`.
  - **F-05:** the slug retry needs a fresh transaction, because PostgreSQL aborts the one that hit the unique violation. The transaction boundary of the create (for example a non-transactional entry point, as in `GoogleSignInService`) is still to be fixed in ticket 03.

- Q9 (what a User Suspension does to their Shop) no longer applies, because User suspension is removed. It comes back with the planned admin features.
- `cart`'s planned "flags items from inactive shops" now means `INACTIVE`, and `SUSPENDED` once that exists. Each consumer of `ShopApi` treats any status other than `ACTIVE` as "not selling".
- The roadmap's step 6 scope ("admin suspend and reinstate") is narrowed by this spec. A note to that effect is added to the roadmap's superseded list.
