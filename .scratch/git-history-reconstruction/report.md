# Git history reconstruction: report

Status: **built and verified, waiting for your approval.** Nothing was renamed, pushed, force-pushed or opened as a PR. `main`, the existing worktrees, `claude/fix-*`, `ticket-4-default-address`, `backup/wip-linux-handoff` and `src/main/resources/application-local.yml` were not touched.

## 1. State before and after

| | Before | After |
|---|---|---|
| Branch | `feat/accounts-and-auth` (local and remote) | `recon/feat/marketplace-foundation` (temporary name) |
| HEAD | `3179a5740553c404b67ff771c87a3ae56ea39784` | C1, the docs commit on top of `cb459b5dee7f0287645af09e538dfba9b8f645d3` (the integration tip before C1); read its SHA with `git rev-parse recon/feat/marketplace-foundation` |
| Tree | `3222b48da1c684846e99ba91b4b214cec69f6099` | `098335bfdef83b8655d146ba32b799a47f7074f1` (before C1) |
| Commits `08db8f2..HEAD` | 138 (132 non-merge, 6 merge) | 64 (57 non-merge, 7 merge), plus C1 |
| Tracked paths | 719 | 699 + `.scratch/git-history-reconstruction/**` |

`feat/profile-and-avatar` (unmerged, forks from the last merge): `cc9a345cb8d043f49d10591b324cc7680a5f1fad`, tree `dfe5ffd032dcdb2537d173499ceb26f0830fee88`.

## 2. Backups

- Annotated tag `backup/feat-accounts-and-auth-20261205` at `3179a57`.
- Bundle `~/Downloads/ProjectCV-before-reconstruction-20261205.bundle` (`git bundle create --all`), checked with `git bundle verify`: "The bundle records a complete history".
- `.scratch/standards-review/**` (9 files) was copied out before anything else. It is not committed anywhere. It is still tracked, unchanged, in the main checkout, which was never switched, so nothing needs restoring yet. If you switch the main checkout to the rebuilt branch, copy it out first (plan section 13) and compare with `sha256sum` against the blobs of `3179a57`.

## 3. Graph (first-parent of the integration branch)

```
a2f5174 Merge chore/engineering-foundation: standards, quality gates and shared test support
3136a9d Merge feat/accounts-and-auth: register, login, refresh, Sessions, lockout, password change, rate limits and cleanup
f1e68f3 Merge feat/email-verification-and-reset: Verification codes, Password reset, the notification module and cleanup
a5c0726 Merge feat/admin-user-management: Suspension, Admin bootstrap, user list and detail
58fd288 Merge feat/google-sign-in: sign in and link by Google ID token
beee529 Merge feat/media-upload: upload slots, Confirm, MediaApi and cleanup of unconfirmed Images
cb459b5 Merge feat/addresses: save, edit, cap, default and checkout lookup of Addresses
```

Each feature branch forked from the integration tip after the previous merge and was merged with `--no-ff`. Branches (temporary `recon/` names, final names without the prefix): `chore/engineering-foundation`, `feat/accounts-and-auth`, `feat/email-verification-and-reset`, `feat/admin-user-management`, `feat/google-sign-in`, `feat/media-upload`, `feat/addresses`, `feat/profile-and-avatar` (not merged).

Original graph for comparison: 211 commits reachable, 138 in `08db8f2..3179a57`; `b5322e5` (104 files) held all of accounts-and-auth, five features were interleaved commit by commit between 12-01 and 12-04, and 6 merge commits carried conflict resolutions.

## 4. Per-feature history (ticket level)

### `chore/engineering-foundation` (9 commits, merged in `a2f5174`)

