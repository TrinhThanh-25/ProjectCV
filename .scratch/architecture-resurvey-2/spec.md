# Architecture re-survey 2 fixes

Status: ready-for-agent
Agreed with the user on 2026-12-22 in a grilling session over the second 2026-12-22 re-survey. Every finding's outcome and reason: [decisions.md](../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) (rows S1–S10).
Blocked by: none.
Rules: [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [security.md](../../docs/standards/security.md), [architecture.md](../../docs/standards/architecture.md), [testing.md](../../docs/standards/testing.md), [code-quality.md](../../docs/standards/code-quality.md), [the two-paths ADR](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md), [ADR-0012](../../docs/adr/0012-layered-module-internals.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

The second re-survey found these gaps, all but one in identity:

- **A keyed Password reset hashes inside its transaction.** With an `Idempotency-Key`, `PasswordResetService` opens the transaction, claims the key, and only then hashes the new password, so the hash holds a pooled connection. This breaks transactions.md and concurrency.md:41. Open error-log entry: `20261222-1201-keyed-password-reset-hashes-inside-transaction`.
- **"Email verified" and the Admin grant are paired by hand in four flows** (Verification code proof, Email change proof, Reset submit, Google takeover). Two flows once forgot the grant (`20261219-2040`); only convention stops a fifth from forgetting.
- **A password change leaves the Pending email alive.** concurrency.md:19 ends the Pending email on a Reset submit and a Google takeover, and says nothing about a password change. The user decided on 2026-12-22 that a password change ends it too.
- **A misspelt rate-limit name fails at request time.** `Bucket4jRateLimiter` throws `IllegalArgumentException` (a 500) on the first call with an unconfigured name, and `RateLimitPropertiesBindingTest` checks only some names.
- **Copied rules in identity:**
  - change password and start Email change copy the current-password check line for line
  - `EmailChangeWriter` borrows `VerificationCodeService.LIFETIME` and `MAX_ATTEMPTS` and writes the WRONG/EXPIRED decision a second time
  - six entry points each normalise an email with `strip().toLowerCase(Locale.ROOT)`
- **Stale comments:** `GoogleAccountService.linkExisting` carries two lock-order comments that contradict each other; `AccountService.changePassword` has a broken comment wrap.

## Solution

Eight tickets. Every route, request body, response body and email stays as it is, except two observable changes:

1. After a password change, the Pending email is gone: its Verification code no longer proves, and the User's email is unchanged.
2. The application refuses to start when a rate-limit name a caller uses is not configured.

Everything else is internal and is proven by the existing integration tests passing unchanged, plus new unit tests where the moved logic is pure.

## User Stories

### Keyed Password reset (ticket 01)

1. [P1] As a User resetting my password with an `Idempotency-Key`, I want the reset, its replay and its refusals to answer exactly as before, so that the fix changes no behaviour.
   - Independent test: `VerificationResetIdempotencyIT` and `VerificationResetIdempotencyFailureIT` pass unchanged.
2. [P1] As the operator, I want a keyed reset to hash the new password before any transaction opens, so that a hash never holds a pooled connection.
   - Independent test: `VerificationResetTransactionIT` gains a keyed case asserting no transaction is active while the password is hashed, the same check its unkeyed case makes.

### Email verified and the Admin grant (ticket 02)

3. [P1] As a User whose email is on the admin list, I want to become an Admin whichever way my email gets verified (Verification code, Email change proof, Reset submit, Google takeover), so that no path forgets the grant.
   - Independent test: the grant tests added for `20261219-2040` and `AdminBootstrapServiceIT` pass unchanged, and a new `VerifiedEmailsIT` checks that one call marks the Email verified and grants Admin to a listed email.

### Password change ends the Pending email (ticket 03)

4. [P1] As a User, I want a password change to cancel my Pending email, so that an Email change started under the old password can't be finished after it.
   - Independent test: `EmailChangeClearedIT.passwordChangeClearsPendingEmail`: start an Email change, change the password, then prove with the emailed code; the proof fails as for a cleared Pending email, and the User's email is unchanged.
5. [P1] As a User, I want an Email change proof that races a password change to end with one clear outcome, so that neither request deadlocks or half-applies.
   - Independent test: `EmailChangeProofRaceIT.proofRacingAPasswordChange`: either the proof commits first (email switched, then the password changes) or the change commits first (proof fails, email unchanged); no deadlock.
6. [P1] As a User, I want an open Email verification code to survive a password change, so that verifying my current email still works.
   - Independent test: `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode`: send a Verification code, change the password, then the code verifies.

### Rate-limit names checked at startup (ticket 04)

7. [P1] As the operator, I want the application to refuse to start when a rate-limit name a caller uses is not configured, so that a typo never reaches users as a 500.
   - Independent test: `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` throws for a name not in the limits and passes for configured ones.
8. [P1] As a developer, I want the binding test to cover every rate-limit name in use, so that removing one from `application.yml` fails the build.
   - Independent test: `RateLimitPropertiesBindingTest` asserts every `AuthRateLimit` value and `image-slot-user`.

### Refactors with no behaviour change (tickets 05–08)

| Stories | Priority | Independent test |
|---|---|---|
| 9. As a developer, I want one current-password check for change password and Email change start, so that the lockout order is fixed once. (ticket 05) | P1 | `ChangePasswordIT`, `EmailChangeRefusalsIT`, `EmailChangeCredentialRaceIT` and `LoginLockoutIT` pass unchanged |
| 10. As a developer, I want the Verification code lifetime, attempt cap and WRONG/EXPIRED outcome in one place, so that both flows follow one rule. (ticket 06) | P1 | `VerificationCodeRulesIT`, `VerificationCodeRaceIT`, `EmailChangeAttemptRaceIT` pass unchanged; new `VerificationCodesTest` covers the outcome rule without Spring |
| 11. As a developer, I want email normalisation in one function, so that a new entry point can't skip it. (ticket 07) | P2 | new `EmailsTest`; the login, register, reset, Email change and Google sign-in ITs pass unchanged |
| 12. As a developer, I want the credential lock-order comments to match concurrency.md, so that the next reader isn't misled. (ticket 08) | P3 | review |

## Non-Functional Requirements

1. **Security:** a password change ends the Pending email (story 4); nothing else about credentials changes. No new log line holds an email, a code or a password. *Test:* story 4's test; review.
2. **Limits and timing:** none changed. Rate-limit values, the Verification code lifetime (5 minutes) and attempt cap (5) stay as they are. *Test:* `VerificationCodeRulesIT` passes unchanged; story 8.
3. **Performance:** a keyed Password reset holds no pooled connection while hashing. *Test:* story 2.
4. **Concurrency:** a password change takes `password_reset_tokens`, then `email_change_codes`, then the User row, as concurrency.md's locking rule orders them. Every other lock order and race outcome stays as it is. *Test:* story 5; `PasswordChangeResetRaceIT`, `PasswordResetRaceIT`, `EmailChangeProofRaceIT`, `VerificationCodeRaceIT`, `GoogleTakeoverRaceIT` pass unchanged.
5. **Retention:** none.
6. **Observability:** none changed.

## Implementation Decisions

- **Keyed reset (S2).**
  - `PasswordResetService` hashes first, then calls `PasswordResetTokenService.complete(token, hash, key)`, which claims the key inside its own `@Transactional`, as `EmailChangeWriter.issue` does. A replay costs one wasted hash.
  - The `once()` helper stays for the reset request endpoint and for `EmailVerificationService` (no slow work inside: decisions.md S2 part ii).
  - Close the error-log entry with an `## Update` section and the fix commit.
- **Verified email (S1).**
  - A new `VerifiedEmails` in `identity/internal/service` (the root, Q5) offers "mark the current email verified" and "switch to a proven Pending email", and grants Admin if listed in the same transaction. The four flows call it instead of the `UserRepository` update plus `grantIfListed`.
  - Google takeover still grants on every link, also when the email was already verified, as today.
- **Password change ends the Pending email (S4a).**
  - `AccountService.changePassword` discards the Pending email (`EmailChangeWriter.Target.ofUser`) after deleting the Reset link and before `UserLocks.lock`.
  - An open Email verification code is not touched. No notice is sent.
  - In this ticket's commit, concurrency.md, Locking rule, third bullet becomes: *"A credential change ends the credentials issued against the old one: a password change deletes the User's open Reset link and the Pending email, and a Reset submit or an unverified Google takeover deletes the Pending email. (review; auto: `EmailChangeClearedIT`)"*
  - In the same commit, `CONTEXT.md` **Pending email**: "or when a Password reset clears it" becomes "or when a Password reset, a password change or a Google takeover clears it".
- **Rate-limit names (S9).**
  - `RateLimitApi` gains `requireConfigured(Collection<String> names)`, throwing `IllegalStateException` that names every missing limit.
  - Identity (for `AuthRateLimit.values()`) and media (for `image-slot-user`) call it when their beans are built, so a missing name stops the context. No new module edge: both already depend on `platform::api`.
  - In this ticket's commit, security.md, Abuse protection, gains after the first bullet: *"Every rate-limit name a caller uses is checked against the configured limits when the application starts; a missing name stops startup. (auto: `Bucket4jRateLimiterTest`, `RateLimitPropertiesBindingTest`)"*
- **Current-password check (S3).** One method in `auth` (on `PasswordService` or a small class beside it) does: null hash → `IDENTITY_PASSWORD_NOT_SET`, `ensureNotLocked`, match, `recordFailure` → `IDENTITY_CURRENT_PASSWORD_INCORRECT`, and returns the checked hash. Login is not changed.
- **Verification code rules (S5).** `LIFETIME`, `MAX_ATTEMPTS` and the attempts → WRONG/EXPIRED decision move into `VerificationCodes`. Both repositories and each flow's claim order stay.
- **Email normalisation (S6).** A static `Emails.normalise(String)` in `identity/internal/service`, null-safe like today's request records; the six sites call it.
- **Comments (S4b).** Rewrite the lock-order comments in `GoogleAccountService.linkExisting` to the one order the code takes, and rejoin the broken wrap in `AccountService.changePassword`.

## Testing Decisions

- A good test drives the highest seam: an HTTP request through MockMvc against Postgres for behaviour, a plain JUnit test where the moved logic is pure (`VerificationCodes`, `Emails`, `Bucket4jRateLimiter`). Tests assert status, error code and stored state, never which internal class ran.
- **New seams:** none. `VerifiedEmailsIT` drives the new class through Spring because it writes.
- **Prior art:**
  - `EmailChangeClearedIT.passwordResetClearsPendingEmail` for story 4
  - `EmailChangeCredentialRaceIT` and `PasswordChangeResetRaceIT` for story 5's gate and two-thread shape, through the shared fault seams on `IntegrationTest`
  - `VerificationResetTransactionIT` for story 2
  - `ImageUrlsTest` for a pure unit test
- Tests named in a story as "pass unchanged" may not be weakened or deleted.
- Contended writes:
  - Ticket 01: Password reset submit (`PasswordResetRaceIT`, `PasswordResetTokenRaceIT`).
  - Ticket 02: the four verification writes (`VerificationCodeRaceIT`, `EmailChangeProofRaceIT`, `PasswordResetVerificationRaceIT`, `GoogleTakeoverRaceIT`, `AdminBootstrapRaceIT`).
  - Ticket 03: password change against Email change proof (story 5) and against Reset submit (`PasswordChangeResetRaceIT`).
  - Ticket 05: password change and Email change start (`EmailChangeCredentialRaceIT`, `LoginAttemptConcurrencyIT`).
  - Ticket 06: Verification code claims (`VerificationCodeRaceIT`, `EmailChangeAttemptRaceIT`).
  - Tickets 04, 07, 08: none.

## Out of Scope

- Moving every identity keyed write into its writer: rejected, the two-paths ADR picks the layer by slow work (decisions.md S2 part ii).
- Merging login into the current-password check: rejected, login's answers differ on purpose (S3).
- One credential-change step for password change, Reset submit and Google takeover: rejected, they end different credentials (S4b).
- One Verification code module with one repository: rejected, Email change's proof needs its own row handling (S5).
- An `EmailAddress` value type: rejected for now (S6).
- Removing the Recipient directory: kept (S7).
- An address-book step for the Default-address rule: kept until checkout reads the Default address (S8).
- Restructuring Image confirm: waits for its `shortcut:` claim-before-publish fix (S10).
- Ending an open Email verification code on password change, or notifying the User that a Pending email was cancelled: rejected by the user (S4a).

## Issues

Cut 2026-12-22, in this order (each P1 story is covered before any P2 story):

1. [01: A keyed Password reset hashes before its transaction](issues/01-keyed-reset-hashes-before-transaction.md): stories 1–2, NFR 3. Blocked by: none.
2. [02: One step marks an Email verified and grants Admin](issues/02-one-verified-email-step.md): story 3. Blocked by: 01 (both change `PasswordResetTokenService.complete`).
3. [03: A password change ends the Pending email](issues/03-password-change-ends-pending-email.md): stories 4–6, NFR 1, NFR 4. Blocked by: none.
4. [04: Rate-limit names checked at startup](issues/04-rate-limit-names-checked-at-startup.md): stories 7–8. Blocked by: none.
5. [05: One current-password check](issues/05-one-current-password-check.md): story 9. Blocked by: none.
6. [06: Verification code rules in one place](issues/06-verification-code-rules-in-one-place.md): story 10, NFR 2. Blocked by: 02 (both change `VerificationCodeService.check` and `EmailChangeWriter.check`).
7. [07: One email normalisation](issues/07-one-email-normalisation.md): story 11. Blocked by: none.
8. [08: Credential lock-order comments](issues/08-credential-comment-fixes.md): story 12. Blocked by: 02, 03 (same methods).

## Further Notes

- The `notification` row of architecture.md (S7) changed with this spec. The concurrency.md, security.md and `CONTEXT.md` text lands in the commit of the ticket that makes it true (03, 04), so every enforcement tag states what is true when it is written.
- One branch and one green `./mvnw verify` per ticket.
