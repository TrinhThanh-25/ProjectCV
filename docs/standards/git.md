# Git standards

## Branching

- GitHub Flow. `main` is always deployable.
- Work happens on short-lived branches named `feat/...`, `fix/...` or `chore/...`, merged through a PR.
- **Protection on `main`** is a GitHub setting the repository can't show. The intended setting: no direct pushes, PR required, the CI checks in [delivery.md](delivery.md#pr-pipeline-github-actions) required, linear history, no force-push. *(review)*

## Parallel work

- Each parallel session or line of work runs in its own git worktree, never in a shared checkout. *(review)*
- **ADR numbers:** a new ADR is drafted as `docs/adr/draft-<slug>.md` and takes the next free number when its branch merges into the base branch. The merge renames the file and fixes every reference to it ([ADR-0036](../adr/0036-documentation-governance.md)). *(review)*
- **Migration versions** are timestamps ([persistence.md](persistence.md#migrations)) and **error-log files** are named by timestamp ([error-log README](../error-log/README.md)), so neither collides.

## Commits and PR titles

- Commit messages and PR titles follow Conventional Commits. *(auto: commitlint on the PR title in CI check 8, and on each commit message in the lefthook commit-msg hook)*
- **Scope:** the module name when the change belongs to one module (`feat(order): split checkout into per-shop orders`). Leave it out when it belongs to none (build, CI, tooling, repository docs): `build: add the CI skeleton`. Bot titles use `deps` (Dependabot) and `main` (release-please). See [ADR-0023](../adr/0023-commit-scopes-outside-modules.md). *(auto: commitlint `scope-enum`)*
- **Types:** `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`. *(auto: commitlint `type-enum`)*
- **Breaking API changes** are marked with `!` or a `BREAKING CHANGE:` footer. *(review)*
- A commit that makes a decision updates every document the decision invalidates ([standards README](README.md#changing-a-standard)).

## Merging and releases

- Squash merge only. The PR title becomes the commit on `main`. This is a GitHub setting the repository can't show. *(review)*
- release-please creates SemVer tags (`v1.4.0`) and maintains `CHANGELOG.md` from the Conventional Commits. *(config: `.github/workflows/release-please.yml`)*

## Repository hygiene

- `.gitattributes` sets `* text=auto eol=lf`. *(config: `.gitattributes`)*
- A lefthook pre-commit hook runs `spotless:apply` and gitleaks. *(config: `lefthook.yml`)*

## PR checklist

The checklist is [CLAUDE.md "Done means"](../../CLAUDE.md#done-means). The PR template (`.github/pull_request_template.md`) copies it. Change both together.
