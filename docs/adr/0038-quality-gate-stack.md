# ADR-0038: JaCoCo is the only coverage gate; SonarQube Cloud is dropped

- Status: Accepted
- Date: 2026-12-04
- Amends: ADR-0021, whose reason for a public repository was SonarQube Cloud's free tier.

## Context
testing.md and code-quality.md required three gates: JaCoCo (80% line, 70% branch) in `./mvnw verify`, a SonarQube Cloud quality gate (80% coverage, under 3% duplication) as a required PR check, and nightly PIT mutation testing. The Sonar step in `pr.yml` runs only when a `SONAR_TOKEN` secret exists. Error Prone with NullAway and SpotBugs with FindSecBugs already fail the build on bug and security patterns. Of the 79 error-log entries, the analyser finds came from Error Prone, NullAway and SpotBugs (0008, 0049, 0056); none came from Sonar or PIT.

## Decision
- JaCoCo in `./mvnw verify` is the only coverage gate.
- Error Prone with NullAway, and SpotBugs with FindSecBugs, stay.
- SonarQube Cloud is removed from the standards and from `pr.yml`. The duplication rule goes with it.
- PIT keeps running nightly for information. It is not a gate and no rule depends on it.
- The repository stays public. ADR-0021's other decisions (legacy refs in a private repository, no history rewrite, `noreply` emails) are unchanged.

## Rejected alternatives
- **Keep Sonar as an optional or planned check:** dormant configuration lingers, and a gate nobody can verify from the repository is the kind of tag ADR-0036 removes.
- **Keep all three gates:** two of them cannot be verified from the repository today, and none has caught a logged error.

## Consequences
- One coverage number, enforced the same way locally and in CI. No external account is needed.
- Sonar's duplication and hotspot dashboards are lost.
- Removing the dormant Sonar step from `pr.yml` is engineering-foundation Phase 4 work.
