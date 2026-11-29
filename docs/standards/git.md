# Git standards

## Branching

- GitHub Flow. `main` is always deployable.
- Work happens on short-lived branches named `feat/...`, `fix/...` or `chore/...`, merged through a PR.
- **Protection on `main`:** *(config: GitHub branch protection)*
  - no direct pushes
  - PR required
  - all CI checks must pass
  - linear history
  - no force-push

## Commits and PR titles

- Commit messages and PR titles follow Conventional Commits, with the module name as scope: `feat(order): split checkout into per-shop orders`. *(auto: commitlint on the PR title in CI)*
- **Scope:** the module name when the change belongs to one module. Leave it out when it belongs to none (build, CI, tooling, repository docs): `build: add the CI skeleton`. Bot titles use `deps` (Dependabot) and `main` (release-please). See [ADR-0023](../adr/0023-commit-scopes-outside-modules.md). *(auto: commitlint `scope-enum`)*
- **Types:** `feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`.
- **Breaking API changes** are marked with `!` or a `BREAKING CHANGE:` footer.

## Merging and releases

- Squash merge only. The PR title becomes the commit on `main`. *(config)*
- release-please creates SemVer tags (`v1.4.0`) and maintains `CHANGELOG.md` from the Conventional Commits. *(auto)*

## Repository hygiene

- `.gitattributes` sets `* text=auto eol=lf`. *(config)*
- A lefthook pre-commit hook runs `spotless:apply` and gitleaks. *(config)*

## PR checklist

The PR template carries this checklist:
- Tests added or updated (see [testing.md](testing.md#required-tests)).
- Schema change shipped as a new Flyway migration (see [persistence.md](persistence.md#migrations)).
- OpenAPI spec regenerated if the API changed.
- ADR added for any architectural decision.
