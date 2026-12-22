# 01: One Idempotency-Key parser for both idempotency paths

**What to build:** a malformed or blank `Idempotency-Key` gets the same 400 `VALIDATION_FAILED`, with an `errors[]` entry for the header, on every keyed endpoint: the `@Idempotent` ones (catalog, shop, address, profile, media, email change) and the service-level ones (Email verification, Password reset, media slot). A missing key on an optional-key endpoint still runs unkeyed. The key is parsed once.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Architecture re-survey fixes](../spec.md), stories 1–4, NFR 1.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R1, R2. Rules: api.md Idempotency, the two-paths draft ADR.

- [ ] The platform body filter that already reads the header parses it once and records the parsed key, or that it is invalid, on the request. Neither the `@Idempotent` filter nor the `IdempotentRequest` resolver parses the header itself.
- [ ] A blank or whitespace-only header is invalid; a missing header is absent.
- [ ] Both paths answer an invalid key with the same field violation for `Idempotency-Key`. The problem response writer can carry `errors[]`.
- [ ] The response never echoes the header value.
- [ ] api.md, Idempotency, first bullet: add "A blank key counts as malformed." and name the new tests in its *(auto)* tag.
- [ ] Error-log entry `20261222-0957-idempotent-filter-bad-key-answer-drifts-from-resolver`: set `Status: resolved`, append `## Update 2026-12-…` with the fix commit, regenerate the index.
- [ ] `./mvnw verify` green; regenerate the OpenAPI spec only if the drift test asks for it.

**Contended writes:** none (validation runs before any write).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 1: malformed key on an `@Idempotent` endpoint, 400 with `errors[]` | new `AddressIdempotencyIT.malformedKeyIs400WithHeaderError` |
| Story 2: blank key refused on an `@Idempotent` endpoint, nothing created | new `AddressIdempotencyIT.blankKeyIs400` |
| Story 2: blank key refused on a service-level endpoint, no code issued | new `IdempotencyIT.blankKeyIs400` (probe) and a blank-key case in `VerificationResetIdempotencyIT` |
| Story 3: missing key still runs unkeyed | existing `AddressIdempotencyIT` unkeyed create, or new `AddressIdempotencyIT.missingKeyRunsUnkeyed` |
| Story 4: one parser; resolver path unchanged | `IdempotencyIT.malformedKeyIs400`, `IdempotencyIT.missingKeyIs400` pass |
| NFR 1: header value not echoed | assertion in `AddressIdempotencyIT.malformedKeyIs400WithHeaderError` |
