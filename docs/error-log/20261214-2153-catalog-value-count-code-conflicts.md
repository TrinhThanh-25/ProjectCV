# The catalog spec and ticket 03 disagree on the code for an Option of 21 values

- **Date/time found:** 2026-12-14 21:53 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock
- **Found by:** ticket-review of `.scratch/catalog-and-stock` on `feat/catalog-and-stock`
- **Fixed by:** `685249e` docs(catalog): apply the catalog-and-stock ticket review fixes

## What
`.scratch/catalog-and-stock/spec.md:96` (story 19's test) expects an Option of 21 values to return 422 `CATALOG_LIMIT_EXCEEDED`. Ticket 03 line 15 lists "1–20 values, unique ignoring case (else 400)", which reads as 400 `VALIDATION_FAILED`, and a `@Size` on the request would give exactly that. Ticket 05's Option `PUT` gives no code for it.

## Root cause
Count limits that depend on stored state (Options per Product, Variants per Product) and a count inside one request body (values per Option) were put under one code without deciding which kind each is.

## Fix
The user chose 400 `VALIDATION_FAILED` (2026-12-14): the value count is the shape of one request. Story 19's test, the Limits row and tickets 03 and 05 now agree.

## Lesson
For every limit, state whether it is request validation (400) or a state rule (domain code), in one place.
