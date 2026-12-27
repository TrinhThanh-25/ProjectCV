# 03 · Rules about things that do not exist yet

Type: grilling
Status: resolved
Blocked by: none (foundational)

## Question

The standards were written before the code. How should they treat rules about unbuilt modules and infrastructure?

## Evidence

- S-06: the standards mandate Caddy, SSM, ECR, OIDC deploy, CloudWatch, Prometheus, ShedLock-at-scale, a Dockerfile, a deploy health gate and SonarQube. None of them exist (no `Dockerfile`, no deploy workflow, and the Sonar step in `pr.yml:70` only runs `if: env.SONAR_TOKEN != ''`).
- A-02: 5 of 17 modules exist (`shared`, `platform`, `user`, `media`, `notification`). The module table's edges for `order`, `catalog`, `storefront` and the others have never met code. Even `user → media` (avatar) has no code edge yet.
- S-24: `delivery.md:15` says "all eight checks are required", while `pr.yml` says some checks are vacuous until a later skeleton PR.
- S-03: `(config)` rules with no config (virtual threads, Caddy limits, headers).

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Two states per rule section: in force / planned.** Each standard puts its unbuilt-infra rules under a `## Planned` heading (non-binding design intent). The module table marks unbuilt modules "planned". A rule moves up when the thing is built, in the same commit. | Keeps the design thinking. Makes clear what an agent must obey today. Cheap. | Planned sections can rot. The mitigation is that they are touched only when that thing is built. |
| B | Delete rules about unbuilt things and rewrite them when built | Standards describe only reality | Loses decisions already argued (for example checkout in `order` calling `payment` synchronously, ADR-0007). They would be re-litigated later. |
| C | Keep as is (all MUST) | No work | Agents and reviewers can't tell aspirational from enforced. This is the source of S-02/S-03/S-24. |

## Recommendation

**A.** ADRs for unbuilt modules (0003, 0004, 0007, 0014–0017) stay Accepted: they are decisions, not rules. Only the standards' wording changes. Business-rule open items move to feature specs (ticket 07).

## Answer

Option A (accepted 2026-12-04, round 1). Rules about unbuilt modules and infrastructure move under a non-binding `## Planned` heading per standard. The module table marks unbuilt modules as planned. A rule moves to in force in the commit that builds the thing. ADRs for unbuilt modules stay Accepted.
Rationale: keeps the design intent while making clear what binds today.
