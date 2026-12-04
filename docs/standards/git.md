# Git standards

## Branching

- GitHub Flow. `main` is always deployable.
- Work happens on short-lived branches named `feat/...`, `fix/...` or `chore/...`, merged through a PR.
- **Protection on `main`:** *(config: GitHub branch protection, not visible in the repository)*
  - no direct pushes
  - PR required
  - all CI checks must pass
  - linear history
  - no force-push

## Parallel work

- Each parallel session or line of work runs in its own git worktree, never in a shared checkout. *(review)*
- **ADR numbers:** an ADR takes its number when its branch merges into the base branch. Before that, a branch may use the next free number, and the merge renumbers it on a collision and fixes every reference to it ([ADR-0036](../adr/0036-documentation-governance.md)). *(review)*
- **Migration versions** are timestamps ([persistence.md](persistence.md#migrations)) and **error-log files** are named by timestamp ([error-log README](../error-log/README.md)), so neither collides.

## Commits and PR titles

- Commit messages and PR titles follow Conventional Commits, with the module name as scope: `feat(order): split checkout into per-shop orders`. *(auto: commitlint on the PR title in CI check 8, and on each commit message in the lefthook commit-msg hook)*
- **Scope:** the module name when the change belongs to one module. Leave it out when it belongs to none (build, CI, tooling, repository docs): `build: add the CI skeleton`. Bot titles use `deps` (Dependabot) and `main` (release-please). See [ADR-0023](../adr/0023-commit-scopes-outside-modules.md). *(auto: commitlint `scope-enum`)*
- **Types:** `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`. *(auto: commitlint `type-enum`)*
- **Breaking API changes** are marked with `!` or a `BREAKING CHANGE:` footer. *(review)*
- A commit that makes a decision updates every document the decision invalidates ([standards README](README.md#changing-a-standard)).

## Merging and releases

- Squash merge only. The PR title becomes the commit on `main`. *(config: GitHub settings, not visible in the repository)*
- release-please creates SemVer tags (`v1.4.0`) and maintains `CHANGELOG.md` from the Conventional Commits. *(config: `.github/workflows/release-please.yml`)*

## Repository hygiene

- `.gitattributes` sets `* text=auto eol=lf`. *(config: `.gitattributes`)*
- A lefthook pre-commit hook runs `spotless:apply` and gitleaks. *(config: `lefthook.yml`)*

## PR checklist

The checklist is [CLAUDE.md "Done means"](../../CLAUDE.md#done-means). The PR template (`.github/pull_request_template.md`) copies it. Change both together.
