# The storefront-browse spec stores Options and Variants as `jsonb`, against the types rule

- **Date/time found:** 2026-12-23 14:24 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** storefront / storefront-browse
- **Found by:** ticket-review of `.scratch/storefront-browse`, confirmed by a second read of persistence.md
- **Fixed by:** `4923203` docs: plan storefront-browse with its spec, tickets and ADRs

## What
`.scratch/storefront-browse/spec.md`, Schema, gives `storefront_products` the columns `options jsonb` and `variants jsonb`. persistence.md, Types, allows `jsonb` for "opaque payloads only (a raw provider payload)". Options and Variants are structured domain data the Product page returns, not an opaque payload, and no ADR or spec line records the deviation.

## Root cause
The spec was written for the fewest tables, and the Types table was not checked against the schema.

## Fix
Not fixed yet. Options: child tables (`storefront_variants`, `storefront_options`) replaced with each applied snapshot, or a recorded deviation (a persistence.md rule for projection copies, with an ADR).

## Lesson
Walk persistence.md's Types table against every column of a new schema before the spec is called ready.

## Update 2026-12-23
The user chose child tables: `storefront_product_options`, `storefront_product_option_values` and `storefront_variants`, replaced when a Product snapshot applies (spec Schema, ticket 02, `ProductProjectionOrderingIT.newerSnapshotReplacesChildRows`).
