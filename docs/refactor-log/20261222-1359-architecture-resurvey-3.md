# Architecture re-survey 3: decisions, standards and spec

- **Date:** 2026-12-22 (+07:00)
- **Branch:** `docs/idempotency-rules`
- **Type:** decision (implementation done by later sessions, listed under Follow-ups)
- **Scope:** `platform` (idempotency, rate limits), `shop`, `identity` (Email change), `catalog` (publishing), `media`/shared (Image paths), `docs/standards/`
- **Source:** a re-survey that skipped everything already decided in [decisions.md](../../.scratch/architecture-review/decisions.md), and the open error-log entry [20261219-1741-keyed-request-catch-runs-on-aborted-transaction](../error-log/20261219-1741-keyed-request-catch-runs-on-aborted-transaction.md)
- **Commits:** none from this session. Its documents are still uncommitted in the working tree when this report is written (see Follow-ups).

## Summary
The third architecture re-survey found five new or still-open candidates. The strongest was the verified defect where `@Idempotent` changes the transaction of the code under it, so a keyed Shop create or Email change proof answers 500 instead of 409. This session went through each candidate with the user and decided to change the code, change a standard, or keep it with a reason. It wrote the new rule into transactions.md and concurrency.md, amended the two-paths ADR, and wrote one spec with four tickets. The spec covers the behaviour fix and three behaviour-preserving refactors. This session changed no production code.

## Changes made
- **Report:** an HTML candidate report, kept outside the repo. Candidates:
  1. `@Idempotent` changes the transaction under it.
  2. Rate-limit names are checked by a second call that nothing enforces.
  3. `Product.activate()` is unguarded, so publishing is only half inside `Product`.
  4. Image rules are spread over six files.
  5. `platform` holds catalog's public URL rule.
- **Decision record:** rows T1–T7 in [decisions.md](../../.scratch/architecture-review/decisions.md), under "Re-survey 3, decided 2026-12-22".
- **Standards:**
  - transactions.md, "Propagation and isolation": code that catches a database exception and then runs more SQL runs outside any transaction, so each writer call opens its own. Tagged *(review)*.
  - concurrency.md, "Idempotent requests": `@Idempotent` MAY be used only when the whole request is short database work and nothing under it catches a database exception and carries on. Any other endpoint takes the key in its writer. Tagged *(review)*.
  - CLAUDE.md: "catch a database exception" added to the transactions.md trigger in "Read before you act".
- **ADR:** [the two-paths ADR](../adr/draft-two-idempotency-paths-split-by-slow-work.md) got an `Amended: 2026-12-22` line and a dated `## Note`. The ADR was accepted, so it was amended rather than rewritten. The note adds the second test that decides the path, and records that `Idempotent.refusals` goes away.
- **Spec and tickets:** [spec.md](../../.scratch/architecture-resurvey-3/spec.md) has 20 stories, and there are [four tickets](../../.scratch/architecture-resurvey-3/issues/). Each ticket has a Requirements → tests table and a Contended writes line.
- `CONTEXT.md` unchanged: no domain term was renamed. No open `OD-NN` item was touched.

## Decisions and rationale
Full table: [decisions.md](../../.scratch/architecture-review/decisions.md), T1–T7.

| Decision | Outcome | Reason | Recorded in |
|---|---|---|---|
| T1: keyed Shop create and Email change proof answer 500 | change the code + change the standard | Postgres aborts the whole transaction at the first error, so catch-and-continue inside the filter's transaction cannot work. The writer must own the transaction. | transactions.md, concurrency.md, ADR note, ticket 01 |
| T2: a commit failure under the filter is untested | change the code (a test) | No test shows what a client gets when the filter's transaction fails at commit. | ticket 01 |
| T3: rate-limit names checked by a second call | change the code | A caller takes its limit by name when its bean is built, so a missing name fails at startup with no separate check. This replaces the earlier `requireConfigured` shape. | ticket 02, security.md tag named in the spec |
| T4: `Product.activate()` unguarded | change the code | One `publish(...)` method keeps the guards and the first-publication time together. The row lock is the guard. | ticket 03 |
| T5: Image rules spread over six files | keep | Two copies is the threshold, and this is not over it. Revisit at the first new image type or size. | decisions.md |
| T6: `platform` holds the public URL matchers | keep | There is only one public read today. Revisit at the second. | decisions.md |
| T7: small observations | change the code (the `java.util` names go with T3; the Image path test asserts a literal) / keep (two Problem Details writers, the batch-delete loop) | Cheap fixes went with related tickets. The rest have no second case yet. | decisions.md, tickets 02 and 04 |

