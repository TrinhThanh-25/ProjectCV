# 11 · What goes in the error log

Type: grilling
Status: resolved
Blocked by: none

## Question

The CLAUDE.md rule makes every review step log every error it finds, each with a full 10-section entry. Is that the right scope for a record you want to re-read and learn from?

## Evidence

- S-19 and retro §4 "cost of the log itself": 79 entries. About 55 came from review because the rule (`f5f5244`) obliges it. About 40 are `low`. 21 are open, some probably already fixed but not updated.
- Only 2 entries are high-severity behaviour bugs. Most review entries are test gaps and conformance issues that were fixed in the same branch before merge.
- The retro could still extract strong lessons from them. Clusters B and D only became visible *because* review findings were logged.
- This log is **your personal learning record** (CLAUDE.md "Error log rule"). Its value is yours to judge.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Keep logging review findings, but with a short entry for review findings** (what / root cause / fix / lesson, 4 sections) **and the full template only for real failures** (build, test, runtime, or a bug that reached a merged branch). | Keeps the cluster data the retro needed, at a fraction of the writing cost. | Two entry shapes |
| B | Log only real failures. Review findings go in the PR description. | Much smaller log | Loses exactly the data that revealed clusters B and D |
| C | Keep as is | Maximum detail | High cost per review. Open-status staleness grows. |

## Recommendation

**A**, plus a one-time hygiene task: re-verify the 21 open entries and close the ones already fixed (batch ticket 15). Your preference overrides here: if you want the full template everywhere for your re-reading, choose C and keep only the hygiene task.

## Answer

Option A (accepted 2026-12-04, round 1). Review findings get a short 4-section entry (what / root cause / fix / lesson). The full template is only for real failures (build, test, runtime, or a bug that reached a merged branch). Includes the one-time hygiene: re-verify and close the open entries that are already fixed.
Rationale: keeps the cluster data the retro relied on, at lower cost per review.