- `f6c5821` docs: initialize the engineering-foundation plan and tickets
- `d913273` docs: adopt the engineering standards
- `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones
- `ef38d1a` build: adopt the quality-gate stack
- `80dfa86` build: generate the error-log index
- `946461f` feat(platform): delete completed event publications
- `39373a1` test(platform): add the shared integration-test support
- `fa60c13` docs: add the ticket-review skill
- `391cf9b` docs: log the historical foundation and repository errors

### `feat/accounts-and-auth` (11 commits, merged in `3136a9d`)

- `1d36d98` docs(user): initialize the accounts-and-auth specification and tickets
- `cfd6cd8` feat(platform): add the authentication plumbing
- `bf75ced` feat(user): register a User
- `cf0dde1` feat(user): sign in with email and password
- `ec2b8a7` feat(user): rotate Refresh tokens and detect reuse
- `ea47d55` feat(user): sign out and list Sessions
- `9ab2b42` feat(user): lock an account after repeated failed logins
- `85bf9d8` feat(user): change a password
- `349747e` feat(user): rate-limit the auth endpoints
- `f6c340f` feat(user): clean up expired Sessions daily
- `30dc340` docs(user): log the historical accounts-and-auth errors

### `feat/email-verification-and-reset` (7 commits, merged in `f1e68f3`)

- `498bd12` docs(user): initialize the email-verification-and-reset specification and tickets
- `1cd2908` feat(user): send a Verification code at register and verify it
- `7d71689` feat(user): ask for a new Verification code within the send limits
- `9106d7a` feat(user): reset a password with a Reset link
- `b4b6f7b` feat(notification): keep a Recipient directory of registered Users
- `b1ca6cc` feat(user): clean up expired Verification codes and Reset links daily
- `8d85b05` docs(user): log the historical email-verification and reset errors

### `feat/admin-user-management` (7 commits, merged in `a5c0726`)

- `3297ac8` docs(user): initialize the admin-user-management specification and tickets
- `a80fb7b` feat(user): suspend and reinstate a User
- `c05572b` feat(user): grant ADMIN to verified Users on the configured list
- `91fc83a` feat(user): list and search Users for an Admin
- `7bef34b` feat(user): show one User's detail to an Admin
- `ea414ae` feat(user): refuse Password reset for a suspended User
- `3e7962e` docs(user): log the historical admin-user-management errors

### `feat/google-sign-in` (6 commits, merged in `58fd288`)

- `9d06176` docs(user): initialize the google-sign-in specification and tickets
- `8bc617a` feat(user): sign in with a Google ID token
- `5e316aa` feat(user): link a Google sign-in to the User with the same email
- `5fdfec0` test(user): cover Google-only Users changing and resetting a password
- `173eb1e` feat(user): rate-limit Google sign-in and answer a key outage
- `4a8bfd7` docs(user): log the historical google-sign-in errors

### `feat/media-upload` (10 commits, merged in `beee529`)

- `ce9e655` docs(media): initialize the media-upload specification and tickets
- `846dbe3` feat(media): process images with libvips through vips-ffm
- `e176919` feat(media): request an upload slot and PUT to it
- `ba4cecc` feat(media): confirm an Image and serve its public URLs
- `b649c9f` test(media): cover Confirm failures and another User's Image
- `247801f` feat(media): add MediaApi.requireUsable
- `135c384` feat(media): repeat and concurrent Confirm, and the processing cap
- `88b6f70` feat(media): discard unconfirmed Images after 24 hours
- `21e5477` feat(media): rate-limit upload slots and cap PENDING Images
- `33263e8` docs(media): log the historical media-upload errors

### `feat/addresses` (7 commits, merged in `cb459b5`)

- `6c2bc14` docs(user): initialize the addresses specification and tickets
- `c5eeae4` feat(user): save and list a User's Addresses
- `8e80387` feat(user): read, edit and delete an Address
- `488d424` feat(user): cap a User at 10 Addresses
- `a415847` feat(user): choose the Default address
- `8e97531` feat(user): look up an Address for checkout
- `9be881f` docs(user): log the historical addresses errors

### `feat/profile-and-avatar` (unmerged)

- `cc9a345` docs(user): initialize the profile-and-avatar specification and tickets (spec and 10 tickets, nothing implemented)

## 5. Error log

All 95 original entries are present, byte-identical, split across the docs commits of their features (foundation 16, accounts 8, email 18, admin 14, google 8, media 21, addresses 10). The index is regenerated in each of those commits (`java scripts/ErrorLogIndex.java --check` passes at the tip). Old SHAs inside entries are unchanged (decision D2); `commit-map.md` resolves them.

Decision D3, fix commits without an entry (no new entry written for any; the policy asks for one only for a real failure or a verified review error that reached a merged branch):
- `046f6e1` (OpenAPI 202/204 docs), `7f8fb33` and `d7a7185` (Location header), `50b5ac9`, `8b6634e` (refactors), `bd5537a` (N+1 guard tests): standards alignment or added tests, no failure: no entry.
- `63ddfdd` (issuer required under prod): hardening in unmerged work: no entry.
- `333f3d5` (`sizeBytes` beyond int gave MALFORMED_REQUEST instead of VALIDATION_FAILED): **borderline**. It was a spec mismatch pinned by `UploadSlotIT` before merge. I did not log it; overrule if you want an entry.

Open findings (0002, 0031, 0037-0043, 0045-0048, 0052-0055, 0069-0072) keep their status; nothing was fixed.

## 6. Final-tree difference report

`git diff 3179a57 <integration tip>` shows only: `.scratch/profile-and-avatar/**` absent (11 files, on the profile branch, blob-identical), `.scratch/standards-review/**` absent (9 files). All other 699 paths are blob-identical with the same mode. `CONTEXT.md` is identical: the four profile glossary rows (Profile, Avatar, Email change, Pending email) were put in the media docs commit instead of the profile commit, so that the file matches without merging the profile branch (deviation from plan section 6). The `.scratch/git-history-reconstruction/**` folder is not committed yet (see 8).

## 7. Verification actually run

Commands: `./mvnw -B -ntp -Dit.test=OpenApiDriftIT -Djacoco.skip=true verify` (unit tests, analysers incl. SpotBugs, drift IT) on every non-merge commit that changes build input; `./mvnw verify` on every merge. Run on the FINAL rewritten SHAs by `scratchpad/verify_all.sh` in a second worktree: 65 of 65 entries rc=0. Docs-only commits were not built (no build input changed). Merge results (unit / IT): M1 165/32, M2 196/95, M3 214/151, M4 214/223, M5 236/270, M6 260/326 before a fix and 260/374 final merge, P0 tip 260/374. Earlier, per-stage runs of the same checks were done while generating each commit (before a whitespace-only rewrite).
- `OpenApiDriftIT` drift existed at two media commits; fixed in place (`git rebase --exec`), no trailing fix-up.
- `filter-branch` rewrites (tree-filter and msg-filter) removed 4 stray blank lines left by the generator, moved the profile glossary rows, and fixed one commit message. They changed SHAs only; the verify run above is on the final SHAs.
- Not run: CI-only checks (gitleaks, dependency review, Trivy, commitlint, nightly PIT); commit messages were not linted by commitlint (not installed); (C1 is made and `./mvnw verify` was run at its HEAD; see the chat reply for the result.)
- Surefire prints `[ERROR] Surefire is going to kill self fork JVM` after tests; the build still succeeds.

## 8. Unfinished, and what to do next

1. Done (C1): `docs: record the git history reconstruction` on `recon/feat/marketplace-foundation` with `.scratch/git-history-reconstruction/{plan,original-history,commit-map,report}.md` (all four exist in this worktree, untracked). Use the `Co-Authored-By: Claude Opus 5.5` trailer and `Ticket:`-less body. Then run `./mvnw verify` on that HEAD and check `git diff 3179a57 HEAD` shows only the allowed differences.
2. Update section 1's "after" row with the C1 SHA once it exists.
3. Remove the temporary worktree `.claude/worktrees/git-history-reconstruction-verify` (`git worktree remove --force`), after you have read the results.
4. Wait for your approval before: renaming `recon/*` branches, moving the original `feat/accounts-and-auth` to its backup name, pushing with `--force-with-lease`, or opening PRs. Landing on `main` (P1) is undecided: `main` already holds `b5322e5..1091f81` through PR #7.

## 9. Deviations and known limits

- Some behaviour lands earlier than its ticket because the final code cannot be split finer: Confirm's repeat and gone paths are in media ticket 03, not 06 (06 adds the processing cap and the tests); `registerWhileSignedIn` and `loginTokenWorksOnMeRoutes` tests moved to accounts ticket 05 (they use `/me/sessions`); `DatabaseCleanupIT` moved from the foundation to accounts ticket 02; `SecuredEndpointsIT` appears at email ticket 04; `SecurityContextAuditorAware` is in the A1 commit (belongs to ticket 02).
- Intermediate shared classes (for example `AccountService.signIn`, `changePassword`, `AddressService.create`) use small `else` variants that are not in the final code.
- Migrations arrive out of version order (admin `...1000` after email `...1200`; google `...1600` after admin `...1700`; media `...1500` after google). Fresh databases are fine; a long-lived one would need `outOfOrder`.
- Forward links: standards and the foundation tickets link to ADRs, specs and tickets added later; `.scratch/email-verification-and-reset/issues/01-...` is cited in the foundation test-support commit before the folder exists.
- Merge commit author dates are those of the feature (the foundation merge is 12-05, accounts 11-30), so first-parent dates are not monotonic.

## 10. Backup, replacement, publishing, rollback

Rollback at any point: `git switch feat/accounts-and-auth` (untouched); `git worktree remove --force .claude/worktrees/git-history-reconstruction` (and the `-verify` one); delete `recon/*` branches. Full restore: `git clone ~/Downloads/ProjectCV-before-reconstruction-20261205.bundle`. Replacement (only after approval): rename the old branch to its backup name, rename `recon/feat/marketplace-foundation` to the chosen final name, then `git push --force-with-lease`. Helper material (templates, scripts, notes) is in the session scratchpad `.../scratchpad/gen`, `NOTES.md`, `verifyall.log` and will not survive; the committed artefacts are the branches and these files.

## 11. Commands for a new session to re-check

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
git diff --name-status 3179a57 recon/feat/marketplace-foundation   # expect 20 deletions only
git ls-tree -r recon/feat/marketplace-foundation | wc -l            # 699
java scripts/ErrorLogIndex.java --check
./mvnw verify
```
