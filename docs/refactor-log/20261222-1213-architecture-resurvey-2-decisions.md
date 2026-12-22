# Architecture re-survey 2: decisions, planned rules and identity refactor spec

- **Date:** 2026-12-22 (+07:00)
- **Branch:** `docs/idempotency-rules`
- **Type:** decision (implementation done or left for later sessions, listed under Follow-ups)
- **Scope:** `identity` (credentials, verification, Email normalisation), `platform` (rate limits), `notification`, `docs/standards/`
- **Source:** the second 2026-12-22 re-survey report (a temporary HTML file, not kept in the repo), which skipped everything already decided in [decisions.md](../../.scratch/architecture-review/decisions.md)
- **Commits:** `a002b28` docs: record the second architecture re-survey decisions and cut their tickets · `3149fd3` docs: plan the password-change and rate-limit-name rules, split the refactor spec

## Summary
The re-survey found ten new or still-open candidates. Most were in `identity`: the verified-email step written four times, a keyed Password reset that hashes inside its transaction, copied password and Email checks, and two places that disagree about Verification code rules. The session went through every candidate with the user and recorded each one as change the code, change a standard, or keep. It added two rules as `## Planned` standards and split the work into two specs. One is a refactor with no behaviour change (five tickets). The other changes behaviour (two tickets). No production code changed in this session.

## Changes made
- **Decision record:** rows S1–S10 under "Re-survey 2" in [decisions.md](../../.scratch/architecture-review/decisions.md) (`a002b28`, relinked to the final tickets in `3149fd3`).
- **Standards:**
  - architecture.md: the `notification` row says why the Recipient directory has no reader yet and why it stays (`a002b28`).
  - concurrency.md: under `## Planned`, a new "Credential changes" section. A password change ends the Pending email in the locking rule's order, and it leaves an open Email verification code (`3149fd3`).
  - security.md: under `## Planned`, a new rule. Every rate-limit name a caller passes is checked at startup (`3149fd3`).
- **CLAUDE.md "Read before you act":** the security.md trigger now includes rate limits, and the concurrency.md trigger now includes a User's credentials (`3149fd3`).
- **Specs and tickets:**
  - [identity-credential-refactor](../../.scratch/identity-credential-refactor/spec.md): no behaviour change, [five tickets](../../.scratch/identity-credential-refactor/issues/).
  - [architecture-resurvey-2](../../.scratch/architecture-resurvey-2/spec.md): behaviour change, [two tickets](../../.scratch/architecture-resurvey-2/issues/).
  - `a002b28` first cut eight tickets in one folder. `3149fd3` split them by whether behaviour changes, and folded the comment-fix ticket into the tickets that touch those files.
- **Error log:** `a002b28` also commits [20261222-1201-keyed-password-reset-hashes-inside-transaction](../error-log/20261222-1201-keyed-password-reset-hashes-inside-transaction.md) and its index line. An earlier session wrote them, before this one started; this session only committed them.
- `CONTEXT.md` unchanged in this session. Architecture-resurvey-2 ticket 01 sharpens **Pending email** in its own commit.

## Decisions and rationale
Full table: [decisions.md](../../.scratch/architecture-review/decisions.md), rows S1–S10. No open `OD-NN` item was touched. No decision passed the ADR test, so no ADR was written.

