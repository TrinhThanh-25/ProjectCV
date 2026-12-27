# Identity credential refactor

Status: ready-for-agent
Agreed with the user on 2026-12-22 in a grilling session over the second 2026-12-22 re-survey ([decisions.md](../architecture-review/decisions.md#re-survey-2-decided-2026-12-22), rows S1, S2, S3, S4b, S5, S6). Test seams confirmed with the user on 2026-12-22. The two behaviour changes from the same session (a password change ends the Pending email, rate-limit names checked at startup) are a separate spec: [architecture-resurvey-2](../architecture-resurvey-2/spec.md).
Blocked by: none.
Rules: [transactions.md](../../docs/standards/transactions.md), [concurrency.md](../../docs/standards/concurrency.md), [security.md](../../docs/standards/security.md), [architecture.md](../../docs/standards/architecture.md), [testing.md](../../docs/standards/testing.md), [code-quality.md](../../docs/standards/code-quality.md), [the two-paths ADR](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

The identity rules that guard credentials are written several times over, and one of them breaks a standard:

- **A keyed Password reset hashes inside its transaction.** With an `Idempotency-Key`, the reset opens a transaction, claims the key, and only then hashes the new password, so the hash holds a pooled connection. This breaks transactions.md (no password hashing inside a transaction) and concurrency.md:41 (slow work before the writer means the key is taken in the writer). Open error-log entry: `20261222-1201-keyed-password-reset-hashes-inside-transaction`.
- **"Email verified" and the Admin grant are paired by hand** in each of the four ways an email becomes verified: Verification code proof, Email change proof, Password reset submit, Google takeover. Two of them once forgot the grant (`20261219-2040`). Only convention stops a fifth from forgetting.
- **The current-password check is copied.** Change password and Email change start each check the current password with the same steps and the same answers.
- **The Verification code rules are written twice.** Email change's proof borrows the lifetime and attempt cap from Email verification's class and decides WRONG or EXPIRED again on its own.
- **Email normalisation is written at six entry points**, and the services only say in Javadoc that the email "must already be normalised".
- **Stale comments:** Google takeover's account linking states two lock orders that contradict each other; the password change has a broken comment wrap.

## Solution

Six refactors in five tickets. No route, request, response, status, error code, email, log line, lock order or race outcome changes. Each story names the existing tests that prove it, and they pass unchanged. Three new tests close coverage gaps found while listing them: no test checks that a password is hashed outside a transaction, none sends a mixed-case email to login, and the moved pure rules get plain unit tests.

## User Stories

Every story is about a developer or operator, because no User sees a difference. P1 stories are needed for the refactor to be done; P2 and P3 can ship later.

### Keyed Password reset (ticket 01)

1. [P1] As a User resetting my password with an `Idempotency-Key`, I want the reset, its replay and its refusals to answer exactly as before, so that the fix changes nothing I can see.
   - Independent test: `VerificationResetIdempotencyIT`, `VerificationResetIdempotencyFailureIT` and `PasswordResetIT` pass unchanged.
2. [P1] As the operator, I want every Password reset submit, keyed or not, to hash the new password while no transaction is open, so that a hash never holds a pooled connection.
   - Independent test: new `PasswordResetHashIT`: through the shared `PasswordEncoder` seam, record whether a transaction is active when `encode` runs, for a keyed and an unkeyed submit; both record none. The keyed case fails before the fix.

### Email verified and the Admin grant (ticket 02)

3. [P1] As a User whose email is on the admin list, I want to become an Admin whichever way my email is verified, exactly as today, so that the refactor drops no grant.
   - Independent test: `AdminBootstrapServiceIT.verifyGrantsAdmin`, `AdminBootstrapServiceIT.resetGrantsAdmin`, `AdminGrantPolicyIT.googleSignInGrantsAdmin` and `AdminGrantPolicyIT.emailChangeProofGrantsAdmin` pass unchanged.
4. [P1] As a User whose email is not listed, or who is suspended, I want verification to grant nothing, as today.
   - Independent test: `AdminBootstrapServiceIT.unlistedGetsNothing`, `unverifiedGetsNothing`, `suspendedIsSkippedOnVerify` and `suspendedIsSkipped` pass unchanged.
5. [P1] As a developer, I want the four verification writes to race exactly as before, so that moving the grant changes no lock order.
   - Independent test: `AdminBootstrapRaceIT`, `VerificationCodeRaceIT`, `EmailChangeProofRaceIT`, `PasswordResetVerificationRaceIT` and `GoogleTakeoverRaceIT` pass unchanged.

### Current-password check (ticket 03)

6. [P1] As a User changing my password or starting an Email change, I want a wrong, missing or locked-out current password to be refused exactly as before, so that the shared check changes no answer.
   - Independent test: `ChangePasswordIT` (`wrongCurrentPassword`, `wrongPasswordsCountTowardsTheLockout`), `EmailChangeRefusalsIT` (`wrongPasswordIsRefusedAndLocks`, `suspendedUserIsRefused`, `parallelWrongPasswordsLockTheAccount`, `passwordlessUserIsToldToSetOne`), `GooglePasswordlessUserIT` and `LoginLockoutIT` pass unchanged.
7. [P1] As a developer, I want a credential that changes between the check and the write to be caught exactly as before.
   - Independent test: `EmailChangeCredentialRaceIT`, `PasswordChangeResetRaceIT` and `LoginAttemptConcurrencyIT` pass unchanged.

### Verification code rules (ticket 04)

8. [P1] As a User proving a Verification code, for Email verification or an Email change, I want a wrong guess, the fifth wrong guess and an expired code to answer exactly as before.
   - Independent test: `VerificationCodeRulesIT`, `EmailChangeRefusalsIT` (`wrongCodeThenRightCode`, `fiveWrongCodesBurnTheRightOne`, `noRowIsExpired`, `expiredCodeIsRefused`) and `EmailVerificationIT` pass unchanged.
9. [P1] As a developer, I want concurrent guesses to count exactly as before.
   - Independent test: `VerificationCodeRaceIT` and `EmailChangeAttemptRaceIT` pass unchanged.
10. [P2] As a developer, I want the lifetime, the attempt cap and the WRONG/EXPIRED outcome checked without Spring, so that a change to them is checked in milliseconds.
    - Independent test: new `VerificationCodesTest`: below the cap a wrong guess is WRONG, at the cap it is EXPIRED, and the lifetime is 5 minutes.

### Email normalisation (ticket 05)

11. [P2] As a User, I want my email matched whatever its case and surrounding spaces, on every entry point, exactly as before.
    - Independent test: `PasswordResetIT.emailIsNormalised`, `IdentityRulesIT.targetNormalised`, `RegisterConcurrencyIT`, `GoogleLinkExistingUserIT.emailIsNormalisedBeforeMatching`, `GoogleIdTokenRulesTest.identityIsNormalised` and `VerificationResetIdempotencyIT` (a replay spelt differently) pass unchanged.
12. [P2] As a User, I want login to accept my email in any case and with surrounding spaces, as it does today, so that the one untested entry point is proven too.
    - Independent test: new `RegisterAndLoginIT.loginEmailIsNormalised`: register, then log in with the email upper-cased and padded; 200. It passes before and after the refactor.
13. [P2] As a developer, I want the normalisation rule in one function with its own test.
    - Independent test: new `EmailsTest`: trims, lower-cases with `Locale.ROOT`, keeps null.

### Comments (ticket 02, and architecture-resurvey-2 ticket 01)

14. [P3] As a developer, I want the credential lock-order comments to match concurrency.md's locking rule, so that the next reader isn't misled.
    - Independent test: review.

## Non-Functional Requirements

1. **Security:** no answer, error code or timing behaviour changes; login keeps its dummy hash, and the change flows keep theirs absent. No new log line holds an email, a code or a password. *Test:* stories 1, 3, 6, 8; review.
2. **Limits and timing:** none changed. The Verification code lifetime (5 minutes), attempt cap (5), lockout (5 failures, 15 minutes) and rate limits stay as they are. *Test:* `VerificationCodesTest`, `VerificationCodeRulesIT`, `LoginLockoutIT`.
3. **Performance:** no Password reset submit holds a pooled connection while hashing. *Test:* story 2.
4. **Concurrency:** every lock order in concurrency.md's locking rule and every race outcome stays as it is. *Test:* stories 5, 7, 9; `PasswordResetRaceIT`, `PasswordResetTokenRaceIT`.
5. **Retention:** none.
6. **Observability:** none changed. *Test:* `VerificationAndResetLoggingIT`, `EmailChangeLoggingIT` pass unchanged.

## Implementation Decisions

- **Keyed reset (S2).**
  - The reset orchestrator hashes first, then hands the hash and the optional key to the reset-token writer, which claims the key inside its own transaction, as the Email change writer does. A replay costs one wasted hash.
  - The key's scope stays the operation alone (`password-reset`, no User).
  - The orchestrator's private "claim the key around this work" helper stays for the reset request endpoint, and Email verification keeps its own: neither hashes inside it (decisions.md S2 part ii).
  - Close the error-log entry with an `## Update` section and the fix commit.
- **Verified email (S1).**
  - A new class in the identity service root (sub-packages SHOULD depend on the root: decisions.md Q5) has two operations: mark the current email verified (reporting whether the row changed, as today), and switch to a proven Pending email. Each grants Admin if the email is listed, in the caller's transaction.
  - The four flows call it instead of the User repository's update plus the Admin bootstrap grant.
  - Google takeover still grants on every link, also when the email was already verified.
  - Startup bootstrap keeps calling the grant directly.
- **Current-password check (S3).**
  - One operation in `auth`: no password set → `IDENTITY_PASSWORD_NOT_SET`; lockout guard; match; on a mismatch, count the failure and refuse with `IDENTITY_CURRENT_PASSWORD_INCORRECT`; return the hash that was checked, which the password change already takes.
  - Each flow keeps its own suspension check, in today's order.
  - Login is not touched: its answers differ on purpose (invalid credentials, dummy hash).
- **Verification code rules (S5).** The lifetime, the attempt cap and the attempts → WRONG/EXPIRED decision move into the existing `VerificationCodes`. Both repositories, both tables and each flow's claim order stay, because Email change's proof switches the email and deletes only the row it saw.
- **Email normalisation (S6).** A static normalise function in the identity service root, null-safe like today's request records. The four request records, the admin email list and the Google ID-token rules call it. The services' "must already be normalised" Javadoc points to it.
- **Comments (S4b).** Google takeover's linking states the one order the code takes (Reset token and Pending email rows, then the User row), in ticket 02. The password change's comment wrap is rejoined in architecture-resurvey-2 ticket 01, which rewrites that method.
- No schema, migration, endpoint, error code or OpenAPI change. No module edge changes.

## Testing Decisions

- A good test drives the highest seam and asserts what a client or the database sees: status, error code, stored state. It never asserts which internal class ran. A refactor is proven by the existing tests passing unchanged; none of them may be edited, weakened or deleted, except a Javadoc that names a moved method.
- **Seams:** the existing MockMvc + Postgres integration tests. Plain JUnit tests only where the moved logic is pure (`VerificationCodes`, the email normalise function). `PasswordResetHashIT` uses the `PasswordEncoder` spy already on the shared fault seam set of `IntegrationTest` (testing.md). No new seam.
- A test for the new verified-email class was considered and dropped: the four Admin-grant HTTP tests in story 3 already drive each path through it.
- **New tests:** `PasswordResetHashIT` (story 2), `VerificationCodesTest` (story 10), `RegisterAndLoginIT.loginEmailIsNormalised` (story 12), `EmailsTest` (story 13).
- **Prior art:**
  - `EmailChangeCredentialRaceIT` for driving the `PasswordEncoder` spy
  - `GoogleIdTokenRulesTest` for a pure identity unit test
  - `PasswordResetIT.emailIsNormalised` for a mixed-case email over HTTP
- Contended writes (paths unchanged, each with its race tests in the ticket table):
  - Ticket 01: Password reset submit.
  - Ticket 02: the four verification writes.
  - Ticket 03: password change and Email change start.
  - Ticket 04: Verification code claims.
  - Ticket 05: none.

## Out of Scope

- A password change ending the Pending email, and the startup check of rate-limit names: behaviour changes, in [architecture-resurvey-2](../architecture-resurvey-2/spec.md).
- Moving every identity keyed write into its writer: rejected, the two-paths ADR picks the layer by slow work (decisions.md S2 part ii).
- Merging login into the current-password check: rejected, login's answers differ on purpose (S3).
- One credential-change step for password change, Reset submit and Google takeover: rejected, they end different credentials (S4b).
- One Verification code repository for both flows: rejected, Email change's proof needs its own row handling (S5).
- An `EmailAddress` value type: rejected for now, it would ripple through every signature for one line (S6).

## Issues

Cut 2026-12-22, in this order (every P1 story is covered before any P2 story):

1. [01: A keyed Password reset hashes before its transaction](issues/01-keyed-reset-hashes-before-transaction.md): stories 1–2, NFR 3. Blocked by: none.
2. [02: One step marks an Email verified and grants Admin](issues/02-one-verified-email-step.md): stories 3–5, 14. Blocked by: 01 (both change the reset-token writer).
3. [03: One current-password check](issues/03-one-current-password-check.md): stories 6–7. Blocked by: none.
4. [04: Verification code rules in one place](issues/04-verification-code-rules-in-one-place.md): stories 8–10, NFR 2. Blocked by: 02 (both change the two proof methods).
5. [05: One email normalisation](issues/05-one-email-normalisation.md): stories 11–13. Blocked by: none.

## Further Notes

- One branch and one green `./mvnw verify` per ticket.
- `./mvnw verify` before each ticket starts records the baseline: every test named "pass unchanged" is green there.
