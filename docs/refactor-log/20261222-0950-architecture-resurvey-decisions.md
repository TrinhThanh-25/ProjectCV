# Architecture re-survey: decisions, spec and tickets

- **Date:** 2026-12-22 (+07:00)
- **Branch:** `docs/idempotency-rules`
- **Type:** decision. Later sessions implemented the tickets; they are listed under Follow-ups.
- **Scope:** `platform` (idempotency), `catalog`, `media`, `shared`, `identity` (admin User search), `notification` tests, `docs/standards/api.md`
- **Source:** a re-survey of the codebase after the [first review](20261220-0859-architecture-review-decisions.md). Its HTML report lived in a temp folder and is not in the repo; the findings are recorded as rows R1–R10 in [decisions.md](../../.scratch/architecture-review/decisions.md#re-survey-decided-2026-12-22).
- **Commits:** `e0a73df` docs: spec the architecture re-survey fixes and cut their tickets · this report's commit, which also splits the api.md Idempotency bullet

## Summary
This session builds on the [2026-12-20 review](20261220-0859-architecture-review-decisions.md). It re-surveyed the code for findings that review had not already decided, and found seven candidates plus some small observations:
- The `@Idempotent` filter and the service-level resolver answered a bad `Idempotency-Key` differently. This was a verified break of api.md.
- The Product lifecycle rules were spread over four classes.
- The Image storage path was written in two modules.
- Catalog depended on platform for one error.

The user decided every finding in a grilling session. This session then wrote a spec with six tickets. No production code changed in this session.

## Changes made
- **Survey:** a sub-agent walked the codebase. I confirmed candidates 1, 3 and 4 by reading the code. The other candidates and the small observations were confirmed only where decisions.md says so (for example, `setOnHand` was checked and found unreachable).
- **Error log:** [20261222-0957-idempotent-filter-bad-key-answer-drifts-from-resolver](../error-log/20261222-0957-idempotent-filter-bad-key-answer-drifts-from-resolver.md), with the index regenerated (in `e0a73df`).
- **Decision record:** rows R1–R10 in [decisions.md](../../.scratch/architecture-review/decisions.md#re-survey-decided-2026-12-22) (`e0a73df`).
- **CONTEXT.md:** the Product entry gained the invariant "an `ACTIVE` Product always has at least one Variant and one Image" (`e0a73df`). No term was renamed.
- **api.md, Idempotency:**
  - The optional-key exception now points at the endpoints concurrency.md marks **optional**, instead of only the identity endpoints (`e0a73df`).
  - In this report's commit, the bullet is split into one rule per bullet, following the standards README, and each rule gets its own tag. Two wrong statements were corrected. Controllers on the `@Idempotent` path declare no `IdempotentRequest` parameter. Endpoints with an optional key show `required: false`, not required.
- **Spec and tickets:** [spec.md](../../.scratch/architecture-resurvey/spec.md) has 16 stories and 6 non-functional requirements. There are [six tickets](../../.scratch/architecture-resurvey/issues/), each with a Requirements → tests table. The test seams were confirmed with the user. The only new seam is a unit test of the `Product` entity (`ProductTest`).

## Decisions and rationale
Full table: [decisions.md](../../.scratch/architecture-review/decisions.md#re-survey-decided-2026-12-22).

| Decision | Outcome | Reason | Recorded in |
|---|---|---|---|
| Bad key answered differently by the two idempotency paths (R1) | change the code | The standard was right and the two adapters drifted. Parse the key once. | decisions.md R1, ticket 01 |
| A blank key (R2) | change the standard and the code | A client that sent the header expects protection, so running the request unkeyed would fail silently. A blank key counts as malformed. | api.md Idempotency, decisions.md R2 |
| api.md listed only identity endpoints as taking an optional key (R3) | change the standard | Documentation drift. The code and the OpenAPI spec already matched concurrency.md. | api.md Idempotency |
| Product lifecycle rules spread over four classes (R4) | change the code | One state table before storefront and cart read Product state, and the first unit test in catalog. | decisions.md R4, ticket 02, CONTEXT.md Product |
| Image path written in media and shared (R5) | change the code | One source of truth, in `shared` (ADR-0030). | decisions.md R5, ticket 03 |
| Catalog's one-line dependency on `platform::exception` (R6) | change the code | New code `CATALOG_OPTION_VALUE_UNKNOWN` (422), approved by the user. It removes a module dependency and fixes the missing `errors[]`. | decisions.md R6, ticket 04 |
| Shared helper for admin list queries (R7) | keep, add a test | Three callers is borderline, so extract at the fourth admin list. The literal `%`/`_` test was missing. | decisions.md R7, ticket 05 |
| Catalog tests named after audit phases (R8) | keep | No gap in behaviour coverage. The churn is not worth it until publishing changes again. | decisions.md R8 |
| "One context" claim on `IntegrationTest` (R9) | correct the Javadoc, keep the contexts | Several configuration variants cannot share a context. Merge them only if Postgres connection exhaustion returns. | decisions.md R9, ticket 06 |
| Small observations (R10) | three code cleanups, two keeps | The cleanups each remove a copy or a stale name. Not-found placement: no standard picks a layer. `setOnHand`: the case is unreachable. | decisions.md R10, ticket 06 |

No decision passed the ADR test, so no ADR was written.

## Rejected alternatives
- **Making the `Idempotency-Key` required where it is optional:** rejected, because the optional key was decided on 2026-12-18 (concurrency.md).
- **Treating a blank key as absent,** the old resolver behaviour: rejected, because the client believes the request is protected when it is not.
- **Keeping two copies of the Image path with an agreement test:** rejected in favour of one function, which is less code than a test that guards a copy.
- **Answering an unknown Option value ID with 404, or keeping `VALIDATION_FAILED` with `errors[]`:**
  - 404 does not cover a repeated ID.
  - `errors[]` would keep the platform dependency.
- **Extracting a `shared.paging` helper now, regrouping catalog tests, and merging the Spring contexts:** each is deferred with a trigger in decisions.md.

## Benefits
- **Idempotency key:** one documented answer for a bad key on every keyed endpoint, with a test on each of the two paths.
- **Product:** one place to read what may happen to a Product in each state, testable without Postgres.
- **Image path:** a renamed size or prefix fails a test instead of breaking Image links.
- **Catalog:** one module dependency fewer, and catalog's errors stay in catalog.
- **api.md:** its Idempotency section went from one bullet carrying five rules to five bullets, each with its own enforcement tag.

## Impact
- **Behaviour and API:** none in this session. The spec plans two client-visible changes:
  - a bad or blank key gets 400 with `errors[]`
  - an Option edit gets 422 `CATALOG_OPTION_VALUE_UNKNOWN`
- **Schema:** none.
- **Tests:** none changed in this session. The spec names the existing tests each story relies on, plus the new tests the tickets add.
- **Standards and docs:**
  - `docs/standards/api.md` and `CONTEXT.md`
  - one error-log entry and its index line
  - `.scratch/architecture-review/decisions.md` and `.scratch/architecture-resurvey/`
- **Risk:** until ticket 01 landed, every `@Idempotent` endpoint broke api.md. The error-log entry tracked this.

## Verification
- `java scripts/ErrorLogIndex.java`: regenerated the index, with no error.
- I checked with `grep` and `find` that every test class and method named in the spec, the tickets and the new api.md *(auto)* tags exists in `src/test`. I replaced placeholder names in the first spec draft with real classes.
- `./mvnw verify`: not run. This session changed docs only.

## Follow-ups
- **The tickets.** Later sessions on this branch implemented all six tickets, in these commits. Line counts from `git show --shortstat`, not counting the docs-only commits:
  - 01 `5e746e0`: one Idempotency-Key parser (+111/−25). The error log was resolved in `5587493`.
  - 02 `524efaf`: Product owns its lifecycle guards (+200/−67)
  - 03 `86fa91f`: one Image path (+25/−6)
  - 04 `91beaf9`: `CATALOG_OPTION_VALUE_UNKNOWN` (+56/−24)
  - 05 `773d663`: admin User search wildcards (+35/−3)
  - 06 `ab0261a`: small cleanups (+51/−38)
  - Total: +478 / −163, net +315.
- **Error-log entry `20261222-0957-…`:** it says `Status: resolved`, but its `Fixed by` line still reads "none yet". It should name `5e746e0`. That was proposed and not yet approved.
- **A later session's work:** a second re-survey and its tickets (`a002b28` onward) belong to that session. Its uncommitted changes in the working tree are left alone.
