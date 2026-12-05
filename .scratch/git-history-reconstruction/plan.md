# Git history reconstruction plan

Status: **D1–D4 decided; profile-and-avatar stays unmerged and standards-review is not committed (user, 2026-12-05). Waiting for the go to execute.**

**Permitted final-tree differences from `3179a57`** (on `feat/marketplace-foundation`):
1. Added: `.scratch/git-history-reconstruction/**`.
2. Absent: `.scratch/profile-and-avatar/**` (11 files). It is blob-identical on the unmerged `feat/profile-and-avatar`.
3. Absent: `.scratch/standards-review/**` (9 files). Not committed by user decision, preserved untracked on disk and in the backup.
4. Added: new error-log entries and their index rows, only where D3 requires them.

All other 699 tracked paths must be blob-identical, with the same mode. No ref, branch, tag, worktree or file outside this folder has been changed.
Written 2026-12-05. The command-generated evidence is in [original-history.md](original-history.md).

## 1. Original history analysis

### Recorded state (immutable source of truth)

| Item | Value |
|---|---|
| Local `feat/accounts-and-auth` HEAD | `3179a5740553c404b67ff771c87a3ae56ea39784` |
| Remote `feat/accounts-and-auth` (from `git ls-remote`) | `3179a57…` (the same commit) |
| HEAD tree | `3222b48da1c684846e99ba91b4b214cec69f6099` |
| Remote `main` | `92adebbcb4d68dcfe95258ebf122306e9674067c` (merge of PR #7) |
| Working tree | clean. Ignored and untracked: `src/main/resources/application-local.yml` (local secrets, never touched), `target/`, `.claude/worktrees/` |
| Commits `08db8f2..HEAD` | 138 (132 non-merge, 6 merge). 211 commits are reachable from HEAD |
| Tree change `08db8f2..HEAD` | 606 paths: 540 added, 62 modified, 3 deleted, 1 rename (git's guess: `shared/mapping/package-info` → `media/internal/package-info`. In reality the first was deleted and the second added) |

The local `origin/*` remote-tracking refs are stale. The only fetch refspec is for the deleted `wip/linux-handoff` branch, so `git fetch` fails. Every remote SHA in this plan comes from `git ls-remote`.

### Shape of the history

1. **Already on `main` (pre-base):** `chore/build-and-ci` (PR #1), `chore/shared` (PR #2), `chore/platform` (PR #3), Dependabot (PR #5, #6). These came in through merge commits.
2. **`b5322e5` feat(user): add accounts and auth** has 104 files, +4665/−103. It holds all nine accounts tickets, the platform auth plumbing, the spec, seven old-numbered tickets, ADR-0025 and standards edits. Its parent is `08db8f2`.
3. **`75a68e9`…`1091f81`** (27 commits) hold test top-ups, fixes, refactors and error log 0001–0011 for accounts-and-auth. They also add the specs for addresses, email-verification, Google and admin, plus event-publication deletion. **PR #7 merged this range into `main` as a merge commit (`92adebb`). `b5322e5` is therefore already on `main`.**
4. **`9ff2c5e`…`3bb875e`** (37 commits, 2026-12-01) interleave five features commit by commit: addresses, email-verification, admin, media and Google.
5. **`9ccc2bb`…`f5f5244`** add the profile-and-avatar spec, review error logs 0024–0048 and the ticket-review skill.
6. **`40c5a99`…`4f31ce5`** (12-04) are review-fix branches for email, Google, media, admin and addresses, plus the plural-table refactor (ADR-0035) that **edited five migrations in place**. They come with three back-merges.
7. **`e4af8c0`…`fe7c987`** (38 docs commits) are the engineering-foundation standards review. They rewrite every standard and add ADR-0036–0040.
8. **12-05:** specs/tickets fixes (`fb860ef`), the "Phase 4" code changes (`fc97f54`: MapStruct removed, timeouts, RaceSupport, SecuredEndpointsIT, ErrorLogIndex) and three review-fix branches (platform/media PR #8, user-module, tests/build/CI). These include the service-package split, `from` factories, given/when/then rewrites of every test, and table truncation between tests.

Every feature's code was rewritten after its first implementation: by the plural rename, Phase 4, the package split, factories, given/when/then and the race barrier. **No original commit can be cherry-picked to a final state.** The reconstruction derives intermediate states from the final tree (§8).

### Other refs (left untouched)

- Worktrees `docs/engineering-foundation` (`fe7c987`) and `claude/fix-*` ×4. All four are already merged into HEAD.
- `ticket-4-default-address` (`8526915`) is an unmerged, superseded attempt at addresses ticket 04. It is not in HEAD, so it is not reconstructed and stays as it is.
- The detached worktree at `/tmp/…/scratchpad/wt` (`8526915`) belongs to another session.
- Tag `backup/wip-linux-handoff`. Remote-only branches: `legacy/reference` and `release-please--branches--main`.
- PRs: #1–#3, #5–#8 are merged and #4 is closed. **No PR is open.** None is modified.

## 2. Reconstruction base

**Base: `08db8f2`** (the parent of `b5322e5`, and on `main` through PR #6).

- It is the last commit before any accounts-and-auth work. Splitting `b5322e5` needs a base before it.
- `merge-base(HEAD, main)` is `1091f81`. That point already contains `b5322e5` and 27 follow-ups, so it is not usable.
- Everything before the base is the build, shared kernel and platform skeleton, already merged to `main` through separate PRs. It is left as it is.
- PR #5 (Maven wrapper 3.10.2) is on `main` but not in HEAD. Following "do not merge from main", it is not brought in.

> **Consequence (decision P1, §12):** the reconstructed branch shares history with `main` only up to `08db8f2`. `main` keeps the original `b5322e5`…`1091f81` through `92adebb`. A later PR from `feat/marketplace-foundation` to `main` will conflict in every file PR #7 touched. git.md also requires a **squash** merge into `main`, which would flatten the feature merges there. The reconstructed history would then live on the integration branch and the feature branches, not on `main`. Nothing in this plan touches `main`. How to land on `main` is decided after you approve the final result.

## 3. Branches

Everything is built under a temporary `recon/` namespace, because `feat/accounts-and-auth` is taken (locally and on the remote). After final approval each branch is renamed to the name in the right-hand column.

| Temporary (build) | Final name | Content |
|---|---|---|
| `recon/feat/marketplace-foundation` | `feat/marketplace-foundation` | integration branch, starts at `08db8f2` |
| `recon/chore/engineering-foundation` | `chore/engineering-foundation` | standards, cross-cutting ADRs, quality gates, shared test infrastructure |
| `recon/feat/accounts-and-auth` | `feat/accounts-and-auth` (after the original is moved to its backup name) | 9 tickets |
| `recon/feat/email-verification-and-reset` | `feat/email-verification-and-reset` | 6 tickets |
| `recon/feat/admin-user-management` | `feat/admin-user-management` | 5 tickets |
| `recon/feat/google-sign-in` | `feat/google-sign-in` | 4 tickets |
| `recon/feat/media-upload` | `feat/media-upload` | 8 tickets |
| `recon/feat/addresses` | `feat/addresses` | 5 tickets |
| `recon/feat/profile-and-avatar` | `feat/profile-and-avatar` | spec and 10 tickets only. **Not merged** (user, 2026-12-05): it stays open as the feature branch and merges once its implementation and review are complete |

All the names follow git.md: `<type>/<slug>` with a Conventional Commit type.

## 4. Feature dependency graph

These dependencies are verified in the **final** code and specs, not just in the ticket text:

```
08db8f2 (build + shared + platform skeleton)
  └─ engineering-foundation
       └─ accounts-and-auth ............ roadmap step 1
            ├─ email-verification-and-reset   step 2 (needs accounts)
            │    └─ admin-user-management     step 3 (spec: blocked by steps 1 and 2; ticket 05 needs Password reset)
            │         └─ google-sign-in       step 19 (needs 1, 2 and 3; see below)
            ├─ media-upload                   step 4 (needs platform rate limits and auth only)
            ├─ addresses                      step 10 (needs accounts only)
            └─ profile-and-avatar (docs)      step 5 (spec references media, admin user detail and email change)
```

**Google sign-in cannot come before email verification or admin.** The final code depends on both:

- `service/google/GoogleAccountService.java:58,85` calls `AuthService.ensureNotSuspended`. That is admin ticket 01 (Suspension), migration `…1000__add_account_status`.
- `GoogleAccountService` marks the email verified (`markEmailVerified`, linking rule). That needs email-verification ticket 02, migration `…1200__add_email_verification`.
- Google ticket 03 (`GooglePasswordlessUserIT`) covers a Google-only User resetting a password. That is email-verification ticket 04.
- The spec says Google is roadmap step 19, and the email-verification spec defers "Google sign-in counting as verified (step 19)".

The requested order (Google 3rd) would mean writing a non-final Google implementation, which §6 forbids. **Proposed order: Google moves from 3rd to 5th, right after admin. Every other primary group keeps its requested relative order.** This is decision D1 in §12.

The shared test infrastructure has the same kind of inversion. The movable `TestClock` (email-verification ticket 01) is used by the **final** accounts tests `SessionCleanupIT` (ticket 09) and `Bucket4jRateLimiterTest` (ticket 01), and by `PlatformSchemaIT`. `RaceSupport` and `QueryCounter` (Phase 4 and review additions) are used by the final `RegisterAndLoginIT`, `RefreshIT`, `LoginLockoutIT` and `SessionsIT`. All of these go into the foundation as shared test infrastructure. Email-verification ticket 01 is then **already delivered by the foundation**: it gets no implementation commit, and the mapping records where it went.

## 5. Integration order (first-parent of `feat/marketplace-foundation`)

```
08db8f2
  M1 Merge chore/engineering-foundation
  M2 Merge feat/accounts-and-auth
  M3 Merge feat/email-verification-and-reset
  M4 Merge feat/admin-user-management
  M5 Merge feat/google-sign-in
  M6 Merge feat/media-upload
  M7 Merge feat/addresses
  C1 docs: record the git history reconstruction   (this folder)

feat/profile-and-avatar forks from M7 (the integration tip, so the media, admin and email specs it references exist)
and is NOT merged. There is no docs/standards-review branch (user, 2026-12-05).
```

Each feature branch starts at the integration tip after the previous merge, so every prerequisite is already in. Every merge is `git merge --no-ff` with a descriptive message ("Merge feat/addresses: save, edit, cap, default and checkout lookup of Addresses"). The history is linear, with no merges between unfinished branches. Addresses goes after media because it depends on nothing after accounts, and placing it there keeps the six primary groups contiguous. Profile-and-avatar forks after M7 because its spec references the media, admin and email-verification specs. It is left unmerged.

A true parallel graph is possible: addresses and media could fork right after M2 and merge later. It would need conflict resolution in `openapi.yaml`, `UserErrorCode`, `spotbugs-exclude.xml`, the error-log index and `CONTEXT.md` at merge time, which adds risk for little review value. Not proposed.

## 6. Commit sequences

Conventions for every reconstructed commit:

- The title follows git.md: the scope is the module, and no scope for repository-wide docs, build and CI.
- The body names the ticket (`Ticket: .scratch/<feature>/issues/NN-….md`).
- A **`Reconstructed-from:`** footer lists the original short SHAs folded into the commit, for traceability.
- The author is `TrinhThanh-25`, and the author date is the date of the main original commit. The committer date is the time of the rebuild.
- Trailer: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- `docs/api/openapi.yaml` is regenerated in every commit that changes the API, and the error-log index (`java scripts/ErrorLogIndex.java`) in every commit that adds an entry, so each commit passes its own drift checks.
- Specs, tickets, standards and ADRs enter **whole, at their final content**. That includes tickets already marked done and the specs' "Amended by …" notes, as §6 of the request asks. Forward links to documents added later are a known consequence (§11). `CONTEXT.md`, `pom.xml`, `application*.yml`, `.env.example`, `compose.yaml`, `spotbugs-exclude.xml`, `UserErrorCode`, entities and the other shared files are split **hunk by hunk** across the commits that need them.

### F: `chore/engineering-foundation`

| # | Commit | Content (final versions) | Folds |
|---|---|---|---|
| F1 | `docs: initialize the engineering-foundation plan and tickets` | `.scratch/engineering-foundation/{map,01..03}.md`, its 15 issues, the `.scratch/backend-rebuild` edits | `e4af8c0`, `fb860ef`(part) |
| F2 | `docs: adopt the engineering standards` | `docs/standards/*` (all, final, including the new `README.md` and `specs.md`), `CLAUDE.md`, `.github/pull_request_template.md`, `docs/agents/issue-tracker.md`, foundation hunks of `CONTEXT.md` | `87729a2 f919b52 ca51b72 f5f5244`(part), `744339f`…`5475949` (31 docs commits), `113b22f`(part), `fa750bc`(tags) |
| F3 | `docs: add the cross-cutting ADRs and amend the accepted ones` | ADR-0027, 0029, 0035–0040, `draft-accepted-actions-return-202`; amendments of 0005, 0006, 0009, 0012, 0015, 0019–0022 | `04ea7bf 27de0a8 856517b 50ce3aa`(ADR), `fa750bc`(0040), `8b6634e`(draft) |
| F4 | `build: adopt the quality-gate stack` | `pom.xml` (non-feature hunks: MapStruct removed, analyser, JaCoCo exclusion, PIT), deletion of the MapStruct toolchain files and `shared/mapping`, `.github/workflows/{pr,nightly-pit}.yml`, foundation hunks of `ArchitectureRulesTest`, `ModularityTest`, `spotbugs-exclude.xml` | `fc97f54`(part), `fa750bc`, `c923275`(part) |
| F5 | `build: generate the error-log index` | `scripts/ErrorLogIndex.java`, `docs/error-log/{README,TEMPLATE,TEMPLATE-REVIEW}.md` (index with no rows yet) | `c923275`, `e283a5e`, `d90683f`(README) |
| F6 | `feat(platform): delete completed event publications` | the platform config and test | `816e506 62aedbd` |
| F7 | `test(platform): add the shared integration-test support` | `IntegrationTest`, `DatabaseCleanupListener`/`IT`, `TestClock`/`ResetListener`/`IT`, `TestInfrastructure`(base hunks), `RaceSupport`, `QueryCounter`, Awaitility | `d286d1e` (= email ticket 01), `4bc2f1e 1a4c413 bd5537a 06a22e5 9e1b76d`(part), `c923275`(part) |
| F8 | `ci: …` / `refactor(shared): …` | only if the hunk analysis finds a foundation change outside F2–F7 (for example `e9aabf1` DomainException's default detail, if it does not depend on auth). Otherwise there is no commit | `e9aabf1` |
| F9 | `docs: add the ticket-review skill` | `.claude/skills/ticket-review/**` (`.scratch/standards-review/` is not committed, §6) | `f5f5244 61f26fe` |
| F10 | `docs: log the historical foundation and repository errors` | error log 0002, 0006, 0007, 0011, 0016, 20261204-2129-* ×7, 20261205-0900, -0910, -0930, -0940 | `efc8057 53f3e89 d90683f 1091f81 4588958 17eea47`(part) |

### A: `feat/accounts-and-auth` (splits `b5322e5`)

| # | Commit | Ticket | Main content | Folds |
|---|---|---|---|---|
| A0 | `docs(user): initialize the accounts-and-auth specification and tickets` | spec, 01–09 | `.scratch/accounts-and-auth/**`, ADR-0025, accounts hunks of `CONTEXT.md` | `b5322e5`(docs), `75a68e9`, `fb860ef`(part) |
| A1 | `feat(platform): add the authentication plumbing` | 01 | `JwtKeyRing`, `JwtAccessTokenIssuer`, `AccessTokenApi`/`Converter`, `StatelessApiSecurity`, `RateLimitApi` + `Bucket4jRateLimiter`, auditing, scheduler-lock config, `SessionId`, `CurrentUser`, `DomainException`, pom/yml hunks, platform tests, `AuthSupport`/`TestJwt*` | `b5322e5`(part) `1de4089 5f497c7 67d72ae a8c17ee e9aabf1 63ddfdd`, Phase 4 timeouts |
| A2 | `feat(user): register a User` | 02 | `user` module (package-info edges), `User`, `UserRepository`, `AccountService`, `PasswordService`, `AuthController.register`, `RegisterRequest`, `UserRegisteredEvent`, migration `V2026_11_30_1000__create_identity_schema` (one atomic file), `IdentityDb`, register tests | `b5322e5 f5dbb14 50ce3aa 8b6634e 33b85cf` … |
| A3 | `feat(user): sign in with email and password` | 03 | login, `TokenResponse`, `RefreshCookies`, `Session` creation | `8fa2878 f82d298` |
| A4 | `feat(user): rotate refresh tokens and detect reuse` | 04 | `RefreshToken`, `RefreshTokens`, `RefreshIT` | |
| A5 | `feat(user): sign out and list Sessions` | 05 | `SessionController`, `SessionQueryService`, `SessionsIT` | `e78f257 bd5537a`(part) |
| A6 | `feat(user): lock an account after repeated failed logins` | 06 | `LoginAttemptService`, migration `…1001__add_login_lockout` | `e6e6833` |
| A7 | `feat(user): change a password` | 07 | `PasswordController`, `ChangePasswordIT` | |
| A8 | `feat(user): rate-limit the auth endpoints` | 08 | `AuthRateLimit` (accounts hunks), `AuthRateLimitIT` | `a8c17ee` |
| A9 | `feat(user): clean up expired Sessions daily` | 09 | `SessionCleanupService`, `SessionCleanupIT` | `ea36b1d` |
| A10 | `docs(user): log the historical accounts-and-auth errors` | — | 0001, 0003, 0004, 0005, 0008, 0009, 0010, 20261205-1020 | `d90683f 143460b`… |

The commit list you gave is kept. One change: the titles follow the repository's sentence style ("register a User") rather than "implement registration". If the hunk analysis shows that a ticket cannot compile without part of a later one (for example `IssuedTokens` shared by 03 and 04), the shared part goes into the earlier ticket. No ticket is merged into another.

### E: `feat/email-verification-and-reset`

| # | Commit | Ticket | Folds |
|---|---|---|---|
| E0 | `docs(user): initialize the email-verification-and-reset specification and tickets` (+ ADR-0026, `draft-credential-rows-are-not-aggregate-roots`, CONTEXT hunks) | spec | `f2b5fc3 fb860ef 8b6634e`(draft) |
| — | ticket 01 (movable test clock) | 01 | delivered by F7. No commit |
| E1 | `feat(user): send a Verification code at register and verify it` | 02 | `e047bcb 50ce3aa 2d76615`(part) |
| E2 | `feat(user): ask for a new Verification code within the send limits` | 03 | `302698f 046f6e1 2d76615` |
| E3 | `feat(user): reset a password with a Reset link` | 04 | `f2e1bfc 2d76615 fb860ef`(PasswordResetTokenRaceIT) |
| E4 | `feat(notification): keep a Recipient directory of registered Users` | 05 | `8dec544 50b5ac9 40c5a99` |
| E5 | `feat(user): clean up expired Verification codes and Reset links daily` | 06 | `c9785df 2d76615` |
| E6 | `docs(user): log the historical email-verification and reset errors` | — | 0012, 0013, 0014, 0015, 0060–0072, 20261205-1034 |

### D: `feat/admin-user-management`

| # | Commit | Ticket | Folds |
|---|---|---|---|
| D0 | `docs(user): initialize the admin-user-management specification and tickets` (+ ADR-0034) | spec | `4a5b912 4a1e42c`(ADR) |
| D1 | `feat(user): suspend and reinstate a User` | 01 | `149c0be 4a1e42c 6b07a57`(login guard) |
| D2 | `feat(user): grant ADMIN to verified Users on the configured list` (+ `docs/runbooks/admin.md`) | 02 | `5bfa8b7 90721fa`(runbook) |
| D3 | `feat(user): list and search Users for an Admin` | 03 | `e15ecee 4a1e42c` |
| D4 | `feat(user): show one User's detail to an Admin` | 04 | `802c073 bd5537a` |
| D5 | `feat(user): refuse Password reset for a suspended User` | 05 | `65c8954 6b07a57`(Reset link guard) |
| D6 | `docs(user): log the historical admin-user-management errors` | — | 0020, 0021, 0024–0033, 0050, 20261205-0950 |

### G: `feat/google-sign-in`

| # | Commit | Ticket | Folds |
|---|---|---|---|
| G0 | `docs(user): initialize the google-sign-in specification and tickets` (+ ADR-0028) | spec | `f463732` |
| G1 | `feat(user): sign in with a Google ID token` | 01 | `36cf272 d01d4da 6b07a57`(Google guard) Phase 4 JWKS timeout |
| G2 | `feat(user): link a Google sign-in to the User with the same email` | 02 | `a1d5f5e 7166071 fc89c35` |
| G3 | `test(user): cover Google-only Users changing and resetting a password` | 03 (the ticket is tests only) | `6865be9` |
| G4 | `feat(user): rate-limit Google sign-in and answer a key outage` | 04 | `a8ab301` |
| G5 | `docs(user): log the historical google-sign-in errors` | — | 0022, 0023, 0051–0055, 20261205-1000 |

### M: `feat/media-upload`

| # | Commit | Ticket | Folds |
|---|---|---|---|
| M0 | `docs(media): initialize the media-upload specification and tickets` (+ ADR-0030–0033) | spec | `d6ae9e1` |
| M1 | `feat(media): process images with libvips through vips-ffm` | 01 | `9f0709d` |
| M2 | `feat(media): request an upload slot and PUT to it` | 02 | `348ea77 333f3d5 d7a7185` |
| M3 | `feat(media): confirm an Image and serve its public URLs` | 03 | `2f9a2b3` |
| M4 | `test(media): cover Confirm failures and another User's Image` | 04 | `3e7753f` |
| M5 | `feat(media): add MediaApi.requireUsable` | 05 | `a1d4a26 06a22e5` |
| M6 | `feat(media): repeat and concurrent Confirm, and the processing cap` | 06 | `079bb09 2a5e467` |
| M7 | `feat(media): discard unconfirmed Images after 24 hours` | 07 | `7a8570f 06a22e5` |
| M8 | `feat(media): rate-limit upload slots and cap PENDING Images` | 08 | `3bb875e` |
| M9 | `docs(media): log the historical media-upload errors` | — | 0017–0019, 0034–0049, 0056, 20261205-0920 |

### R: `feat/addresses`

| # | Commit | Ticket | Folds |
|---|---|---|---|
| R0 | `docs(user): initialize the addresses specification and tickets` | spec | `b34743c` |
| R1–R5 | save/list · read/edit/delete · cap · default · checkout lookup | 01–05 | `9ff2c5e fbc8b86 e27a986 c5dd206 a6fecea 7003373 7f8fb33 50ce3aa 8b6634e` |
| R6 | `docs(user): log the historical addresses errors` | — | 0073–0082 |

### P: `feat/profile-and-avatar` (not merged)

P0 `docs(user): initialize the profile-and-avatar specification and tickets` (`9ccc2bb fb860ef`). Nothing is implemented yet, so the branch holds this one commit. It forks from M7 and stays unmerged until its implementation and review are complete. That later work happens on this branch, not in this reconstruction.

### Not committed: `.scratch/standards-review/`

The user decided on 2026-12-05 that the standards-review material is not committed. No branch or commit contains `.scratch/standards-review/**`: all 9 files, including `decisions.md` and `phase-4-code-changes.md` (previously F9). Before the main checkout is switched to the rebuilt branch, the 9 files are copied out (§13), so they stay on disk as untracked files. They also stay in the original history (the backup tag and bundle). The original commits whose only content was these reports (`7f8fb33`(report part), `30a7261`, `3179a57`, `fe7c987`(part), `fb860ef`(unresolved-findings)) map to "not committed" in `commit-map.md`. Error-log entry `20261205-1020` (SpotBugs exclusions after the package split) is logged in A10 instead.

**Estimated totals:** about 67 commits (about 59 non-merge on merged branches plus P0, 7 merges and C1), against 138 originals.

## 7. Original-to-reconstructed mapping

The tables in §6 map every original commit. Merge commits `dbc71d7 630b8a4 4f31ce5 86d53f4 c050dc7 81f3745` are dropped: their resolutions are folded into the final content. Snapshot or bookkeeping commits `c923275 143460b 3d88148 10c276a 89ec9a1 c3fd6e5 db0dfa8` are folded into the docs/error-log commits. The execution report will hold the complete one-row-per-SHA table, checked by script so that all 138 SHAs appear exactly once.

## 8. Technique: derive intermediate states from the final tree

1. **Backups.** Create an annotated tag `backup/feat-accounts-and-auth-20261205` → `3179a57`, and a bundle `git bundle create ~/Downloads/ProjectCV-before-reconstruction-20261205.bundle --all`, checked with `git bundle verify`. Record the SHA of every ref.
2. Create an **isolated worktree** at `.claude/worktrees/git-history-reconstruction` on `recon/feat/marketplace-foundation` at `08db8f2`. The main checkout and the other worktrees are never touched.
3. **Hunk ownership.** Assign every hunk of `git diff 08db8f2 3179a57` to one reconstructed commit. Use the original commit that introduced the behaviour (`git log -L`, `git blame` on the final file) and the ticket text.
4. **Build each commit's tree.**
   - An owned file is restored whole: `git checkout 3179a57 -- <path>`.
   - A shared file is written as the final file **minus** the hunks owned by later commits. Each intermediate version is a strict subset of the final file, so no obsolete code is written.
5. **Check each commit.** Run `spotless:check`, compile with Error Prone, NullAway and SpotBugs, run `./mvnw test`, and regenerate `openapi.yaml` and the error-log index.
6. **Finish each feature.** Run `./mvnw verify` on the feature tip, then merge with `--no-ff` and run `verify` again on the merge.
7. **Equivalence.** `git diff 3179a57 <recon tip> -- . ':!.scratch/git-history-reconstruction'` must be empty. A mismatch is fixed **in the commit that owns the hunk** (`rebase` with `edit`, or by rebuilding the affected branch), never by a trailing fix-up commit.
8. Git hooks: `lefthook` is not installed, so no hook runs. Commit messages are checked by a script against the commitlint rules (types and scopes in git.md). `npx @commitlint/cli` is not downloaded without your OK.

## 9. Migrations

- The 12 migration files enter with their final content (blob-identical) and are never renamed or renumbered.
- The plural rename edited migrations in place, so no rename migration exists. Each file goes in once, already plural.
- **Ordering.** Under the proposed feature order a migration can arrive with a *lower* version than one already applied:
  - Admin's `…1000` arrives after email's `…1200` and `…1300`.
  - Media's `…1500` arrives after Google's `…1600`.

  Every test and CI run uses a fresh database, so Flyway applies them in version order and nothing breaks. A long-lived database migrated at an intermediate commit would need `outOfOrder`. No such database exists (the project is not deployed), so this is a property of the rebuilt history, not a defect. It will be recorded in the report.
- At each commit only the migrations present are applied. Each one references only tables from its own feature or earlier ones (checked: account status, search indexes and Google all alter only `identity.users`).

## 10. Review findings and error-log preservation

- All 95 existing `docs/error-log/` entries keep blob-identical content. Each goes into the docs commit of the feature it belongs to (§6), and the README index is regenerated there.
- **Obsolete SHAs inside entries** (for example "fixed in `ea36b1d`"): the proposal is to **leave the entries unchanged**. The README says entries are history and are not rewritten. The old SHAs stay resolvable through the backup tag and bundle, and `commit-map.md` (written during execution) maps each old SHA to its reconstructed commit. This is decision D2.
- **Fix commits with no error-log entry:** `046f6e1` (OpenAPI 202/204), `333f3d5` (sizeBytes overflow), `d7a7185` and `7f8fb33` (Location header), `63ddfdd` (issuer under prod), `bd5537a` (N+1 guards), `50b5ac9` and `8b6634e` (refactors). Each is checked against the current rule: a verified defect, or a real failure. A new timestamped entry is written only when the rule requires one, with the original discovery time and SHAs, marked as recorded during reconstruction. The others are traced only in `commit-map.md`. This is decision D3.
- Open entries (0002, 0031, 0037–0043, 0045–0048, 0052–0055, 0069–0072) keep their status. (`.scratch/standards-review/unresolved-findings.md` is not committed, but it stays on disk unchanged.) No open finding is fixed.

## 11. Verification

| When | Check |
|---|---|
| every commit | `spotless:check`, compile with the analysers, `./mvnw test` (unit and architecture), commit-message lint |
| every merge M1–M7, C1, and the P0 tip | `./mvnw verify` (all ITs, JaCoCo, OpenAPI drift, Flyway on fresh Postgres; Docker 29.6.2 and JDK 25 are present) |
| final | blob comparison of all 719 tracked paths (`git ls-tree -r` of both HEADs, with mode and blob compared), `git diff --exit-code` over the whole tree excluding this folder, plus the commands listed in §12 of the request, ticket coverage, error-log count (95 or more) and the merge structure |

Known limits, all to be reported, not hidden:

- **CI-only checks** (gitleaks, dependency review, Trivy, commitlint on PR titles, nightly PIT) do not run locally unless you allow it.
- **Intermediate JaCoCo thresholds** may fail where a feature is not finished yet. Such a commit is listed as not independently verifiable, and the gap is never filled with non-final code.
- **Forward doc links:** standards entering in F2 link to ADRs and specs added later. No link checker exists in the build, so nothing fails, but the links are listed.
- **Time:** a full `verify` runs about 630 tests on Testcontainers. Around 10 merge-point verifies plus about 60 unit runs will take hours.

## 12. Decisions needed before execution

| ID | Question | Recommendation |
|---|---|---|
| **D1** | Google sign-in cannot be 3rd (it depends on admin's Suspension and on email verification) | **Decided 2026-12-05:** order foundation → accounts → email → admin → **Google** → media → addresses → profile docs → standards review |
| **D2** | Old SHAs cited inside error-log entries | **Decided:** leave the entries unchanged and keep `commit-map.md` beside them |
| **D3** | Fix commits without an error-log entry | **Decided:** write an entry only where the current rule requires one, and report each decision |
| **D4** | Verification depth | **Decided:** `test` on every commit, `verify` on every merge and at the end |
| P1 | Landing on `main` (already has `b5322e5` through PR #7). Decided **after** approval of the result: a PR plus conflict resolution, a squash per git.md, or a force-reset of `main` that you perform | — |
| P2 | Publishing: renaming `feat/accounts-and-auth` and pushing with `--force-with-lease` is done only on your explicit approval | — |

## 13. Preserving the uncommitted standards-review files

Before the main checkout ever switches to the rebuilt branch, `cp -a .scratch/standards-review <scratch backup dir>` is run. After the switch the files are restored as untracked files and checked with `sha256sum` against the blobs in `3179a57`.

## 14. Rollback (valid at every step)

```bash
git switch feat/accounts-and-auth   # untouched until final approval
git reset --hard backup/feat-accounts-and-auth-20261205   # only if it was ever moved
git worktree remove .claude/worktrees/git-history-reconstruction
git branch -D $(git for-each-ref --format='%(refname:short)' refs/heads/recon/)
```

The bundle restores every ref even if the repository is lost: `git clone ~/Downloads/ProjectCV-before-reconstruction-20261205.bundle`.
