# Decide where the rebuild lives in this repo

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

How does the rebuilt backend (root package `com.trinhthanh.marketplace`) sit relative to the legacy code in this repository?

Options to weigh include replacing legacy `src/` in place, a side-by-side source tree while legacy stays readable, or a fresh branch / history. Also decide the fate of the legacy artefacts the rebuild would otherwise inherit: legacy docs in `docs/`, the root `*.log` files, `TODOlist.md`, `.github/workflows/{deploy,docker,test}.yml`, `compose.*.yml`, `Dockerfile`, `nginx.conf`, `postman/`, `data-collector/`, `scripts/`, `tools/`, `certs/`, and the committed `.env`. The legacy reference must stay available until the inventory and dispositions no longer need it.

Fact from [Verify the approved stack works together](03-verify-stack-compatibility.md): `.gitignore:117` `/docs/` ignores the whole `docs/` folder, so `docs/standards/` and `docs/adr/` can't be committed today. Decide how the ignore rule and the legacy docs in `docs/` are handled.

## Answer

The rebuild replaces legacy in place on `main`. Legacy is frozen on its own branch.

- **The legacy reference is frozen on a branch.** The current working tree (including the uncommitted legacy WIP the inventory was read from) is committed to branch `legacy/reference` and tagged `legacy-snapshot`. It is never merged to `main`, and both are pushed to `origin`. Read it with `git show legacy-snapshot:<path>` or a sibling `git worktree` outside the build. The inventory's `J/` and `M/` paths resolve on that branch.
- **The rebuild replaces legacy in place.** `com.trinhthanh.marketplace` owns the repository root as a single Maven module on `main`, and the existing history stays. The first bootstrap PR is a `chore` that removes legacy from `main`. It's sequenced in [Define the project bootstrap requirements](06-define-bootstrap-requirements.md).
- **`docs/` rule:** `/docs/` is dropped from `.gitignore`. `docs/standards/`, `docs/adr/` and `docs/agents/` are committed on `main`. The legacy docs in `docs/` live only on the frozen branch and are deleted from `main`'s working tree.
- **Other artefacts:**
  - **Frozen branch only** (force-added there, removed from `main`): `src/`, `pom.xml`, `TODOlist.md`, `postman/*.postman_collection.json`, `scripts/`, `tools/`, `data-collector/` (source only, no `dataset/` or `__pycache__`), `.github/workflows/{deploy,docker,test}.yml`, `Dockerfile`, `compose.dev.yml`, `compose.prod.yml` and `nginx.conf`. Bootstrap recreates CI, Docker, Compose and Caddy from `delivery.md`.
  - **Discarded, kept nowhere in git:** root `*.log` (legacy test-run output) and `target/`.
  - **Local only, never committed on any branch:** `.env` and `certs/`. The rebuild ships `.env.example`.
  - **Committed on `main`:** `CLAUDE.md`, `CONTEXT.md`, `docs/standards`, `docs/adr`, `docs/agents` and `.scratch/`. `.claude/` stays local.
- **Timing:** the snapshot is taken now. The removal from `main` is the first step of bootstrap.
- **For [ticket 15](15-decide-public-repo-for-sonarqube.md):** no `.env` was ever committed here, so that premise is void. Before going public, ticket 15 must still review `legacy/reference` (postman collections, data-collector, scripts) and the pre-`33bbb35` history and `../../.git-projectcv-backup`.
- **For [ticket 14](14-decide-openapi-spec-location.md):** with `/docs/` no longer ignored, any path under `docs/` can hold the spec.

## Comments

Repository facts checked 2026-11-29, before grilling:

- **Git root is `Backend/demo`.** Remote `origin` is `TrinhThanh-25/ProjectCV`. `main` is level with `origin/main` at `91148d2`, with 57 commits. Other branches: `version-1`, `research/stack-compatibility` (local only) and `worktree-agent-a9f181d604e13b31e`.
- **Most of the legacy reference isn't committed.** The working tree has 171 modified, 59 deleted and 95 untracked paths against `HEAD`, mostly legacy `src/` (230 tracked files changed: +2176 / −5673). New packages like `auth/application/` and `auth/oauth2/service/` exist only on disk. The inventory was read from this working tree. Any option that replaces `src/` must snapshot it first, or the reference is lost.
- **`CLAUDE.md`, `CONTEXT.md`, `.scratch/` and `.claude/` are untracked.** They aren't ignored either. `docs/standards/`, `docs/adr/` and `docs/agents/` can't be committed because of `.gitignore:117` `/docs/`.
- **No `.env` has ever been committed here.** `git log --all` shows no `.env` path. The ticket's "committed `.env`" premise doesn't hold for this repository. The `.env` on disk is ignored (`.gitignore:8` `*.env`). `certs/README.md` was added in `093656d` and removed in `f167e5e`.
- **Artefacts that are ignored, not tracked:** all root `*.log`, `TODOlist.md`, `postman/`, `docs/`, `compose.dev.yml`, `nginx.conf`, `certs/`, and most of `data-collector/`. `scripts/` and `tools/` are untracked, not ignored.
- **Legacy artefacts that are tracked:** `.github/workflows/{deploy,docker,test}.yml`, `Dockerfile`, `compose.prod.yml`, `pom.xml` and `src/`.
- **History needs a check before ticket 15.** `33bbb35 chore(git): reconcile backend repository root` suggests the history was rebuilt from the earlier monorepo. `../../.git-projectcv-backup` exists outside this repo and hasn't been inspected.
- **`.gitattributes` doesn't match `git.md`.** It lists per-extension rules, not `* text=auto eol=lf`. This belongs to bootstrap, not here.

Grilling log (2026-11-29), one question at a time, all user-approved:

1. Preserve the legacy WIP: **commit it to a frozen branch**.
2. Placement: **replace in place on `main`**, as a single Maven module, keeping history.
3. `docs/` rule: **drop it**. Commit the standards, ADRs and agents docs. The legacy docs go to the frozen branch only.
4. Artefact disposition: **approved as proposed**.
5. Frozen branch: **push to `origin` with a tag**.
6. Timing: **snapshot now, remove at bootstrap**.

Snapshot taken 2026-11-29: commit `961828b` (parent `91148d2`, 819 files) on `legacy/reference`, annotated tag `legacy-snapshot`. Both are pushed to `origin`. It was built with a temporary index, so `main`'s branch, index and working tree are untouched.
- **Excluded:** `.env`, `certs/`, `*.log`, `target/`, `data-collector/{dataset,.chrome-crawler-profile,.test-runs,.pytest_cache,__pycache__}`, and `docs/{standards,adr,agents,research}`.
- **For ticket 15:** the postman collection contains demo seed credentials (`demo_user` with a demo password).
- (2026-11-29) Correction from [Decide whether the repository goes public for SonarQube Cloud](15-decide-public-repo-for-sonarqube.md): the legacy refs stay readable, but from a separate **private** repository. `legacy/reference`, `legacy-snapshot` and `version-1` are deleted from `origin` before the repository goes public (ADR-0021). History on `main` is still kept, as decided here.
