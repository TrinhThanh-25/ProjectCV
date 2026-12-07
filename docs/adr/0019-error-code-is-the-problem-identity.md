# ADR-0019: The error `code` is the problem identity, and the catalog lives in code and OpenAPI

- Status: Accepted
- Amended by: draft ADR "Error codes may be renamed with approval" (the rename rule)
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below

## Context
`api.md` requires RFC 9457 Problem Details with a stable, machine-readable `code`, and clients localise by `code`. It left two things open (open decision 2): the URI scheme for `type`, and where the error code catalog lives. RFC 9457 makes `type` the problem identifier, so carrying both `type` and `code` means two identifiers that must always agree. The project owns no domain where problem-type pages could be served. The OpenAPI spec is already committed and checked by a drift test in `./mvnw verify`.

## Decision
- `type` is always `about:blank`, and `title` is the HTTP status phrase. `code` is the only problem identity. `detail` holds the English message.
- Every Problem Details response carries a `code`, including framework and `platform` errors.
- Each module declares its codes in its own enum, which implements the `ErrorCode` interface in `shared`. Each code carries its HTTP status and a one-line English description. Those enums are the catalog's source.
- The catalog is published as the enum of the `code` property on the Problem Details schema in the committed OpenAPI spec, so the drift test catches any code added, renamed or removed without the spec being regenerated. There is no hand-written catalog file and no per-endpoint code list.
- A code is never renamed or reused for a different meaning. This applies from bootstrap.

## Rejected alternatives
- **`type` as an HTTPS URL to documentation:** needs a domain and pages that don't exist. A GitHub-hosted URL would depend on repository visibility. Once clients depend on a `type` URL, it's hard to change.
- **`type` as a URN derived from the code:** stable, but just a second copy of `code`.
- **A hand-written markdown catalog:** only checked in review, so it drifts.
- **Per-endpoint code lists in OpenAPI:** maintained by hand or by annotations, and no test can prove them complete.

## Note (2026-12-04)
"Open decision 2" is [OD-02](../standards/open-decisions.md) in the renumbered list. This ADR decided it.
