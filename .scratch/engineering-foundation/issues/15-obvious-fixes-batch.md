# 15 · Obvious fixes: one-shot approval

Type: task
Status: resolved
Blocked by: none for approval. Exact wording in Phase 3 follows 01 and 02.

These are factual corrections or consolidations with no real alternative. Approve or strike items as a batch.

| # | Fix | Source |
|---|---|---|
| 1 | Remove the false "no automated checks configured" line from CLAUDE.md (wording per ticket 01) | S-01 (verified) |
| 2 | `architecture.md` rule 19 states the real rule: "only `platform` reads `SecurityContextHolder`; others use `CurrentUser`" | S-08 |
| 3 | `security.md:52` `identity.user_role` → `identity.user_roles` (ADR-0035) | S-09 |
| 4 | `persistence.md:16`: define "merged" as "merged into `main`" (feature-branch edits before then are allowed, matching what ADR-0035 did) | S-07 |
| 5 | `testing.md:8`: module-integration tests mock other modules' `*Api` but use `platform` for real | S-17 |
| 6 | `concurrency.md`: list `review` creation as an idempotency-store user (ADR-0022). `platform` owns the store. | S-18 |
| 7 | `api.md:43`: drop the hard-coded "14 in all". `api.md:80`: drop the `IllegalArgumentException` backstop (implementation detail). | S-22, S-21 |
| 8 | `delivery.md`: describe the current CI state accurately (which checks are live; branch-protection settings recorded as text, since they can't be verified from the repo) | S-24, retro 0007 |
| 9 | ADR-0006 "token family" → **Session** per CONTEXT.md (terminology note, not a rewrite) | audit "outdated" |
| 10 | Each rule stated once: one owner file, others link (constructor injection, `@Transactional` placement, layer table, Lombok entity policy, OpenAPI drift, PR checklist, error-code rules) | S-10, S-23 |
| 11 | Define or delete the vague terms: "heavy read endpoint", "hot path/hot spot", "designated repository components", "contended write path" (this one per ticket 08) | S-11 |
| 12 | Link the legacy-vs-standards boundary from the standards index (keep it in CLAUDE.md) | S-25 |
| 13 | Error-log hygiene: re-verify the 21 `open` entries against `4a1e42c`/`fc89c35`/`7003373` and later, and close the fixed ones. Note in the README that 0057–0059 were never committed. | retro §1, §6 |
| 14 | Maven Enforcer `requireJavaVersion 25` | retro 0006 (also in ticket 14) |
| 15 | Retag `(config)` rules whose config doesn't exist (virtual threads, request size, headers, Caddy) per tickets 01 and 03 | S-03 |

**Rejected audit recommendation:** S-20 proposed removing `docs/agents/domain.md` / `triage-labels.md` as generic templates. Keep them: the installed Matt Pocock skills (`wayfinder`, `grill-with-docs`, triage) read them. The audit thought those skills were absent from the repo, but they are plugin skills.

## Answer

All 15 items approved (2026-12-04, round 1), plus the rejection of S-20 (keep `docs/agents/*`). Wording follows tickets 01 and 02.
