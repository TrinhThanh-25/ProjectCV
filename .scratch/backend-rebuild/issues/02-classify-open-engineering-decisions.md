# Classify the open engineering decisions

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each engineering item in `docs/standards/open-decisions.md` (items 1–11), when must it be decided?

- **before bootstrap** (the skeleton can't be built consistently without it)
- **before a named feature** (which one)
- **before production deploy**

Items classed "before bootstrap" or needed by the roadmap's structure graduate into their own resolution tickets on this map. The rest are recorded for the roadmap against the feature or milestone that owns them. Business rules (item 12) stay with feature specs and are not classified here.

## Answer

Each engineering item in `docs/standards/open-decisions.md` is classified by when it must be decided.

**Before bootstrap. Each becomes its own ticket on the map:**
- **Item 2, error code catalog and Problem Details `type` URI scheme.** The skeleton's global advice and API tests assert `type` and `code` from day one. Ticket: [Decide the error code catalog and Problem Details type scheme](13-decide-error-code-catalog-and-type-scheme.md).
- **Item 3, OpenAPI spec location.** The drift test (PR check 5) runs from day one. This ticket is blocked by the repo-placement ticket because of the `docs/` ignore rule. Ticket: [Decide where the committed OpenAPI spec lives](14-decide-openapi-spec-location.md).
- **Item 11, SonarQube Cloud needs a public repo.** This decides whether PR check 4 exists from day one. It is blocked by the repo-placement ticket because of the committed `.env`, the legacy logs, `certs/` and the history. Ticket: [Decide whether the repository goes public for SonarQube Cloud](15-decide-public-repo-for-sonarqube.md).

**Recorded for the roadmap, owned by a feature or milestone:**
- **Item 1, User table name:** before the accounts and auth feature, because the first `identity` migration needs it.
- **Items 4 and 9, seller registration endpoint and how role changes reach live tokens:** before the seller registration feature, decided together. Either answer to 9 fits ADR-0006.
- **Item 5, rate limit values:**
  - Each feature sets the Bucket4j values for its own endpoints: accounts and auth (login, register, password reset, refresh), reviews (review creation), checkout (checkout).
  - Caddy edge limits are set before production deploy.
  - The mechanism, with values read from config, comes from bootstrap or from [Place the capabilities the module table doesn't cover](05-place-unhomed-capabilities.md).
- **Item 6, public image delivery:** before the media and image upload feature, and in any case before any feature returns image URLs.
- **Item 7, CORS allowlist:** before production deploy. Bootstrap ships the mechanism with origins read from config, plus a test that an origin not on the list is rejected.
- **Item 8, production email provider:** before production deploy. Condition for the `notification` spec: templating stays in the app and sending stays behind SMTP or a port.
- **Item 10, demo seeder profile:** before the demo seeder milestone. The seeder is built once, after the core buyer flow exists. Until then, tests use `testFixtures` builders.

Item 12, business rules, stays with the feature specs as planned.

## Comments

Grilling log (2026-11-29), one item at a time:

- Item 1, User table name: **before the accounts and auth feature**. The skeleton creates schemas only; the first `identity` migration needs the name. (User approved.)
- Item 2, Error code catalog and `type` URI scheme: **before bootstrap**; graduates to its own resolution ticket. The skeleton's global advice and API tests assert `type` and `code` from day one. (User approved.)
- Item 3, OpenAPI spec location: **before bootstrap**; graduates to its own resolution ticket, blocked by 04 (the `docs/` ignore rule limits possible paths). The drift test runs from day one. (User approved.)
- Items 4 and 9, Seller registration endpoint + role changes reaching live access tokens: **before the seller registration feature**, decided together in that feature's spec. Either answer to 9 fits ADR-0006, so neither constrains the accounts feature; 9 shapes 4's response. (User approved.)
- Item 5, Rate limit values: **split by consumer**. Bucket4j values are set per feature for its own endpoints (accounts and auth: login, register, password reset, refresh; reviews: review creation; checkout: checkout). Caddy edge limits are set **before production deploy**. The mechanism with config-driven values comes from bootstrap / 05. (User approved.)
- Item 6, Public image delivery: **before the media and image upload feature**, and in any case before any feature returns image URLs. URL lifetime and cacheability leak into response contracts, so it is settled when `media`'s published API is designed. (User approved.)
- Item 7, CORS allowlist: **before production deploy**. Bootstrap ships the config-driven mechanism and an API test proving an unlisted origin is rejected; local config holds a dev origin only. (User approved.)
- Item 8, Production email provider: **before production deploy**. Condition for the `notification` feature spec: templating stays in the app and sending sits behind SMTP / a port, so no provider-specific feature (hosted templates, bounce webhooks) lands before the provider is chosen. (User approved.)
- Item 10, Demo seeder profile: **before the demo seeder milestone**. The seeder is built once as a milestone after the core buyer flow exists, not grown per feature; until then tests use `testFixtures` builders. Feeds the Implementation order fog. (User approved.)
- Item 11, SonarQube Cloud / public repository: **before bootstrap**; graduates to its own resolution ticket, blocked by 04 (committed `.env`, logs, `certs/` and history must be dealt with before publishing). Decides whether PR check 4 exists from day one and what replaces it if not. (User approved.)
