# ADR-0023: Commit scopes outside the module names

- Status: Accepted
- Date: 2026-11-29

## Context
`git.md` says commit messages and PR titles use the module name as scope, checked by commitlint on the PR title. Some changes belong to no module: build, CI and repository hygiene (the bootstrap PRs), Dependabot's dependency bumps, and release-please's release PRs. Those tools write their own titles: Dependabot uses `build(deps): …` and `ci(deps): …`, and release-please uses `chore(main): release x.y.z`. With module names only, commitlint would reject them, and a change that touches no module would have to invent a scope.

## Decision
- The scope is the module name when a change belongs to one module.
- The scope is left out when a change belongs to no module, such as build, CI, tooling or repository docs (`build: add the CI skeleton`).
- Two non-module scopes are allowed for bot-written titles:
  - `deps` for Dependabot;
  - `main` for release-please.
- commitlint's `scope-enum` lists the module names plus `deps` and `main`.

## Rejected alternatives
- **Module names only:** rejects every Dependabot and release-please PR, unless both bots are reconfigured. A module-less change would need a made-up scope.
- **Free-form scopes:** typos and ad-hoc scopes would stop matching the module table.
