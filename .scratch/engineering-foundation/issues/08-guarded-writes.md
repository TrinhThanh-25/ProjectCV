# 08 · Guarded writes (the only recurring high-severity class)

Type: grilling
Status: resolved
Blocked by: none

## Question

The "condition belongs in the UPDATE's WHERE" bug recurred 5 times, 3 of them after ADR-0029 existed. What stops the next one?

## Evidence

- Retro cluster A and lessons 1 and 9: 0004, 0022, 0024, 0025, 0026, 0044, 0051 (fixes `e6e6833`, `7166071`, `4a1e42c`, `fc89c35`, `2a5e467`). 0001 and 0051 are the only two `high` entries in the log.
- ADR-0029 and `concurrency.md` already state the rule. The status after the rule existed is **followed-not**.
- `testing.md:38` requires "a concurrency test" for a "contended write path", which is undefined (S-11). 0079: the race test sent no more requests than the threshold, so it could not fail.
- ~10 concurrency findings were found by reasoning, with no failing test (retro §4, 0052).
- ArchUnit cannot see this. A generic conditional-update helper can't encode arbitrary business guards.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Sharpen the required test instead of adding a rule.** Replace "contended write path" with a definition: "any write whose correctness depends on a condition read earlier (a status, a count, a threshold, uniqueness)". Require a race test that forces the losing interleaving (latch or barrier) and, for thresholds, sends more than the threshold. Add one shared test helper (a `ConcurrentRunner` with a start barrier) if one doesn't already exist. Add a spec/ticket line, "guarded writes in this ticket: …" (ties to ticket 09). | Attacks the exact failure: the rule existed, but nothing forced a test that could fail. | Still relies on someone listing the guarded writes |
| B | A library: `ConditionalUpdate` helper in `shared`/`platform` | Encodes the pattern | Guards are business-specific SQL. The helper would be shallow or leaky. Overengineering. |
| C | A review checklist line only | Cheap | That is effectively today's state, and it failed 3 times |

## Recommendation

**A.** Check during implementation whether existing ITs (`SuspensionRaceIT`, `ConfirmRaceIT`, `GoogleTakeoverRaceIT`) already share a barrier helper before writing one.

## Answer

Option A (accepted 2026-12-04, round 1). Define "contended write path" as any write whose correctness depends on a condition read earlier (status, count, threshold, uniqueness). Require a race test that forces the losing interleaving and, for thresholds, sends more requests than the threshold. Add a shared start-barrier test helper, reusing one from the existing race ITs if it exists. Specs and tickets list their guarded writes (feeds 09). No library.
Rationale: the rule existed but nothing forced a test that could fail.
