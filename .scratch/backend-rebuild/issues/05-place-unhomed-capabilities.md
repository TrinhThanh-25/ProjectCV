# Place the capabilities the module table doesn't cover

Type: grilling
Status: resolved
Blocked by: 01
Map: [Backend rebuild](../map.md)

## Question

Which module owns each capability that the standards require or the legacy system has, but the `architecture.md` module table does not place?

Known so far:
- **Shipping fee.** ADR-0003 gives each Order its own shipping fee; legacy has a `shipping` package; no module owns shipping.
- **Idempotency store.** `concurrency.md` defines the `idempotency_key` table; `shared` holds no business logic and no schema is named for it.
- **Application rate limiting.** `security.md` requires Bucket4j limits on several endpoints; no module or cross-cutting home is named.
- Anything else [Inventory the legacy features](01-inventory-legacy-features.md) reports as unhomed. Its [unhomed table](../assets/legacy-inventory.md#behaviour-with-no-home-in-the-architecturemd-module-table) adds: auth sessions and OAuth2, permissions, platform voucher allocation, cross-module statistics (sold count, ratings, follower counts), demo seeding, and the S3 client (probably `media`).

Any new module or dependency edge needs an ADR before code lands (`architecture.md`). Surface any conflict with an existing ADR rather than overriding it.

## Answer

Every unhomed capability now has an owner. Three new modules are recorded in ADRs, and the module table in `docs/standards/architecture.md` has been amended to match.

- **Shipping fee:** `order` owns it as a policy inside its own service. If [Decide the fate of checkout, order, payment and shipping features](10-dispose-checkout-orders-payment-shipping.md) keeps carriers and shipments, a `shipping` module and its ADR come in then.
- **Authentication:** `user` owns it, in schema `identity`. That covers login, refresh-token families, Google-linked identities, lockout, the session-cleanup job, and its own filter chain for `/api/v1/auth/**`.
- **New `platform` module** ([ADR-0013](../../../docs/adr/0013-platform-module-for-cross-cutting-infrastructure.md)). It depends only on `shared` and uses schema `platform`. It holds:
  - the main `SecurityFilterChain` and the `CurrentUser` implementation
  - Bucket4j rate limiting, with values read from config
  - the idempotency store
  - the global Problem Details advice and CORS
  - the ShedLock table and the Modulith event publication table

  New edges: `order → platform` and `payment → platform`.
- **New `storefront` module** ([ADR-0014](../../../docs/adr/0014-storefront-read-model.md)). It is events only. It listens to `catalog`, `shop`, `order`, `review`, `engagement` and `inventory`, and keeps projections in its own schema. It serves the buyer product list, product detail and shop page, all with stats. `inventory` publishes an availability-changed event per Variant. `catalog` and `shop` keep their seller and admin endpoints. Reviews and review statistics stay in `review`.
  - Why: `catalog` and `shop` can't listen to stat events, because that would create a module cycle. Pushing the values synchronously would break ADR-0002.
- **New `demo` module** ([ADR-0015](../../../docs/adr/0015-demo-seeder-module.md)). It writes only through other modules' `*Api` interfaces, owns no schema, and loads only under the seeder profile. The profile itself is still decided at the demo seeder milestone.
- **Default owners confirmed:**
  - the S3 client goes to `media.internal.integration`
  - platform voucher allocation goes to `promotion`
  - categories go to `catalog`
  - checkout status and expiry go to `order`
  - the public user profile goes to `user`
  - fine-grained permissions go to `user`, if [Decide the fate of accounts, auth and profile features](07-dispose-accounts-and-identity.md) keeps them

## Comments

Grilling log (2026-11-29). The user accepted every recommendation in two rounds:
- Round 1 covered the shipping fee, authentication, cross-cutting infrastructure, the demo seeder, statistics and the default owners.
- Round 2 covered what `storefront` serves, stock data in `storefront`, what else goes into `platform`, and whether to write the ADRs now.
