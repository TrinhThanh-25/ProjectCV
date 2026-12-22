# Architecture review: decisions, standards and refactor spec

- **Date:** 2026-12-20 (+07:00), over findings from 2026-12-19
- **Branch:** `docs/idempotency-rules`
- **Type:** decision (implementation done by later sessions, listed under Follow-ups)
- **Scope:** `identity`, `platform` (idempotency), `notification`, `media`, `catalog`, test infrastructure, `docs/standards/`
- **Source:** [the survey](../../.scratch/architecture-review/2026-12-19-survey.md) and [the overengineering audit](../../.scratch/architecture-review/overengineering-audit.md)
- **Commits:** `2b4282a` docs: record the architecture review decisions · `56b8bb9` docs: state the architecture review rules one per bullet · `f5eb37a` docs: add the architecture review refactor spec

## Summary
Two read-only reviews found that account writes could lock the User row five ways, that Email change held that lock during a BCrypt check, that about 28 tests each spun up their own Spring context, and that some code was written twice or had no caller. This session went through every finding with the user. It decided, for each one, to change the code, change a standard, or keep it with a reason. It wrote those decisions into the standards and an ADR, and cut a behaviour-preserving spec with nine tickets. No production code changed in this session.

## Changes made
- **Decision record:** [decisions.md](../../.scratch/architecture-review/decisions.md), one row per finding (Q1–Q12) with outcome, reason and ticket.
- **Standards** (`2b4282a`, tightened to one rule per bullet in `56b8bb9`):
  - concurrency.md: two idempotency paths. `@Idempotent` MAY be used only when the whole request is short database work, and slow work takes the key in the writer.
  - testing.md: Mockito spies only through a **fault seam** declared once on the `IntegrationTest` base. `identity` test data is seeded only through `IdentityDb`.
  - architecture.md: a feature sub-package SHOULD depend only on the `service` root, with a "not yet" note for `identity`. `IdentityApi` and `AddressApi` are kept until `order`.
  - transactions.md: a pointer saying `@Idempotent` wraps the orchestrator's transaction too.
- **ADR:** [draft-two-idempotency-paths-split-by-slow-work.md](../adr/draft-two-idempotency-paths-split-by-slow-work.md).
- **Error log:** three verified findings logged, `20261219-2130-…`, `20261219-2131-…`, `20261219-2132-…`.
- **Spec and tickets:** [spec.md](../../.scratch/architecture-review/spec.md) (20 stories, each proved by existing HTTP-level integration tests) and [nine tickets](../../.scratch/architecture-review/issues/).
- `CONTEXT.md` unchanged: no domain term was renamed.

## Decisions and rationale
Full table: [decisions.md](../../.scratch/architecture-review/decisions.md). The ones that shape later work:

| Decision | Outcome | Reason | Recorded in |
|---|---|---|---|
| Where the idempotent transaction lives | standard + code | Keep both paths, split by slow work. Moving all five filter endpoints to the service path to fix one was not worth it | concurrency.md, the two-paths ADR |
| One User-row lock route | code | One route makes the lock order checkable in one place | ticket 02 |
| Spies on internal beans | standard + code | Race and fault tests need internal seams, and one shared set stops the context explosion | testing.md |
| `identity` service re-layout | keep (for now) | High cost while the code is still settling. Revisit when the credential-change rule next changes | architecture.md |
| Unused `IdentityApi`, `AddressApi` | keep | Their shapes are decided for `order`, and re-adding them costs more than keeping them | architecture.md module table |
| SQL seeding through `IdentityDb` | keep | HTTP seeding would slow every integration test | testing.md |
| Keyset paging, constraint-violation helper | keep | api.md makes keyset the rule, and two copies is the threshold, not over it | decisions.md |

## Rejected alternatives
- One service-level idempotency path for every endpoint: replay would have to serialise service results, and it would rewrite five endpoints.
- Keeping the filter path for Email change: it holds the User row through BCrypt and queues every account write behind it.
- Deleting `IdentityApi` and `AddressApi` now; seeding test data over HTTP; deleting keyset paging; extracting the constraint helper at two copies.
- Merging `EmailChangeService` and `EmailChangeWriter`: left open. It would change transactions.md and needs a prototype first.

## Benefits
- One documented answer to "what runs inside the idempotent transaction".
- One place to check the User-row lock order.
- A rule that lets the race tests keep their internal seams without multiplying Spring contexts.
- Each kept item has a recorded reason, so the next review does not reopen it.

## Impact
- **Behaviour and API:** none in this session. The spec requires none from the tickets, apart from Email change no longer holding the User row during BCrypt.
- **Schema:** none.
- **Tests:** none changed in this session. The spec names the existing tests that prove each story.
- **Standards and docs:** concurrency.md, testing.md, architecture.md, transactions.md, one draft ADR, three error-log entries, `.scratch/architecture-review/`.
- **Risk:** until the tickets landed, Email change and about 28 test classes broke the new rules. Their error-log entries tracked that.

## Verification
- Docs only: `./mvnw verify` was not run in this session. `java scripts/ErrorLogIndex.java --check` passed.
- Every test class the spec cites was checked to exist. `SessionIT` and `LoginIT` did not exist and were replaced.

## Follow-ups
- All nine tickets were done by later sessions on this branch, on 2026-12-20, in these commits. Their line counts total +2029 / −2638, net −609, from `git show --shortstat`:
  - 01 `e4333ab` delete StaleEmailSuppressionIT, wait on the lock
  - 02 `6ad5fc2` every User-row lock through UserLocks
  - 03 `95f093a` Email change key in the writer
  - 04 `d354e1d` fault seams on IntegrationTest
  - 05 `eb250fa` audit-shaped tests moved, one replay per endpoint
  - 06 `5172f0c` helpers collapsed
  - 07 `7d50f5b` OpaqueTokens
  - 08 `89a8d34` duplicate architecture rules dropped
  - 09 `b470a40` copies and dead paths removed
  - `e143a24` is a test follow-up.
- All four related error-log entries are now resolved, including `20261219-2040-test-contexts-exhaust-postgres-connections-again`.
- Still open, as far as the repo records: the `EmailChangeService`/`EmailChangeWriter` merge prototype. The 15-ticket tracer-bullet re-split proposed at the end of this session was not approved; the nine tickets were used as they were.
