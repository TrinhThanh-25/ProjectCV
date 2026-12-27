# The @Idempotent filter answers a bad Idempotency-Key differently from the resolver

- **Date/time found:** 2026-12-22 09:57 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform / idempotency
- **Found by:** improve-codebase-architecture re-survey on `docs/idempotency-rules`, confirmed by a second read of both parsers
- **Fixed by:** none yet

## What
api.md, Idempotency: a malformed key returns 400 `VALIDATION_FAILED` "with an `errors[]` entry for the header". The key is parsed in two places:

- `IdempotentRequestResolver.resolveArgument` (service-level path) throws a `ParameterException` with a `FieldViolation` for the header, and treats a blank header as absent.
- `IdempotentExecutionFilter.doFilterInternal` (every `@Idempotent` endpoint) calls `ProblemResponseWriter.write(request, response, VALIDATION_FAILED, "Idempotency-Key must be a UUID.")`. That method takes no violations, so the answer has no `errors[]` entry. A blank header reaches `UUID.fromString("")` and gets the same 400, where the resolver would run the request unkeyed.

`IdempotencyIT.malformedKeyIs400` only calls probe endpoints that use the resolver, so no test sends a bad key to an `@Idempotent` endpoint.

## Root cause
The filter path was added beside the resolver and copied the parsing instead of sharing it. The rule's *(auto)* tag names a test that covers only one of the two adapters.

## Fix
Not fixed yet. Proposed: parse the key once (in `IdempotencyBodyFilter`, which already reads the header), have both paths reject with the same field violation, and add a bad-key test against a real `@Idempotent` endpoint.

## Lesson
When a rule has two adapters, its *(auto)* test must hit both.

## Update 2026-12-22
Fixed in commit 5e746e0 (`refactor(platform): parse the Idempotency-Key once for both idempotency paths`). `IdempotencyBodyFilter` parses the header once; `IdempotentExecutionFilter` and `IdempotentRequestResolver` answer an invalid or blank key with the same 400 `errors[]` entry. Tests: `AddressIdempotencyIT.malformedKeyIs400WithHeaderError`, `IdempotencyIT.blankKeyIs400`.
