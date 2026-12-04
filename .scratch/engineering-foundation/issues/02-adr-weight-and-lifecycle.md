# 02 · When a decision needs an ADR, and how ADRs are superseded

Type: grilling
Status: resolved
Blocked by: none (foundational)

## Question

Does every standard change and every module edge need its own ADR? How is an ADR marked as superseded? Must a decision and the docs it changes land in one commit?

## Evidence

- `CLAUDE.md:35`: "Changing any standard requires a new ADR … that supersedes the old decision." `architecture.md:38`: a new module edge MUST have a new ADR.
- S-14: ADR-0019, 0024, 0034 and 0035 each amend a word or a row of a standard. S-15: ADR-0022, 0025 and 0033 are one-line module edges.
- S-05 and the audit's "outdated" section: all 35 ADRs are `Accepted`. No `Superseded` status exists, so the supersede chain lives only in prose. ADR-0019 and ADR-0022 cite deleted open-decision numbers.
- S-07: ADR-0035 edited merged CREATE migrations in place. "Merged" is undefined.
- Retro lesson 7 / cluster G (0029, 0042, 0043, 0053, 0073, 0078): docs were updated in a different commit from the decision, so drift was found later by review.
- Retro lesson 5: ADR-0035 (plural tables) is a convention flip that several authors violated first. A cheap ADR process did not prevent that; a clearer rule would have.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **ADR only for a decision with a real rejected alternative or a lasting trade-off.** A small amendment (a renamed code, a value, a one-line edge with a rationale) edits the standard directly in the commit that makes the change, and the commit message says why. ADRs get `Status: Accepted / Superseded by NNNN`. The decision, the standard, the spec and the ticket change in the same commit. | Removes about a third of ADR overhead. Fixes drift at its source. | Needs judgement about "real alternative". Reviewers must check it. |
| B | Keep an ADR for every change. Add only the status convention and the same-commit rule. | Full history in one place | Keeps the overhead the audit measured. The one-line ADRs add no information over `git log`. |
| C | Drop ADRs. Standards plus git history only. | Least process | Loses the rationale for big calls (0001, 0007, 0008, 0029), which is exactly what ADRs are for. |

## Recommendation

**A.** Same-commit rule: "a decision commit updates every doc it invalidates", checked in review. Existing one-line ADRs stay as history; nothing is rewritten. Module edges: see ticket 04, which removes the per-edge ADR in favour of a declared, machine-checked edge.

## Proposed doc changes (Phase 3)

- CLAUDE.md:35 reworded.
- `architecture.md:38` (per ticket 04).
- An ADR template/status line. Mark ADRs superseded so far (for example 0034/0035 relations) with `Superseded by`.

## Answer

Option A (accepted 2026-12-04, round 1). Write an ADR only for a decision with a real rejected alternative or a lasting trade-off. A small amendment edits the standard directly in the commit that makes it, and the commit message gives the reason. ADR status is `Accepted` / `Superseded by NNNN`. A decision commit updates every doc it invalidates (standard, ADR, spec, ticket). Existing ADRs are not rewritten.
Rationale: removes overhead for one-line ADRs and fixes docs drift at its source (retro cluster G).