## Rejected alternatives
- **`Propagation.NESTED` (a savepoint) on the two writers.** This was the fix the error-log entry suggested. It needs `nestedTransactionAllowed=true` on the JPA transaction manager, and it leaves the failed entity in the persistence context.
- **Moving every `@Idempotent` endpoint to the service path.** Shop replacement and (de)activation only throw after a violation, so the filter path is still correct for them.
- **Putting the new rules under `## Planned`.** They govern code written now, so they went in the main sections tagged *(review)*. The two endpoints that broke them were legacy until ticket 01.
- **MUST wording.** The standards README makes every rule mandatory without MUST and marks only SHOULD and MAY, so the new rules follow the README.
- **A separate spec for the behaviour change.** The user chose one spec for all four tickets. The spec states which ticket changes behaviour and which do not.
- **Splitting ticket 01 into three tracer bullets** (Shop create; Email change proof with `refusals`; the commit-failure test). This session proposed it, but the split was not approved. The four tickets were implemented as written.

## Benefits
- One documented test decides which idempotency path an endpoint takes, and that test now covers the database-exception case that caused the defect.
- Rate-limit names are checked by construction, with nothing left to forget to call.
- Publishing has a single transition in `Product`, so `activate()` can no longer skip the guards.
- T5 and T6 are recorded with their revisit points, so the next re-survey does not reopen them.

## Impact
- **Behaviour and API:** none in this session. The spec allows only ticket 01 to change behaviour: keyed requests on the two paths answer 409 instead of 500. Every unkeyed answer and every replay stays the same.
- **Schema:** none.
- **Tests:** none changed in this session. The spec names the existing tests that prove each story. It also names 10 new tests and one removal: `RateLimitPropertiesBindingTest.everyNameInUseIsBound` is covered by `AuthRateLimitTest.isConfigured` and `SlotRateLimitConfigTest`.
- **Standards and docs:** transactions.md, concurrency.md, CLAUDE.md, the two-paths ADR, `.scratch/architecture-review/decisions.md` and `.scratch/architecture-resurvey-3/`.
- **Risk:** until ticket 01 landed, Shop create and the Email change proof broke the new rules. The open error-log entry tracked that.

## Verification
- Docs only: this session did not run `./mvnw verify` or `java scripts/ErrorLogIndex.java --check`.
- A script checked that every test class and method the spec and tickets cite exists. The only names it did not find were the 10 planned new tests.
- The survey's claims were checked against the code before they went into the report: the error-log entry's status, the `ShopService` catch paths, the single caller of `activate()`, and the single user of `refusals`.

## Follow-ups
- Later sessions on this branch implemented all four tickets on 2026-12-22. Line counts are from `git show --shortstat`; the total is +353 / −172:
  - 01 `8f260a6` fix(shop,identity): keyed Shop create and Email change proof own their transaction (+187 / −41). It added a `shop` → `platform::api` edge, as the [ticket](../../.scratch/architecture-resurvey-3/issues/01-keyed-catch-paths-own-their-transaction.md) notes.
  - 02 `b88962f` refactor(platform): a caller takes its rate limit when its bean is built (+134 / −100)
  - 03 `a9efe89` refactor(catalog): publishing is one Product transition (+29 / −24)
  - 04 `48373fd` test(shared): the Image path test asserts a literal (+3 / −7)
- The error-log entry `20261219-1741-…` is now resolved.
- Still open:
  - This session's documents are uncommitted: the standards, CLAUDE.md, the ADR note, decisions.md and `.scratch/architecture-resurvey-3/`. The `docs/standards/api.md` change that was in the working tree came from another session, which committed it in `f815ee1`. It is not part of this report.
  - Tickets 03 and 04 still say `Status: ready-for-agent`, although their commits have landed.
