# ADR-0024: Add `PAYLOAD_TOO_LARGE` and `NOT_ACCEPTABLE` to the cross-cutting codes

- Status: Accepted
- Date: 2026-11-29

## Context
[ADR-0019](0019-error-code-is-the-problem-identity.md) requires a `code` on every Problem Details response, including framework errors. `api.md` listed 12 cross-cutting codes. Two framework responses had no code:
- 413 when a JSON request body exceeds the size limit. `platform` enforces a 1 MB limit.
- 406 when the `Accept` header allows no format the endpoint can produce.

Mapping them to an existing code would break the rule that a code keeps one meaning (`MALFORMED_REQUEST` is 400, `UNSUPPORTED_MEDIA_TYPE` is 415). Leaving them without a code would break ADR-0019.

## Decision
- `platform` declares two more cross-cutting codes, so the catalog has 14:
  - `PAYLOAD_TOO_LARGE`, status 413;
  - `NOT_ACCEPTABLE`, status 406.
- `api.md` lists both in the cross-cutting table.
- Both are published in the OpenAPI `code` enum through the existing customiser, so the drift test covers them.

## Rejected alternatives
- **Reuse `MALFORMED_REQUEST` for both:** the status would no longer match the code's table row, and clients could not tell an oversized body from unreadable JSON.
- **Return 413 and 406 without a `code`:** breaks ADR-0019's "every response carries a code".
