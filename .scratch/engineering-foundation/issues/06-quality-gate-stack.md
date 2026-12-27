# 06 · Coverage and static-analysis stack

Type: grilling
Status: resolved
Blocked by: 01, 03

## Question

Which coverage and static-analysis gates do the standards require?

## Evidence

- S-16: `testing.md:70-71` and `code-quality.md:18` require JaCoCo 80/70 **and** SonarQube 80% coverage with <3% duplication **and** nightly PIT.
- **Verified:** JaCoCo is wired in `pom.xml:379-453`. The Sonar step (`pr.yml:69-75`) runs only if the `SONAR_TOKEN` secret exists, which can't be verified from the repo. `nightly-pit.yml` exists.
- Overlap between Error Prone/NullAway, SpotBugs + FindSecBugs, and Sonar.
- Retro: no error-log entry was caught by Sonar or PIT. Analyser finds came from Error Prone/NullAway/SpotBugs (0008, 0049, 0056).

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **One coverage gate: JaCoCo in `verify`.** Error Prone/NullAway and SpotBugs stay. Sonar is removed from the standards (delete the dormant CI step or move it under Planned). PIT stays nightly and informational, not a standard. | One number, enforced locally and in CI. No external account needed. | Loses Sonar's duplication and hotspot dashboards. For a solo project these have not caught anything yet. |
| B | A, but keep Sonar as optional/planned | Keeps the door open | Dormant config lingers |
| C | Keep all three | Belt and braces | Triple gate, two of them unverifiable today |

## Recommendation

**A.** If you already have a SonarCloud project you use, B. Your answer decides that, since only you know whether the secret is set.

## Answer

Option A (accepted 2026-12-04, round 2). JaCoCo in `verify` is the only coverage gate. Error Prone/NullAway and SpotBugs + FindSecBugs stay. SonarQube is removed from the standards and from the dormant `pr.yml` step. PIT stays nightly as information, not a standard. The "<3% duplication" rule is dropped with Sonar.
Rationale: one enforced number. Neither Sonar nor PIT ever caught a logged error.

Follow-up (2026-12-04): ADR-0021 made the repo public for the free Sonar tier. With Sonar dropped, the user decided the **repository stays public**. Record this in the new quality-gate ADR.
