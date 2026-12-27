# Decide the fate of accounts, auth and profile features

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 1–3 (accounts and authentication, profile and addresses, roles and permissions) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: forgot or reset password, verifying email and phone, Facebook login, admin user management and account status. Settled already: ADR-0006 (JWT with rotating refresh tokens).

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 1–3, plus the implied rows in scope, has a disposition. Rows marked *(standards)* were already settled by `docs/standards/security.md` or an ADR, and are recorded here, not decided here. Business rules are left to the feature spec.

### 1. Accounts and authentication

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Register | Redesigned | Public. Email and password, no username. Grants `BUYER`, signs the user in, and sends a verification email through an event. `cart` creates the cart lazily on first use, so `user` doesn't depend on `cart`. |
| Login | Redesigned | Public. Email and password *(standards)*, with progressive lockout *(standards)*. |
| Google sign-in (OIDC) | Retained | Public. Unverified Google emails are rejected (closes FIX-03). A verified Google email counts as a verified email here. Linking to an existing account with the same email is left to the spec. |
| Access and refresh tokens | Redesigned *(standards)* | Access JWT in the response body, refresh cookie `SameSite=Strict` scoped to `/api/v1/auth/refresh`, rotating token families (ADR-0006). |
| Logout | Retained | Any user. Revokes the current refresh-token family only. |
| List sessions; log out one or others | Retained | Buyer, seller and admin: a "my sessions" list under `/api/v1/me/**`, with one entry per refresh-token family. |
| Change password | Redesigned | Any user. Revokes every refresh-token family except the caller's current one. |
| CSRF token | Removed | Not needed: the API uses bearer access tokens, and the only cookie is `SameSite=Strict` and path-scoped. CSRF protection is turned off for the API. |
| Session cleanup job | Retained | System, in `user`. |
| Account status enum | See admin user management below | |

### 2. Profile and addresses

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| View and update own profile | Redesigned | Any user. Username is gone (this also closes FIX-04). The other fields (display name, phone, gender, date of birth, avatar) stay. *Amended 2026-12-01 by [profile-and-avatar](../../profile-and-avatar/spec.md): phone, gender and date of birth are dropped, and an Email change switches only once the new address is proven, so it never resets verification.* |
| Public user profile | Removed | Nothing needs it. Reviews keep the reviewer's display data inside `review`. |
| Addresses (CRUD) | Retained | Buyer. The rules for the default address are left to the spec. |

### 3. Roles and permissions

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Roles `USER`, `ADMIN` | Redesigned *(standards)* | `BUYER`, `SELLER`, `ADMIN`. Seller registration is self-service (ADR-0011). |
| 13 fine-grained permissions | Removed | `@PreAuthorize` checks roles only, plus ownership scoping. `user` keeps no `permissions` or `role_permissions` tables, which closes the condition left open in ticket 05. |

### Implied but not built

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Forgot or reset password | Added *(standards)* | Public. The token is single-use, valid for 30 minutes, and stored hashed. |
| Verifying email | Added *(standards)* | Any user. Required before checkout. The token is valid for 5 minutes. |
| Verifying phone, SMS | Removed | No SMS provider, and the phone isn't an identity. |
| Facebook login | Removed | ADR-0006 names Google only. |
| Admin user management and account status | Added | Admin. List and search users and change an account's status. Suspending an account revokes its refresh tokens. The status values are left to the spec. |

### Follow-on edits made

- `docs/standards/security.md`: the line about logout and password change now says which token families each one revokes. This clarifies the original decision and doesn't reverse it.
- `CONTEXT.md`: added **Session** and **Account status**.

## Comments

Grilling log (2026-11-29). In round 1 (9 questions) the user accepted every recommendation.
