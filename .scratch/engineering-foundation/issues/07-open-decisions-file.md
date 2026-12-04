# 07 · The open-decisions list

Type: grilling
Status: resolved
Blocked by: 03

## Question

What belongs in `open-decisions.md`, and how are items identified?

## Evidence

- **Verified:** items run 4, 5, 7, 8, 9, 10, 12. Numbers 1–3, 6 and 11 were deleted when resolved. ADR-0019:7 cites "open decision 2" and ADR-0022:21 cites "open decision 6": both references dangle (S-05).
- S-04: item 5 (rate limits) partly overlaps `security.md` (the auth values are already there). Items 4 and 9 (seller registration) only block a feature not yet started.
- Item 12 is business rules, and the file itself says they belong in feature specs.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Keep the file for engineering decisions only, with stable IDs that are never reused** (for example `OD-04`). A resolved item becomes one line, "OD-04 → decided in X", instead of being deleted. Business rules (item 12) move to the relevant feature's spec as open questions. | Agents still get a "stop and ask" list. References stop dangling. | The file grows slowly with resolved one-liners |
| B | Delete the file. Each open decision becomes a ticket in `.scratch/` | One tracker | Agents lose the single "stop and ask" list that CLAUDE.md points to |
| C | Leave as is | – | Dangling refs stay |

## Recommendation

**A.** Fix the two dangling refs in ADR-0019 and ADR-0022 by pointing them at where each item was decided (Phase 3 can find that through `git log -S`). None of the open items themselves needs deciding now: each blocks only unbuilt work.

## Answer

Option A (accepted 2026-12-04, round 2). The file holds engineering decisions only, with stable never-reused IDs (`OD-04`, …). A resolved item becomes a one-line pointer. Business rules (item 12) move to their feature specs as open questions. Fix the dangling refs in ADR-0019:7 and ADR-0022:21. No open item is decided now.
Rationale: keeps the agents' "stop and ask" list without dangling references.
