# 01 · What an enforcement tag means, and fixing CLAUDE.md's "no checks configured"

Type: grilling
Status: resolved
Blocked by: none (foundational)

## Question

How should `(auto: …)`, `(config)` and `(review)` tags relate to reality, and what should CLAUDE.md say about the automated checks?

## Evidence

- **Verified (Phase 2):** `CLAUDE.md:16` says "None of the automated checks are configured yet … treat it as *(review)*". That is false. `pom.xml` configures Error Prone and NullAway at ERROR with `-Werror`, plus Spotless, SpotBugs, the JaCoCo gate (0.80/0.70), Failsafe and PIT. `.github/workflows/pr.yml` runs 8 jobs. `lefthook.yml` and `commitlint.config.mjs` exist. `ArchitectureRulesTest` (rules 01–20, layered, naming), `ModularityTest` and `TestNamingConventionTest` exist. `./mvnw -o test` passes: 228 tests in 37 classes.
- S-01 (the false line), S-02 (`(auto)` with no check: error-code prefix test, audience path prefixes, N+1 guard existence, several suffix rules), S-03 (`(config)` with no config: virtual threads, Caddy, security headers, request size), S-11 (SHOULD/MAY undefined; vague terms such as "heavy read endpoint" and "hot spot").
- A-01: the `(auto: ArchUnit)` tags overstate coverage, because suffix predicates miss helper classes.
- Retro §5 anti-overengineering note: misses repeat on `(review)` rules (clusters A, B, G).
- Tag counts: `(auto` appears 54 times, `(config` 23 times across `docs/standards/`.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Tags state what is true today.** Each `(auto: X)` names the real check (test class or plugin). A rule with no check becomes `(review)`. The CLAUDE.md line becomes "checks that exist are binding; a rule whose tag says (review) is checked by a human". | Tags are trustworthy again. One small sweep. Agents stop ignoring ArchUnit and NullAway. | You lose the "we intend to automate this" signal (ticket 03 covers that). |
| B | A, plus a `(planned: tool)` tag for intended automation | Keeps the intent | A third state to keep accurate. Drifts the same way `(auto)` did. |
| C | Remove tags entirely and let the build speak | Nothing to drift | Readers can't tell which rules a human must check. Rejected by the retro evidence that review-only rules are the ones missed. |

## Recommendation

**A.** Name the check in the tag, for example `(auto: ArchitectureRulesTest.rule13)`, so a reader can find it and a removed check shows as a dangling name. No meta-test that tags match tests: that is overengineering for 12 files. Also define SHOULD once in CLAUDE.md (it already is) and delete or define the vague terms from S-11 during the Phase 3 sweep.

## Proposed doc changes (Phase 3)

- CLAUDE.md "How to read the standards": replace line 16.
- Every standard: retag per option A.

## Answer

Option A (accepted 2026-12-04, round 1). A tag states what is true today. `(auto: …)` names the real check (test class/rule or plugin). A rule with no check is `(review)`. No `(planned)` tag. Replace CLAUDE.md:16 with: the checks that exist are binding, and `(review)` rules are checked by a human. Vague terms (S-11) are defined or deleted in the Phase 3 sweep.
Rationale: trustworthy tags. Review-only rules are where misses repeat, so readers must see which rules they are.
