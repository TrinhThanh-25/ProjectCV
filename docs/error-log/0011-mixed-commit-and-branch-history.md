# 0011 — Branch history mixed features: a docs commit changed runtime config, and the branch name broke git.md

- **Date/time found:** 2026-11-30 23:05 (+07:00)
- **Date/time resolved:** 2026-12-01 00:00 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** repository / git history (no single module)
- **Related issue / spec:** `.scratch/accounts-and-auth/`, `.scratch/email-verification-and-reset/`, `.scratch/google-sign-in/`, `.scratch/admin-user-management/`
- **Related commits:**
  - Introduced by:
    - `1b098a9` docs(user): add email verification, reset and Google sign-in specs
    - the branch `wip/linux-handoff` (old head `9fbc7e3`, kept as local tag `backup/wip-linux-handoff`)
  - Fixed by: the history rewrite onto `feat/accounts-and-auth`, especially:
    - `75a68e9` docs(user): renumber the accounts-and-auth tickets and update the spec
    - `ca51b72` docs: add the error log rule to CLAUDE.md
    - `816e506` feat(platform): delete completed event publications
    - `143460b` docs(user): point error log entries at the rewritten commits
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
The two-axis code review found three problems with how the work was recorded:
1. **One commit did six unrelated things.** `1b098a9` was typed `docs(user)`, but it:
   - renumbered the accounts-and-auth tickets and rewrote that spec;
   - added the email-verification-and-reset spec, with ADR-0026;
   - added the Google sign-in spec, with ADR-0028;
   - added admin wording to CONTEXT.md;
   - added the error-log rule to CLAUDE.md;
   - changed runtime config: `spring.modulith.events.completion-mode: delete` in `application.yml`.
2. **Order made no sense.** Earlier commits relied on the renumbering, which came later. `e9e8627` "point SessionsIT at issue 05 after renumbering" came before the renumbering itself, and `251203e` covered "issue 01 platform auth plumbing", which didn't exist yet.
3. **Branch name.** `wip/linux-handoff` breaks git.md#branching, which allows only `feat/…`, `fix/…` or `chore/…`.

## Evidence
- **Logs:** n/a
- **Failing test or command:** the review's Spec axis: "Commit `1b098a9` is a docs commit … but it changes runtime config … It changes runtime behaviour without a test". The hidden test failure this caused is error 0005.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** `git show --stat 1b098a9`, 36 files:

```text
 .scratch/accounts-and-auth/issues/*            (renumbered 01–07 → 01–09)
 .scratch/accounts-and-auth/spec.md             | 321 +++---
 .scratch/email-verification-and-reset/**       (new)
 .scratch/google-sign-in/**                     (new)
 CLAUDE.md                                      |  12 +
 CONTEXT.md                                     |  17 +-
 docs/adr/0026-email-secrets-travel-in-events.md
 docs/adr/0028-google-sign-in-by-id-token-exchange.md
 docs/standards/architecture.md                 |   2 +-
 docs/standards/security.md                     |  26 +-
 src/main/resources/application.yml             |   2 +
```

## Root cause
- **Trigger:** several specs were written in one sitting, and the auth spec was revised along the way. Everything was committed together at the end of the session.
- **Underlying cause:** the commit type was chosen by the bulk of the change (docs) and not by its most dangerous part (config). That skipped the `verify` a non-docs change gets. The `wip/` name came from treating the branch as a temporary handoff, not a branch headed for a PR.

## Risks it brings
- A runtime change hidden in a docs commit escapes review and testing. Here it left `verify` red (error 0005).
- Mixed commits can't be reverted, cherry-picked or bisected cleanly. Reverting the email spec would also have reverted the auth ticket numbers.
- With squash merge, the PR title alone describes `main`'s commit, so a mislabelled mix hides runtime changes in the changelog that release-please generates.
- Rewriting history changes every SHA. Any document quoting SHAs (the error log) goes stale.

## How we solved it
- Rebuilt the history on `feat/accounts-and-auth` from `08db8f2`. You asked for this: move the other features later, delete nothing.
  - **Auth work first:** `b5322e5`, then the renumbering split out of `1b098a9` (`75a68e9`, with only the auth parts of CONTEXT.md and security.md), then the auth tests and fixes.
  - **Then** the error-log rule (`ca51b72`), the error 0002 updates, ADR-0027, and the review fixes.
  - **Later features last:**
    - addresses;
    - email verification (spec and ADR-0026), then the runtime change on its own as `feat(platform): delete completed event publications`, then its test fix (`62aedbd`);
    - Google sign-in (spec and ADR-0028);
    - admin, which now carries its own CONTEXT.md rows.
- Checked that nothing was lost: `git diff backup/wip-linux-handoff HEAD` shows only the review fixes. Every spec, ADR and doc is byte-identical.
- Updated error-log entries 0001 and 0003 to the new SHAs and branch (`143460b`).
- Pushed `feat/accounts-and-auth`, deleted the remote `wip/linux-handoff` (after confirming it equalled the backup tag), and opened PR #7.

## Code before
```text
# git log (old wip/linux-handoff, oldest first)
0053c55 feat(user): add accounts and auth
251203e test(platform): cover the remaining auth plumbing test criteria   # relies on ticket 01 from 1b098a9
e9e8627 test(user): point SessionsIT at issue 05 after renumbering        # renumbering not done yet
…
1b098a9 docs(user): add email verification, reset and Google sign-in specs  # six concerns, incl. application.yml
33498c6 docs(user): add the admin user management spec and tickets
```

## Code after
```text
# git log (feat/accounts-and-auth, oldest first, abridged)
b5322e5 feat(user): add accounts and auth
75a68e9 docs(user): renumber the accounts-and-auth tickets and update the spec
…auth tests and fixes, error log, standards, review fixes…
b34743c docs(user): add the addresses spec and tickets
f2b5fc3 docs(user): add the email verification and reset spec and tickets
816e506 feat(platform): delete completed event publications
62aedbd fix(platform): expect completed event publications to be deleted
f463732 docs(user): add the Google sign-in spec and tickets
4a5b912 docs(user): add the admin user management spec and tickets
```

## Prevention / lessons
- One concern per commit. Its type comes from the riskiest file it touches: anything under `src/` or any `application*.yml` is never `docs`.
- Commit a spec's renumbering before the commits that cite the new numbers.
- Name a branch `feat/`, `fix/` or `chore/` from the start, even for a handoff between machines.
- After rewriting history, search the docs for the old SHAs (`grep -rn <sha> docs/`) and update them in the same push.

## Verification
- `git diff backup/wip-linux-handoff HEAD` shows only the intended fixes.
- `./mvnw verify` on the rewritten head passes: 186 unit tests and 89 integration tests.
- PR #7: checks 1–6 and 8, and SonarCloud, pass. Job 7 is blocked by error 0007, which is unrelated.
