# Backend rebuild roadmap

Status: approved by the user (2026-11-29)
Map: [Backend rebuild](map.md)

> **Superseded in part (2026-12-05).** This roadmap is a frozen record, so its text below is left as written. Later decisions changed three things in it:
> - SonarQube Cloud is dropped ([ADR-0038](../../docs/adr/0038-quality-gate-stack.md)): §3 (the public repository for SonarQube) and step 5 of §5 no longer apply to the quality gate.
> - MapStruct is dropped ([ADR-0039](../../docs/adr/0039-dto-mapping-by-record-factories.md)): the MapStruct spike in §3 is not needed.
> - Open items are now tracked as `OD-NN` in [open-decisions.md](../../docs/standards/open-decisions.md). Step 6, `seller-shop`, still has to settle OD-04 (the seller registration endpoint). The other open item it lists, OD-09 (role changes and live tokens), is resolved.
> - (2026-12-14) Admin features are planned for later, not built now ([seller-shop spec](../seller-shop/spec.md)). Step 6 drops admin shop suspend and reinstate, keeping only the read-only admin shop list and detail. User suspension and reinstatement (step 3) are removed. The Shop status is `ACTIVE`/`INACTIVE`, set by the Seller, and `SUSPENDED` is kept back for the planned admin feature.

This roadmap takes the marketplace backend from the frozen legacy code to a greenfield rebuild on the approved stack and standards. It is the hand-off point for feature work. Each feature below is planned with grill-with-docs in its own `.scratch/<feature>/`, one step ahead of building it.

The roadmap is an index. Each decision lives in its ticket or ADR, and this file gives the gist and links to it. Where this file and a ticket disagree, the ticket wins. The standards in `docs/standards/` and `docs/adr/` are the source of truth for every convention.

## 1. Where we start

Ticket: [Inventory the legacy features](issues/01-inventory-legacy-features.md). Full list: [legacy inventory](assets/legacy-inventory.md).

- The legacy API is **buyer-only**: 51 endpoints across 18 areas, with no seller or admin endpoints. Every endpoint except auth needs a login.
- Payment is simulated, the shipping fee is a fixed 10,000, reservations are never released, and orders never move past `PENDING`.
- Legacy is a reference for **business behaviour only**. It is frozen on `legacy/reference` / tag `legacy-snapshot`, and is never a source of architecture or structure ([Decide where the rebuild lives in this repo](issues/04-decide-rebuild-placement.md)).
- The rebuild is greenfield: an empty database plus the demo seeder. No legacy data is carried over.

## 2. What the rebuild keeps, changes, drops and adds

Each disposition ticket has a full row-by-row table. These are the headline changes.

| Area | Ticket | Headline |
|---|---|---|
| Accounts, auth, profile, roles | [Decide the fate of accounts, auth and profile features](issues/07-dispose-accounts-and-identity.md) | Email-only login with verification, reset and lockout. Roles `BUYER`/`SELLER`/`ADMIN`, with no fine-grained permissions. Sessions list, addresses and Google sign-in (verified email only) retained. **Added:** admin user management and account status. **Removed:** username, CSRF endpoint, public profile, phone verification, Facebook login. |
| Shops, catalog, inventory | [Decide the fate of shop, catalog and inventory features](issues/08-dispose-shops-and-catalog.md) | Buyer reads become public through `storefront`. **Added:** seller shop creation and profile, seller product, variant and stock management, categories, keyword search, admin shop suspend and reinstate (no approval). **Removed:** autocomplete, variant weight. |
| Cart, vouchers | [Decide the fate of cart and voucher features](issues/09-dispose-cart-and-vouchers.md) | Cart under `/api/v1/me/cart`. Ineligible vouchers return 422. Platform allocation becomes the **voucher wallet** (global vouchers plus claimed code-only ones). **Added:** buy now, admin platform and seller shop voucher management. |
| Checkout, orders, payment, shipping | [Decide the fate of checkout, order, payment and shipping features](issues/10-dispose-checkout-orders-payment-shipping.md) | One checkout endpoint for cart or buy now. One Payment per Checkout with a line per Order. **Added:** seller confirm and ship, auto-completion, buyer and seller cancel, read-only admin orders, MoMo (partial refunds, retry until expiry). **Removed:** shipments, carriers and tracking, replaced by a free-text tracking number. The shipping fee becomes flat and configurable. |
| Reviews, wishlist, follows, discovery | [Decide the fate of review, wishlist, follow and discovery features](issues/11-dispose-engagement-and-discovery.md) | Reviews retained, with full-replace edits, public reads, my and pending reviews, and admin hiding. The wishlist sorts by added time only. Follows retained. **Added:** recommendations, the followed-shops feed, transactional emails. |
| Media, cross-cutting, seed data | [Decide the fate of media and cross-cutting platform behaviour](issues/12-dispose-media-and-platform-behaviour.md) | Any signed-in user uploads. The download endpoint is removed, and responses embed URLs. Idempotency only on checkout, payment and review creation. Synthetic demo data plus a local-only loader for the crawled performance dataset. The Category tree ships as a Flyway migration. **Removed:** terms and privacy pages. |

