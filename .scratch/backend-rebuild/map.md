# Backend rebuild

Label: wayfinder:map

## Destination

A user-approved backend rebuild roadmap at `.scratch/backend-rebuild/spec.md`, ready to hand feature work to grill-with-docs. It covers: the existing feature inventory; features to retain, redesign, remove or add; the unresolved project-wide engineering decisions; module responsibilities and dependencies; implementation order; feature-level planning boundaries; and project bootstrap requirements.

## Notes

- Domain: multi-vendor marketplace backend, Spring Boot 4.x / Java 25 / Spring Modulith. Repository root is `Backend/demo`.
- Source of truth: `CLAUDE.md`, `docs/standards/`, `docs/adr/`, `CONTEXT.md`. Approved decisions are not reopened unless a concrete conflict is found; a conflict is surfaced to the user, never resolved silently.
- Legacy `src/` and the legacy docs in `docs/` (frozen on branch `legacy/reference`, tag `legacy-snapshot`) (outside `standards/`, `adr/`, `agents/`) are a reference for **business behaviour only**, never for architecture or implementation structure.
- `../../Frontend` (static buyer HTML, no API layer) is a feature-inventory source only.
- The rebuild is greenfield: empty database, demo seeder, no legacy data carried over.
- Engineering open decisions: this map classifies all of them by when they are needed and resolves only those that block bootstrap or the roadmap's structure. The rest are assigned in the roadmap to the feature or milestone that settles them.
- Skills for grilling tickets: grilling + domain-modeling. Use `CONTEXT.md` terms.
- Standing preferences: ask the user one question at a time; never decide on the user's behalf; plan, don't implement production code; feature-level detail is left to grill-with-docs.

## Decisions so far

<!-- one line per closed ticket: [title](issues/NN-slug.md): gist -->

