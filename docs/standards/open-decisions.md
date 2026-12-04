# Open decisions

Engineering decisions not made yet. Before implementing anything that depends on an open item, stop and ask the user ([ADR-0036](../adr/0036-documentation-governance.md)).

- Each item has a stable ID, `OD-NN`, which is never reused.
- When an item is decided, the decision goes into the standard or ADR that owns the topic, and the item here becomes one line pointing there.
- Business rules are not listed here. They are open questions in their feature's spec under `.scratch/<feature>/`.

## Open

- **OD-04 · Seller registration endpoint.** Its path and request body, and whether it is idempotent when the user is already a `SELLER`. Decided with the `shop` spec, because the shape depends on whether the Shop is created in the same call.
- **OD-05 · Rate limit values.** The Bucket4j limits for review creation and checkout, and the Caddy per-IP limits. Decided with those features. (The auth values are in [security.md](security.md#abuse-protection).)
- **OD-07 · CORS allowlist.** The production frontend origin(s). Decided once the frontend domain is known.

## Resolved

- **OD-01 · User table name** → `identity.users` ([persistence.md](persistence.md#tables-and-columns), [ADR-0035](../adr/0035-plural-table-names.md)).
- **OD-02 · Problem `type` URI and error code catalog** → [ADR-0019](../adr/0019-error-code-is-the-problem-identity.md).
- **OD-03 · Path of the committed OpenAPI spec** → [ADR-0020](../adr/0020-committed-openapi-spec-and-drift-test.md).
- **OD-06 · Public image delivery** → [ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md).
- **OD-08 · Production email provider** → Amazon SES over SMTP ([delivery.md](delivery.md#planned)).
- **OD-09 · Role changes and live access tokens** → the seller registration response returns new tokens ([security.md](security.md#planned)).
- **OD-10 · Demo seeder profile** → a separate `demo` profile ([delivery.md](delivery.md#planned), [ADR-0015](../adr/0015-demo-seeder-module.md)).
- **OD-11** → resolved before this repository's history began. No record.
- **OD-12 · Business rules** → not an engineering decision. Each is an open question for its feature's spec: voucher scopes, platform or shop (`promotion`); the order status state machine (`order`); the review eligibility window (`review`); the recommendation algorithm (`recommendation`); the shop status lifecycle now that seller registration needs no approval (`shop`).
