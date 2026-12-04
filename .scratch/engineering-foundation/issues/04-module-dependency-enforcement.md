# 04 · Enforcing the module dependency table

Type: grilling
Status: resolved
Blocked by: 02, 03

## Question

What is the single source of truth for allowed module edges, and what checks it?

## Evidence

- **Verified (Phase 2):** every `@ApplicationModule` in `src/main/**/package-info.java` is bare (`id`, `displayName`). None declares `allowedDependencies`. `shared` is `Type.OPEN`.
- A-09: `ModularityTest` therefore proves only acyclicity and no `internal` access across modules. A new `media → user` or `user → notification` import would pass the build.
- A-02: actual graph `notification → user → platform → shared`, `media → platform`. The table also claims `user → media`, which has no code yet.
- S-15: ADR-0022, 0025 and 0033 exist only to add one edge each. `architecture.md:38` requires an ADR per edge.
- S-10: the dependency rules are repeated in architecture.md, ADR-0001, ADR-0012 and testing.md.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **`allowedDependencies` in each module's `package-info.java` is the source of truth.** `architecture.md` keeps the table for humans (with a one-line rationale per edge), and adding an edge changes both in one commit. No ADR unless the edge is a real design choice (ticket 02). | One line per module. Modulith verifies it in the existing fast `ModularityTest`. Turns the headline rule from review-only into a build failure. | The table and the annotations can disagree. Review catches it, because both live in the same diff. |
| B | A, and keep an ADR per edge | Same enforcement | Keeps ADR overhead for one-liners |
| C | Generate the check from the markdown table (a test parses `architecture.md`) | Truly single source | Parsing markdown in a test is brittle and clever. Overengineering. |
| D | Keep review-only | No work | The strongest gap Phase 1 found stays open |

## Recommendation

**A**, declared only for the 5 existing modules (a planned module gets its line when it is created, per ticket 03). Allow `shared` implicitly, since it is OPEN, and allow `platform`'s exposed interfaces explicitly. `user → media` is not declared until avatar code exists. Also fix S-17 here: in module tests, `platform` is infrastructure and is used for real, not mocked.

## Answer

Option A (accepted 2026-12-04, round 2). `allowedDependencies` in each module's `package-info.java` is the source of truth, checked by the existing `ModularityTest`. `architecture.md` keeps the table with a one-line rationale per edge, and both change in one commit. No ADR per edge (per 02). Declared only for the 5 existing modules. `user → media` is not declared until avatar code exists. `testing.md`: module tests use `platform` for real, mock only other modules' `*Api`.
Rationale: turns the headline dependency rule from review-only into a build failure at one line per module.
