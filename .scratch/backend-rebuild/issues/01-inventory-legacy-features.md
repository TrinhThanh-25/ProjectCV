# Inventory the legacy features

Type: task
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

What business behaviour does the legacy system have or imply? Produce a factual inventory, without disposition (no retain/remove judgement), grouped by area. For each feature record: audience (buyer / seller / admin / public), what it does, the business rules visible in code (validations, limits, state transitions), and the evidence path.

Sources:
- legacy `src/main/java/com/example/demo/**` (about 380 files, 20 controllers) and `src/main/resources` (migrations, `rate-limits.yml`, properties)
- `TODOlist.md` and the legacy docs in `docs/` (outside `standards/`, `adr/`, `agents/`) for planned-but-unbuilt features
- `../../Frontend/pages` and components for buyer features the UI implies
- `../../Database-Design`

Also note every legacy package or behaviour that has no obvious home in the `architecture.md` module table (known so far: `shipping`, `ratelimit`, `idempotency`, `storage`).

Output: `.scratch/backend-rebuild/assets/legacy-inventory.md`, linked from the answer. Business behaviour only; do not describe legacy architecture as a model.

## Answer

Inventory: [legacy-inventory.md](../assets/legacy-inventory.md).

- **The legacy API is buyer-only.** It has 51 endpoints across 18 areas, and every endpoint except auth needs a login, including catalog browsing. No seller or admin endpoints exist.
- **Built end to end:** accounts and auth (password, Google OIDC, rotating refresh sessions), profile and addresses, cart with shop and platform vouchers, checkout split into per-shop orders, order history with tabs, receipt confirmation, reviews, wishlist, followed shops, two-step S3 image upload, rate limiting, and idempotency keys on six writes.
- **Simulated or partial:**
  - Payment always succeeds and there is no MoMo integration.
  - The shipping fee is a fixed 10,000 per shop.
  - Reserved stock is never released, because no cancel or expiry exists.
  - Nothing moves an order past `PENDING`. Only confirm-receipt changes its status.
- **Schema only:** categories, shipments and carriers, voucher allocations (nothing grants them), and the order, product and shop states that only a seller or admin could change.
- **Implied but not built:** category browsing, search, forgot password, email and SMS, my reviews and pending reviews, recommendations and a followed-shops feed, buy now, real payment, cancel and expiry, all seller features, all admin features, and Facebook login.
- **No home in the module table:** shipping, rate limiting, the idempotency store, auth sessions and OAuth2, permissions, platform voucher allocation, cross-module statistics (sold count, ratings, follower counts) and demo seeding. The S3 client probably belongs to `media`. These feed [Place the capabilities the module table doesn't cover](05-place-unhomed-capabilities.md).
