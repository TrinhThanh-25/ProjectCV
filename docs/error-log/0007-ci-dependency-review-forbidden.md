# 0007 — CI dependency review fails with 403: the repository's Dependency graph is off

- **Date/time found:** 2026-12-01 00:05 (+07:00). The same failure was on PR #6 on 2026-11-29 and went unnoticed.
- **Date/time resolved:** 2026-12-01 00:25 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** CI / job 7 "Secrets and dependency scan (gitleaks, dependency review, Trivy)"
- **Related issue / spec:** none
- **Related commits:**
  - Introduced by: `189cc6d` build: add the build, analysers and CI skeleton (adds `actions/dependency-review-action` to `.github/workflows/pr.yml`)
  - Fixed by: no commit. The fix was a repository setting (Dependency graph and Dependabot alerts enabled on 2026-12-01).
- **Related branch / PR:** [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7) (run 46469150145); also [PR #6](https://github.com/TrinhThanh-25/ProjectCV/pull/6) (run 46288002185)

## What occurred
On PR #7, the Auto-fix monitor reported one failing check: job 7. Every other check passed, including SonarCloud. The job stops at the dependency review step, so the Trivy scan that follows never runs.

```text
##[group]Run actions/dependency-review-action@v5.0.1
with:
  fail-on-severity: high
##[error]Forbidden - https://docs.github.com/rest/dependency-graph/dependency-review#get-a-diff-of-the-dependencies-between-commits
```

## Evidence
- **Logs:** see above, from `gh run view 46469150145 --job 142025969051 --log-failed`.
- **Failing test or command:** `gh pr checks 7`:
  - `7 · Secrets and dependency scan … fail 13s`
  - checks 1–6 and 8, and SonarCloud: pass
- **Same step on PR #6:** run 46288002185 failed in the step "Dependency review (Dependabot alerts on the PR's changes)" (from `gh api …/runs/46288002185/jobs`).
- **API probes:**
  - `gh api repos/TrinhThanh-25/ProjectCV/dependency-graph/compare/08db8f2...4a5b912` returns `{"message":"Forbidden","status":"403"}`.
  - `gh api -i repos/TrinhThanh-25/ProjectCV/vulnerability-alerts` returns `HTTP/2.0 404 Not Found`, which means Dependabot alerts are disabled.
  - `gh repo view --json visibility` returns `PUBLIC`.
- **Database state:** n/a
- **Request / response:** see API probes.
- **Screenshots / files:** n/a

## Root cause
- **Trigger:** any pull request. The step runs only on `pull_request` events.
- **Underlying cause:** the dependency review API reads the repository's dependency graph, and the **Dependency graph** feature is off in the repository's settings. The action is right and the repo is public, so the feature is free; it just isn't enabled. PR #6 failed the same way, but its failure was put down to other causes at the time.

## Risks it brings
- Every PR fails CI, and `main`'s branch protection needs every check green. PRs can't merge without an admin override, and overrides become a habit.
- Trivy runs after the failing step, so no PR has had a Trivy vulnerability, secret or misconfiguration scan. Real findings would go unseen.
- Dependabot alerts are off too, so a known-vulnerable dependency on `main` raises nothing.

## How we solved it
- You turned on **Dependency graph** and **Dependabot alerts** in Settings → Advanced Security.
- The first try didn't save. A re-run of job 7 (job 142034137915) failed with the same 403, and the API still showed the feature off: the SBOM endpoint and `vulnerability-alerts` both returned 404. You fixed the setting.
- Probed before the next re-run: `dependency-graph/compare/08db8f2...d90683f` returned 5 changes, and `vulnerability-alerts` returned `204 No Content`.
- Re-ran the failed job: `gh run rerun 46470938466 --repo TrinhThanh-25/ProjectCV --failed`.
- Rejected alternative: making the step non-blocking (`continue-on-error: true`). That weakens a security gate and changes CI, which delivery.md leaves to you.

## Code before
```yaml
# file: .github/workflows/pr.yml (unchanged; the fix is a repository setting)
      - name: Dependency review (Dependabot alerts on the PR's changes)
        if: github.event_name == 'pull_request'
        uses: actions/dependency-review-action@v5.0.1
        with:
          fail-on-severity: high
```

## Code after
```text
No code change. GitHub → Settings → Advanced Security → Dependency graph: Enabled; Dependabot alerts: Enabled.
Check it took effect: gh api -i repos/TrinhThanh-25/ProjectCV/vulnerability-alerts  → 204 (404 means off)
```

## Prevention / lessons
- A required check that fails on infrastructure, not code, must be fixed at once and not explained away. PR #6's red job 7 was the first warning.
- When CI uses a GitHub feature (dependency graph, code scanning, environments), record that setting in delivery.md next to the workflow, so a new or forked repository is set up the same way.
- Order the job's steps so an infrastructure failure doesn't hide other scans, or split them, so a dependency-review outage doesn't stop Trivy. That is a workflow change for you to decide.

## Verification
- Run 46470938466, job 142039654007 (PR #7, head `d90683f`): **pass**. It is the first PR on which the whole job has run.
  - gitleaks: "no leaks found".
  - Dependency review: "did not detect any vulnerable packages with severity level \"high\" or higher".
  - Trivy: `pom.xml`, 0 vulnerabilities. It also noted that Trivy 0.76.2 is out (CI pins 0.70.0); that is an update to consider, not a finding.
- All PR #7 checks are green.