## 3. Project-wide engineering decisions

### Settled before bootstrap

| Decision | Where |
|---|---|
| The approved stack works together (Boot 4.2 + Modulith 2.2). FindSecBugs, MapStruct and PIT need spikes. | [Verify the approved stack works together](issues/03-verify-stack-compatibility.md) |
| Replace in place on `main`. Legacy is frozen in a private repository. | [Decide where the rebuild lives in this repo](issues/04-decide-rebuild-placement.md) |
| `type` is always `about:blank`. The per-module `code` enum is the error identity. | [Decide the error code catalog and Problem Details type scheme](issues/13-decide-error-code-catalog-and-type-scheme.md), ADR-0019 |
| One committed spec at `docs/api/openapi.yaml`, guarded by `OpenApiDriftIT`. | [Decide where the committed OpenAPI spec lives](issues/14-decide-openapi-spec-location.md), ADR-0020 |
| The repository goes public for SonarQube Cloud, with legacy refs kept private. | [Decide whether the repository goes public for SonarQube Cloud](issues/15-decide-public-repo-for-sonarqube.md), ADR-0021 |

### Still open, and who settles each

Classified in [Classify the open engineering decisions](issues/02-classify-open-engineering-decisions.md). Owners are assigned in [Define the feature-level planning boundaries](issues/18-define-feature-planning-boundaries.md).

| `open-decisions.md` item | Settled by |
|---|---|
| 1. User table name | `accounts-and-auth` |
| 4 + 9. Seller registration endpoint, and role changes reaching live tokens | `seller-shop` |
| 5. Rate limit values | Bucket4j: `accounts-and-auth`, `order-lifecycle` (checkout), `reviews`. Caddy: `production-deploy` |
| 6. Public image delivery | `media-upload` (the URL must be derivable from the image ID; no signed URLs) |
| 7. CORS allowlist | `production-deploy` |
| 8. Production email provider | `production-deploy` (until then, templating stays in the app and sending goes through SMTP or a port) |
| 10. Demo seeder profile | `demo-seeder` |
| 12. Business rules: voucher scopes, order state machine, review eligibility, recommendation algorithm, shop status lifecycle | `vouchers`, `order-lifecycle`, `reviews`, `recommendations-and-feed`, `seller-shop` |

## 4. Modules and dependencies

