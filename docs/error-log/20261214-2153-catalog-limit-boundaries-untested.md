# Catalog ticket 03 has no boundary tests for the Variant and Option limits

- **Date/time found:** 2026-12-14 21:53 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock ticket 03
- **Found by:** ticket-review of `.scratch/catalog-and-stock` on `feat/catalog-and-stock`
- **Fixed by:** `685249e` docs(catalog): apply the catalog-and-stock ticket review fixes

## What
The spec's Limits NFR (`.scratch/catalog-and-stock/spec.md`, Non-Functional Requirements) says each limit has an API test on each boundary: SKU 1–64, price above 0 in whole đồng, Option name 1–30, Option value 1–50, On-hand 0 to 1,000,000. Ticket 03's requirements → tests table tests only a negative On-hand and the count limits. No test checks a blank or 65-character SKU, a price of 0 or with a fraction, a 31-character Option name, a 51-character value or an On-hand of 1,000,001.

## Root cause
Story 5's boundary test covered the Product fields only, and no story carried the Variant and Option field limits into ticket 03's table.

## Fix
Ticket 03 now names `ProductVariantIT.invalidInputIsRejectedAtEachBoundary` and `ProductOptionIT.invalidInputIsRejectedAtEachBoundary`, and ticket 05 `ProductOptionEditIT.invalidInputIsRejectedAtEachBoundary`. The spec's Limits row states each code, including 400 `MALFORMED_REQUEST` for a price with a fraction of a đồng.

## Lesson
Map every row of the Limits NFR to a named test, not only the limits a story names.
