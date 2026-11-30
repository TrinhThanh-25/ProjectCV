# 0007 — CI dependency review fails with 403: the repository's Dependency graph is off

- **Date/time found:** 2026-12-01 00:05 (+07:00). The same failure was on PR #6 on 2026-11-29 and went unnoticed.
- **Date/time resolved:** not resolved
- **Status:** open
- **Severity:** medium
- **Module / feature:** CI / job 7 "Secrets and dependency scan (gitleaks, dependency review, Trivy)"
- **Related issue / spec:** none
- **Related commits:**
  - Introduced by: `189cc6d` build: add the build, analysers and CI skeleton (adds `actions/dependency-review-action` to `.github/workflows/pr.yml`)
  - Fixed by: none yet. It needs a repository setting, not a commit.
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
Not yet solved. You are turning on **Dependency graph** (and Dependabot alerts) in Settings → Advanced Security, then re-running the failed job:

```bash
gh run rerun 46469150145 --repo TrinhThanh-25/ProjectCV --failed
```

- Rejected alternative: making the step non-blocking (`continue-on-error: true`). That weakens a security gate and changes CI, which delivery.md leaves to you.
- When the re-run is green, update this entry to `Status: resolved` with the run ID and any Trivy findings.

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
```

## Prevention / lessons
- A required check that fails on infrastructure, not code, must be fixed at once and not explained away. PR #6's red job 7 was the first warning.
- When CI uses a GitHub feature (dependency graph, code scanning, environments), record that setting in delivery.md next to the workflow, so a new or forked repository is set up the same way.
- Order the job's steps so an infrastructure failure doesn't hide other scans, or split them, so a dependency-review outage doesn't stop Trivy. That is a workflow change for you to decide.

## Verification
- Pending: the re-run of job 7 on PR #7 after the setting is enabled.