The canonical module table, with what each module owns and may depend on, is in [`docs/standards/architecture.md`](../../docs/standards/architecture.md#modules). It was re-checked against the retained feature set in [Re-check the module table against the retained feature set](issues/16-recheck-module-table.md): every feature has one owner and the graph is acyclic.

- **Modules:** `shared`, `platform`, `user`, `media`, `shop`, `catalog`, `inventory`, `promotion`, `cart`, `order`, `payment`, `review`, `engagement`, `recommendation`, `notification`, `storefront`, `demo`.
- **Events-only modules:** `storefront` (buyer browse read model), `recommendation` and `notification`.
- **Where each capability lives:** placed in [Place the capabilities the module table doesn't cover](issues/05-place-unhomed-capabilities.md). The shipping fee is in `order`, auth is in `user`, and the new modules are `platform`, `storefront` and `demo`.
- **ADRs added by this effort:**
  - [0013](../../docs/adr/0013-platform-module-for-cross-cutting-infrastructure.md): the `platform` module
  - [0014](../../docs/adr/0014-storefront-read-model.md): the `storefront` read model
  - [0015](../../docs/adr/0015-demo-seeder-module.md): the `demo` seeder
  - [0016](../../docs/adr/0016-catalog-calls-inventory-for-seller-stock.md): `catalog → inventory`
  - [0017](../../docs/adr/0017-order-calls-shop-for-seller-orders.md): `order → shop`
  - [0018](../../docs/adr/0018-reference-data-in-flyway-migrations.md): reference data in Flyway
  - [0019](../../docs/adr/0019-error-code-is-the-problem-identity.md): the error code is the identity
  - [0020](../../docs/adr/0020-committed-openapi-spec-and-drift-test.md): the committed OpenAPI spec and drift test
  - [0021](../../docs/adr/0021-public-repository-with-private-legacy-refs.md): public repository, private legacy refs
  - [0022](../../docs/adr/0022-edges-from-the-module-table-recheck.md): edges from the module table re-check

## 5. Bootstrap

Ticket: [Define the project bootstrap requirements](issues/06-define-bootstrap-requirements.md). It has the ordered steps and the "bootstrap done means" checklist.

1. Move `data-collector/` to its own private repository, and confirm `legacy/reference` holds the WIP.
2. Remove legacy from `main` and commit the source-of-truth docs.
3. Push the legacy refs to the private repository, confirm the old IP is gone, set a `noreply` email, and switch the repository to public.
4. Open three skeleton PRs: **Build and CI**, **`shared`**, and **`platform` + contract**. All eight checks run from day one.
5. Set up SonarQube Cloud and branch protection on `main`.

The skeleton holds only `shared` and `platform`. The idempotency store, Bucket4j, MinIO, Mailpit and production delivery arrive with the features below.

## 6. Implementation order and feature folders

The order is from [Decide the implementation order](issues/17-decide-implementation-order.md), and the folders and what each must settle are from [Define the feature-level planning boundaries](issues/18-define-feature-planning-boundaries.md). Each module is born with its first feature, and every step depends only on modules born earlier.

### Core buyer flow

| Step | Folder | Scope | Modules born | Must settle before building |
|---|---|---|---|---|
| 1 | `accounts-and-auth` | Register, login, refresh, logout, sessions list, lockout, Bucket4j | `user` | item 1; auth rate limits |
| 2 | `email-verification-and-reset` | Verification and password reset emails, Mailpit | `notification` | recipient directory shape; templating behind SMTP or a port |
| 3 | `admin-user-management` | List and search users, account status | | account status values |
| 4 | `media-upload` | Presigned upload, confirm, MinIO | `media` | item 6; whether an upload records its purpose |
| 5 | `profile-and-avatar` | Own profile with avatar (`user → media`) | | |
| 6 | `seller-shop` | Seller registration, shop creation and profile, admin suspend and reinstate | `shop` | items 4 and 9; shop status lifecycle |
| 7 | `catalog-and-stock` | Category tree migration; seller products, variants, options, images, stock | `catalog`, `inventory` | product draft and publish rules |
| 8 | `storefront-browse` | Public product list, product detail, shop page, category reads | `storefront` | shop visibility details |
| 9 | `cart` | Cart without vouchers | `cart` | add-item semantics; change-variant merge rules |
| 10 | `addresses` | Buyer addresses | | default address rules |
| 11–13 | `order-lifecycle` | 11: checkout with COD (adopts the idempotency store of the `idempotency-keys` feature), order-placed and new-order emails, read-only admin orders. 12: seller confirm and ship, auto-completion, shipped email. 13: buyer and seller cancel, cancelled email. | `order`, `payment` | order state machine (including MoMo's states); order history filters; auto-completion N; checkout rate limits |

### Milestones

| Milestone | Folder | Scope | Must settle |
|---|---|---|---|
| Demo seeder | `demo-seeder` | `demo` is born: synthetic data and the local-only performance dataset loader | item 10; loader speed |
| First production deploy | `production-deploy` | Dockerfile, ECR push, deploy workflow, Caddy | items 5 (Caddy), 7, 8 |

### After deploy

| Step | Folder | Scope | Modules born | Must settle before building |
|---|---|---|---|---|
| 14 | `momo-payment` | MoMo payment, partial refunds, retry until expiry, refunded email | | nothing new: it implements the designed states |
| 15 | `vouchers` | Wallet and claims, vouchers in cart and checkout, admin and seller voucher management | `promotion` | voucher scopes; the platform voucher's share on cancel |
| 16 | `reviews` | Reviews, public reads, my and pending reviews, admin hiding | `review` | review eligibility window; review rate limits |
| 17 | `wishlist-and-follows` | Wishlist and followed shops. Moved up to run right after step 9 `cart` (user decision, 2026-12-23) | `engagement` | |
| 18 | `recommendations-and-feed` | Recommendations and the followed-shops feed | `recommendation` | recommendation algorithm |
| 19 | `google-sign-in`, then `buy-now`, then `keyword-search` | One folder each | | Google: linking to an existing account with the same email |

### Deferred refactors

Not scheduled. Each one gets its own `.scratch/<folder>/` and goes through grill-with-docs when the user picks it up.

| Folder (proposed) | Intent | Noted |
|---|---|---|
| `identity-user-decoupling` | `identity` and `user` are still tightly coupled after the [identity-module](../identity-module/spec.md) refactor. Make them more independent: rethink which module owns what and shrink the contract between them. | 2026-12-14 |

## 7. How a feature is planned

From [Define the feature-level planning boundaries](issues/18-define-feature-planning-boundaries.md):

- **Timing:** a feature goes through grill-with-docs while the step before it is being built.
- **Contents:** a feature folder holds a `spec.md` and its `issues/`. Before building starts, its spec settles everything in its "must settle" column and names its own domain error codes.
- **Order lifecycle:** `order-lifecycle` designs the whole order state machine up front, including the MoMo states that `momo-payment` implements later.
- **Vouchers and cancel:** `vouchers` decides the platform voucher's share on cancel and extends cancel.
- **Admin features and order emails** ship with their module's feature, not as a batch.
- **Done** means the "Done means" list in `CLAUDE.md`.

## 8. Out of scope

- Legacy data migration and cutover.
- Frontend build, or integration with the new API.
- Business-rule detail: that belongs to each feature spec (section 6).
- Writing production code as part of this roadmap.
