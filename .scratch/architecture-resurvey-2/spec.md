# Password change and rate-limit names

Status: ready-for-agent
Agreed with the user on 2026-12-22 in a grilling session over the second 2026-12-22 re-survey ([decisions.md](../architecture-review/decisions.md#re-survey-2-decided-2026-12-22), rows S4a and S9). The refactors from the same session, which change no behaviour, are a separate spec: [identity-credential-refactor](../identity-credential-refactor/spec.md).
Blocked by: none.
Rules: [concurrency.md](../../docs/standards/concurrency.md), [security.md](../../docs/standards/security.md), [testing.md](../../docs/standards/testing.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

- **A password change leaves the Pending email alive.** A Reset submit and a Google takeover end it; a password change does not, so an Email change started under the old password can still be finished. The user decided on 2026-12-22 that a password change ends it too. The rule is in concurrency.md `## Planned` › Credential changes.
- **A misspelt rate-limit name fails at request time.** An unconfigured name throws on the first call (a 500), and the binding test checks only some names. The rule is in security.md `## Planned` › **Rate-limit names**.

## Solution

Two tickets, each with an observable change:

1. After a password change, the Pending email is gone: its Verification code no longer proves, and the User's email is unchanged. An open Email verification code is not touched, and no notice is sent.
2. The application refuses to start when a rate-limit name a caller uses is not configured.

## User Stories

### Password change ends the Pending email (ticket 01)

1. [P1] As a User, I want a password change to cancel my Pending email, so that an Email change started under the old password can't be finished after it.
   - Independent test: `EmailChangeClearedIT.passwordChangeClearsPendingEmail`: start an Email change, change the password, then prove with the emailed code; the proof fails as for a cleared Pending email, and the User's email is unchanged.
2. [P1] As a User, I want an Email change proof that races a password change to end with one clear outcome, so that neither request deadlocks or half-applies.
   - Independent test: `EmailChangeProofRaceIT.proofRacingAPasswordChange`: either the proof commits first (email switched, then the password changes) or the change commits first (proof fails, email unchanged); no deadlock.
3. [P1] As a User, I want an open Email verification code to survive a password change, so that verifying my current email still works.
   - Independent test: `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode`: send a Verification code, change the password, then the code verifies.

### Rate-limit names checked at startup (ticket 02)

4. [P1] As the operator, I want the application to refuse to start when a rate-limit name a caller uses is not configured, so that a typo never reaches users as a 500.
   - Independent test: `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` throws for a name not in the limits and passes for configured ones.
5. [P1] As a developer, I want the binding test to cover every rate-limit name in use, so that removing one from `application.yml` fails the build.
   - Independent test: `RateLimitPropertiesBindingTest` asserts every `AuthRateLimit` value and `image-slot-user`.

## Non-Functional Requirements

1. **Security:** a password change ends the Pending email (story 1); nothing else about credentials changes. *Test:* story 1.
2. **Limits and timing:** rate-limit values are unchanged (OD-05 untouched). *Test:* story 5.
3. **Concurrency:** a password change takes `password_reset_tokens`, then `email_change_codes`, then the User row, as concurrency.md's locking rule orders them. Every other race outcome stays. *Test:* story 2; `PasswordChangeResetRaceIT`, `EmailChangeCredentialRaceIT` pass unchanged.
4. **Performance, retention, observability:** none.

## Implementation Decisions

- **Password change (S4a).**
  - The password change discards the Pending email after deleting the Reset link and before locking the User row. Its broken comment wrap is rejoined here (decisions.md S4b), because this ticket rewrites the method.
  - Its commit moves the concurrency.md Planned rule into the Locking rule with its real tag, and edits `CONTEXT.md` **Pending email**: "or when a Password reset clears it" → "or when a Password reset, a password change or a Google takeover clears it".
- **Rate-limit names (S9).**
  - The platform rate-limit API gains a "require these names configured" operation that throws naming every missing limit.
  - Identity (all its auth limit names) and media (the upload-slot name) call it when their beans are built, so a missing name stops the context. No new module edge.
  - Its commit moves the security.md Planned rule into Abuse protection with its real tag.

## Testing Decisions

- A good test drives the highest seam: MockMvc against Postgres for story 1–3, plain JUnit for the limiter (story 4) and the existing property-binding test (story 5).
- **Prior art:** `EmailChangeClearedIT.passwordResetClearsPendingEmail` (story 1); `EmailChangeCredentialRaceIT` and `PasswordChangeResetRaceIT` for the race's gate, through the shared fault seams on `IntegrationTest` (story 2); `Bucket4jRateLimiterTest` (story 4).
- Contended writes: ticket 01, password change against Email change proof and against Reset submit. Ticket 02: none.

## Out of Scope

- Ending an open Email verification code on password change, and notifying the User that a Pending email was cancelled: rejected by the user (decisions.md S4a).
- Rate-limit values: OD-05, decided with review and checkout.
- The six no-behaviour-change refactors: [identity-credential-refactor](../identity-credential-refactor/spec.md).

## Issues

Cut 2026-12-22:

1. [01: A password change ends the Pending email](issues/01-password-change-ends-pending-email.md): stories 1–3, NFR 1, NFR 3. Blocked by: none.
2. [02: Rate-limit names checked at startup](issues/02-rate-limit-names-checked-at-startup.md): stories 4–5, NFR 2. Blocked by: none.

## Further Notes

- The S4a and S9 rules sit under `## Planned` until these tickets build them and move them up with their real tags.
- One branch and one green `./mvnw verify` per ticket.