- [Verify the approved stack works together](issues/03-verify-stack-compatibility.md): no hard conflict; Boot 4.2.0 + Modulith 2.2.0 aligned; FindSecBugs, MapStruct and PIT need spikes; several bootstrap gotchas recorded.
- [Inventory the legacy features](issues/01-inventory-legacy-features.md): 18 areas, buyer-only API, no seller or admin endpoints; payment simulated, shipping fixed, no order progression or cancel; 12 behaviours with no module home. [Inventory](assets/legacy-inventory.md).
- [Classify the open engineering decisions](issues/02-classify-open-engineering-decisions.md): items 2, 3 and 11 need deciding before bootstrap and are now tickets. Items 1, 4+9, 5 (Bucket4j) and 6 belong to named features. Items 5 (Caddy), 7 and 8 wait for production deploy. Item 10 waits for a demo seeder milestone after the core buyer flow.
- [Decide where the rebuild lives in this repo](issues/04-decide-rebuild-placement.md): replace in place on `main` (single module, history kept). Legacy, including the uncommitted WIP, is frozen on `legacy/reference` / tag `legacy-snapshot`, kept in a private repository (ticket 15). `/docs/` ignore dropped; legacy docs live only on the frozen branch. Removing legacy from `main` is bootstrap step one. No `.env` was ever committed.
- [Place the capabilities the module table doesn't cover](issues/05-place-unhomed-capabilities.md): the shipping fee goes to `order` and auth goes to `user`. Three new modules: `platform` for cross-cutting infrastructure (ADR-0013), `storefront` as an event-fed buyer browse read model (ADR-0014), and `demo` as an API-only seeder (ADR-0015). The module table in `architecture.md` is amended.
- [Decide the fate of accounts, auth and profile features](issues/07-dispose-accounts-and-identity.md): login is email-only (username dropped), with verification, reset and lockout per standards. Permissions, CSRF endpoint, public profile, phone verification and Facebook login removed. Sessions list, addresses and Google (verified email only) retained. Admin user management and account status added. Logout revokes the current family; `security.md` clarified.
- [Decide the fate of shop, catalog and inventory features](issues/08-dispose-shops-and-catalog.md): buyer reads become public via `storefront`. Added: seller shop creation and profile, seller product, variant and stock management (via `catalog → inventory`, ADR-0016), categories (seeded, no admin CRUD), keyword search. Admin shop suspend only, no approval. Autocomplete and variant weight removed.
- [Decide the fate of cart and voucher features](issues/09-dispose-cart-and-vouchers.md): cart retained under `/api/v1/me/cart`. Change variant is limited to the same product and sets the quantity to 1. Ineligible vouchers return 422. Buy now added. Platform allocation becomes a voucher wallet: global vouchers for every buyer, code-only ones by claim. Admin platform and seller shop voucher management added.
- [Decide the fate of checkout, order, payment and shipping features](issues/10-dispose-checkout-orders-payment-shipping.md): one checkout endpoint for cart or buy now; one Payment per checkout with a line per Order, so COD needs no ADR change. Shipments, carriers and tracking removed in favour of a free-text tracking number; flat configurable shipping fee. Added: seller confirm and ship (new `order → shop` edge, ADR-0017), auto-completion, read-only admin orders, buyer and seller cancel, MoMo partial refunds, payment retry until expiry.
- [Decide the fate of review, wishlist, follow and discovery features](issues/11-dispose-engagement-and-discovery.md): reviews retained, with full-replace edits, public reads, my and pending reviews, and admin hiding (no seller replies). Wishlist trimmed to added-time sort. Follows retained. Added: recommendations on product detail and home, a followed-shops feed in `storefront`, and transactional emails from an events-only `notification` with its own recipient directory.
- [Decide the fate of media and cross-cutting platform behaviour](issues/12-dispose-media-and-platform-behaviour.md): any signed-in user uploads; the download endpoint is removed and responses embed URLs; confirmed images are never deleted. Idempotency is limited to checkout, payment and review creation. Cross-cutting rows are settled by standards. Synthetic demo data is the default, plus a local-only loader for the crawled 78 GB performance dataset through module APIs; the crawler moves out of the repo. The Category tree becomes a Flyway migration (ADR-0018, correcting ticket 08). Terms and privacy pages removed.
- [Decide the error code catalog and Problem Details type scheme](issues/13-decide-error-code-catalog-and-type-scheme.md): `type` is always `about:blank` and `code` is the only identity, on every error response. Codes are per-module enums (`<MODULE>_<REASON>`, cross-cutting codes unprefixed in `platform`), published as the `code` enum in the committed OpenAPI spec and checked by the drift test and a convention test. Never renamed or reused (ADR-0019).
- [Decide where the committed OpenAPI spec lives](issues/14-decide-openapi-spec-location.md): one YAML file at `docs/api/openapi.yaml` for all audiences. `OpenApiDriftIT` compares it with the live spec and rewrites it with `-Dopenapi.update=true`. Output is deterministic (sorted keys, fixed `servers`, `info.version: v1`), and the API docs are off in `prod` (ADR-0020).
- [Decide whether the repository goes public for SonarQube Cloud](issues/15-decide-public-repo-for-sonarqube.md): public, so check 4 stays. A scan found no credentials in history, so `main`'s history is published as-is, after the old server IP is confirmed gone and with a `noreply` email from now on. The legacy refs move to a private repository (correcting ticket 04's "pushed"). The switch happens in bootstrap after legacy removal (ADR-0021).
- [Re-check the module table against the retained feature set](issues/16-recheck-module-table.md): every retained feature has one owner. Edges `promotion → shop`, `cart → shop`, `engagement → inventory`, `user → media`, `review → platform` and `review → user` were added, and `engagement → user` was removed (ADR-0022). Shop visibility is a `storefront` rule, `catalog` serves the public category tree, recommendations return IDs that `storefront` renders, `order` calls `payment` for refunds, and image URLs must be derivable from the ID.
- [Define the project bootstrap requirements](issues/06-define-bootstrap-requirements.md): first move the crawler to its own private repository and remove legacy, then go public (ADR-0021 steps 2–5). Three skeleton PRs follow (Build and CI, `shared`, `platform` + contract), then SonarQube and branch protection. The skeleton has only `shared` and `platform`, and all eight checks run from day one. Idempotency store, Bucket4j, MinIO, Mailpit and production delivery are deferred. Postgres 18 and JUnit 6 were written into the standards.
- [Decide the implementation order](issues/17-decide-implementation-order.md): auth first, then verification and reset with `notification`, admin users, `media`, avatar, seller shop, catalog and stock, storefront browse, cart, addresses, COD checkout (idempotency store), ship and auto-complete, cancel. Then the demo seeder milestone, then the first production deploy. Then MoMo, vouchers, reviews, wishlist and follows, recommendations and feed, Google sign-in, buy now and search. Admin tools and order emails ship with their modules' features.
- [Define the feature-level planning boundaries](issues/18-define-feature-planning-boundaries.md): one `.scratch/<feature>/` per order step and milestone, except steps 11–13, which share `order-lifecycle`. Features are planned just in time, one step ahead of building. `order-lifecycle` designs the whole state machine, including MoMo's states, and `vouchers` decides the platform share on cancel. Every open item and business rule has one owning folder.
- [Compile the roadmap](issues/19-compile-the-roadmap.md): [spec.md](spec.md) is written from tickets 01–18 and approved by the user. Next: bootstrap, then `accounts-and-auth` through grill-with-docs.

## Not yet specified

_Nothing left. The destination is reached: [spec.md](spec.md) is approved._

## Out of scope

- Legacy data migration and cutover: the rebuild is greenfield.
- Frontend build or integration with the new API.
- Business-rule specs (voucher scopes, order state machine, review eligibility, recommendation algorithm, shop status lifecycle): resolved per feature with grill-with-docs.
- Writing production code.
