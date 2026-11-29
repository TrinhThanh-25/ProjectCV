# Decide the error code catalog and Problem Details type scheme

Type: grilling
Status: resolved
Blocked by: 02
Map: [Backend rebuild](../map.md)

## Question

This resolves open decision 2 in `docs/standards/open-decisions.md`, so bootstrap's Problem Details plumbing (`api.md`) can be built and tested consistently:

- What URI scheme does the Problem Details `type` field use? Candidates: an HTTP URL under the project domain, a URN, or `about:blank` with only `code`.
- Where does the error code catalog live, and how is it kept in step with the code? Candidates: a hand-written markdown file, generated from an enum, or exposed in OpenAPI.

If the catalog is a file under `docs/`, the `.gitignore` `/docs/` rule (see [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md)) applies. Once decided, the answer moves into `api.md` and the item is deleted from `open-decisions.md`.

## Answer

Open decision 2 is closed. The rules now live in `docs/standards/api.md` (Errors → Error code catalog), recorded in [ADR-0019](../../../docs/adr/0019-error-code-is-the-problem-identity.md).

- **`type` scheme:** always `about:blank`. `title` is the HTTP status phrase, `detail` is the English message, and `code` is the only problem identity.
- **Scope of `code`:** every Problem Details response carries one, including framework and `platform` errors, not only domain exceptions.
- **Catalog source:** each module declares its codes in its own enum implementing the `ErrorCode` interface in `shared`. Each code carries its HTTP status and a one-line English description. The advice takes the status from the code, and `detail` defaults to the description.
- **Catalog location:** the enum of the `code` property on the Problem Details schema in the committed OpenAPI spec. The existing drift test keeps it in step with the code. There is no markdown catalog and no per-endpoint code list. This depends on the spec being committed, not on its path ([Decide where the committed OpenAPI spec lives](14-decide-openapi-spec-location.md)). The `/docs/` ignore question no longer applies to this ticket.
- **Naming:** domain codes are `<MODULE>_<REASON>` in `UPPER_SNAKE`. Cross-cutting codes have no prefix and are declared only in `platform`. A convention test enforces unique names, module prefixes, and `platform`-only unprefixed codes.
- **Stability:** adding a code is free. A code is never renamed or reused, and it is deleted only when nothing throws it. This applies from bootstrap.
- **Cross-cutting set at bootstrap:** `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `AUTHENTICATION_REQUIRED`, `ACCESS_DENIED`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `UNSUPPORTED_MEDIA_TYPE`, `RATE_LIMITED`, `CONCURRENT_MODIFICATION`, `IDEMPOTENCY_KEY_REUSED`, `IDEMPOTENCY_REQUEST_IN_PROGRESS`, `INTERNAL_ERROR`.
- **Missing resources:** a domain resource that doesn't exist, or that belongs to someone else, returns its module's code (`ORDER_NOT_FOUND`), the same code in both cases. `NOT_FOUND` means no route matched.
- **Left to features:** each feature names its own domain codes, e.g. `user`'s invalid credentials, locked account and expired token.

### Follow-on edits made

- [ADR-0019](../../../docs/adr/0019-error-code-is-the-problem-identity.md): the error `code` is the problem identity, and the catalog lives in code and OpenAPI.
- `docs/standards/api.md`: the `type`, `title` and `code` rules, plus a new "Error code catalog" subsection. The pointer to open decisions is removed.
- `docs/standards/concurrency.md`: the idempotency 422 and 409 rows name their codes.
- `docs/standards/open-decisions.md`: item 2 deleted. The other items keep their numbers, because earlier tickets cite them.
- [Define the bootstrap requirements](06-define-bootstrap-requirements.md): a comment lists the Problem Details plumbing the skeleton needs.

## Comments

Grilling log (2026-11-29). There were three rounds, and every answer followed the recommendation:
- **Round 1:** Q1 put a `code` on every error response. Q2 chose `type` `about:blank`, rejecting a URN (a duplicate of `code`) and an HTTPS URL (no domain or pages). Q3 chose module-prefixed domain codes and unprefixed cross-cutting ones. Q4 chose per-module enums as the source, published in the committed OpenAPI spec and checked by the drift test.
- **Round 2:** Q5 gave each code its status and English description. Q6 set the stability rules from bootstrap. Q7 kept only the global list, with no per-endpoint codes. Q8 accepted the 12 cross-cutting codes. Q9 chose module 404 codes for missing or hidden resources. A check found that `concurrency.md` already used `CONCURRENT_MODIFICATION` unprefixed, consistent with Q3.
- **Round 3:** Q10 added a convention test. The user confirmed the summary.