| Decision | Outcome | Reason | Recorded in |
|---|---|---|---|
| S1: the verified-email step plus the Admin grant, written by hand in four flows | change the code | Two flows once forgot the grant. With one step, a fifth flow can't forget it | decisions.md S1, identity-credential-refactor 02 |
| S2: keyed Password reset hashes inside its transaction | change the code | It breaks transactions.md. Hash first, then take the key in the writer | decisions.md S2, error log `20261222-1201`, identity-credential-refactor 01 |
| S2: the key is taken at three layers | keep | The two-paths ADR draft picks the layer by slow work, not by uniformity | decisions.md S2 |
| S3: current-password check copied in two change flows | change the code (login kept) | Login has its own answers and a dummy hash for timing parity; merging it would add flags | decisions.md S3, identity-credential-refactor 03 |
| S4a: does a password change end the Pending email? | change the standard + code | Decided by the user: yes, as Reset and Google takeover already do. It leaves the open Email verification code, which proves the current email | concurrency.md `## Planned`, architecture-resurvey-2 01 |
| S4b: credential-change locking spread over three flows | keep (comments fixed) | The three flows end different credentials. concurrency.md states the order, and the deadlock ITs guard it | decisions.md S4b |
| S5: Verification code rules borrowed across two services | change the code (small) | Lifetime, attempt cap and the outcome move into the existing `VerificationCodes`; each flow keeps its own claim order | decisions.md S5, identity-credential-refactor 04 |
| S6: Email normalisation written at six entry points | change the code | One static helper. A value type would ripple through every signature for one line | decisions.md S6, identity-credential-refactor 05 |
| S7: Recipient directory has no reader | keep | Built for the `order` and `payment` emails; its rules are tested and its shape is settled | architecture.md module table |
| S8: Default-address ordering repeated in one class | keep | It is all in one class and guarded by two ITs | decisions.md S8 |
| S9: an unconfigured rate-limit name fails as a 500 on first call | change the standard + code | Decided by the user: check at startup and widen `RateLimitPropertiesBindingTest` | security.md `## Planned`, architecture-resurvey-2 02 |
| S10: Confirm's "already confirmed" logic; small image-ID and `Shop.create` friction | keep | Revisit Confirm with the claim-before-publish fix its `shortcut:` comment names. The rest is friction, not a bug | decisions.md S10 |

The new rules went under `## Planned` because nothing enforces them yet; a rule tag must be true at its commit (standards README). Each implementing ticket moves its rule up with its real tag.

## Rejected alternatives
- One idempotency layer for all of identity: it re-opens the two-paths decision for uniformity alone.
- Merging login's password check with the two change flows: it needs flags for invalid-credential answers and timing parity.
- One credential-change extraction across `changePassword`, Reset and Google takeover: the flows end different credentials, and the order is already stated and tested.
- Merging the two Verification code repositories or their claim order: Email change's proof switches the email and deletes only the row it saw.
- An `Email` value type in place of a static normalise helper.
- Deleting the Recipient directory: five ITs would go, only to be rebuilt for `order`.
- One combined spec: the user chose to split no-behaviour-change work from behaviour changes. A `VerifiedEmailsIT` was dropped from the refactor spec because four existing HTTP grant tests already prove the grant in every flow.

## Benefits
- One verified-email step and one Email normaliser, once built, are single places to change instead of four and six.
- The open error `20261222-1201` has a ticket and a new test (`PasswordResetHashIT`) that proves hashing runs outside a transaction. Before this, no test checked it.
- A misnamed rate limit is meant to stop startup, not answer 500 on first use.
- Seven kept candidates have recorded reasons, so the next re-survey skips them.

## Impact
- **Behaviour and API:** none in this session. The architecture-resurvey-2 tickets change behaviour: a password change ends the Pending email, and startup fails on an unknown rate-limit name.
- **Schema:** none.
- **Tests:** none changed in this session. The refactor spec names the existing tests that prove each story, and four new ones: `PasswordResetHashIT`, `VerificationCodesTest`, `RegisterAndLoginIT.loginEmailIsNormalised` and `EmailsTest`.
- **Standards and docs:** architecture.md, concurrency.md, security.md, CLAUDE.md, decisions.md, two specs and seven tickets under `.scratch/`, one error-log entry committed. `git show --shortstat`: `a002b28` 13 files, +402 / −1; `3149fd3` 17 files, +303 / −242.
- **Risk:** the `## Planned` rules bind nothing until their tickets land. Until then, keyed Password reset still breaks transactions.md, and error log `20261222-1201` tracks that.

## Verification
- Docs only: `./mvnw verify` was not run in this session.
- The pre-commit hooks passed on both commits.
- Each finding was checked against the code by grep before it was decided: the six normalisation sites, the four grant sites, the borrowed constants, the duplicate password check, the encode inside the transaction, and the 500 on an unknown rate-limit name.
- The `ticket-review` skill was not run on either ticket set.

## Follow-ups
- architecture-resurvey-2 tickets 01 and 02: done by a later session on this branch, in `2674915` feat(identity): a password change ends the Pending email (+101 / −20) and `9122ada` feat(platform): rate-limit names are checked at startup (+53 / −7). Neither commit is this session's work.
- identity-credential-refactor tickets 01–05: not started. Start with 01, which closes error log `20261222-1201`.
- `docs/standards/api.md` had an uncommitted idempotency edit from an earlier session. This session left it out of both commits, at the user's request.
