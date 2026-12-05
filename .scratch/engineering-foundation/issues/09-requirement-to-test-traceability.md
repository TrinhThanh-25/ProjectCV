# 09 · Spec and standard clauses getting lost before the test is written

Type: grilling
Status: resolved
Blocked by: none (08 feeds the "guarded writes" line)

## Question

The largest error cluster is tickets dropping a spec NFR or a standard's required-test row, so the test is never written. What carries each clause through to a named test? And should the recurring 401 gap be checked by machine?

## Evidence

- Retro cluster B and lesson 2: 0035, 0045, 0046, 0047, 0054, 0060, 0061, 0063, 0067, 0068, 0079, 0080, 0081. About a quarter of all entries. Status: the rules existed (`testing.md` "Required tests", `specs.md` NFR section), so **followed-not**, and the ticket step lost them.
- Lesson 3: a missing per-endpoint 401 test, identical twice (0046 media, 0081 addresses).
- Retro §4: review ran after 5–8 tickets, so ticket N's finding was not applied to ticket N+1.
- The `ticket-review` skill exists (added in `f5f5244`), but nothing requires a requirement-to-test table for it to check.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **A table in each ticket: "Requirement (spec NFR id / standard required-test row) → test name"**, filled at ticket time and checked by `ticket-review` and at code review. Plus **one generic IT**: for every `@RequestMapping` handler not marked public in the security config, a request without a token gets 401. It enumerates `RequestMappingHandlerMapping`, so new endpoints are covered automatically. | The table fixes the lossy step. The generic IT deletes a whole error class and removes the per-endpoint 401 boilerplate. | The table adds a few lines per ticket |
| B | The table only | No new test infra | The 401 gap stays review-only |
| C | Generic 401 IT only | Pure automation | The bigger cluster (NFRs) stays unaddressed |
| D | Also mandate a review after each ticket rather than at the end of the feature | Catches repeats early | A process cost on every ticket. Prefer letting the table carry the lessons. |

## Recommendation

**A.** Skip D as a rule: suggest it as a habit, not a standard. Where the public-endpoint list comes from (`ApiSecurity` permitAll matchers) is checked at implementation. If they can't be read reliably, the IT keeps an explicit allowlist of public paths, which is itself a useful review artefact.

## Proposed doc changes

`specs.md` / `issue-tracker.md` ticket template; `testing.md` Required tests (the 401 test becomes "(auto: SecuredEndpointsIT)").

## Answer

Option A (accepted 2026-12-04, round 1). Each ticket has a "Requirement (spec NFR / standard required-test row) → test name" table, checked by `ticket-review` and code review. Add one generic IT asserting 401 without a token for every secured handler mapping, with an explicit allowlist of public paths if the security config can't be read reliably. Per-ticket review stays a habit, not a rule.
Rationale: fixes the lossy ticket step (largest cluster) and removes the 401 error class.
