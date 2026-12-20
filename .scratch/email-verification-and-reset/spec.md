# Email verification and password reset

Status: done. Frozen as a record on 2026-12-05 (specs.md#lifecycle): every ticket is closed with its tests named, after the standards review. A later behaviour change updates the standards and CONTEXT.md.
Agreed with the user (2026-11-30) over three rounds of grilling. Every recommendation was accepted except Q11, where the user chose to send the first Verification code at register. The test seams were confirmed separately; the user chose a movable test clock.
Roadmap: step 2 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders)
Blocked by: [Accounts and auth](../accounts-and-auth/spec.md), which is built.
Rules: [security.md](../../docs/standards/security.md#login-and-account), [ADR-0026](../../docs/adr/0026-email-secrets-travel-in-events.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

A User can register and sign in, but the platform has no proof that the email belongs to them. The standards require a verified email before checkout, and a Seller with no reachable inbox can't be contacted about their Orders. A User who forgets their password has no way back in. They also can't escape a login lockout except by waiting, and can't sign out a device they've lost. The platform also sends no email at all yet: there's no module, sender or template for it, so every later transactional email (order placed, shipped, refunded) has nothing to build on.

## Solution

After registering, a User receives a 6-digit Verification code by email and types it into the app, which marks their email as verified. They can ask for a new code at any time. A signed-out User who forgot their password asks for a Reset link by email, opens it, and sets a new password. The reset signs them out everywhere, lifts any login lockout and counts as Email verification. The platform gains a `notification` module that owns transactional email: its own Recipient directory, Vietnamese templates and a mail sender, which locally delivers into Mailpit.

## User Stories

1. As a new User, I want a Verification code emailed to me as soon as I register, so that I can verify without an extra step.
2. As a User, I want to verify my email by typing a 6-digit code into the app, so that I don't have to switch to a link in a mail client.
3. As a User, I want the code email to say how long the code is valid, so that I know to use it quickly.
4. As a User whose code expired, I want to ask for a new one, so that I'm not stuck unverified.
5. As a User, I want only the newest code to work, so that I never have to work out which email is the right one.
6. As a User who mistyped the code, I want to be told it's wrong and try again, so that a typo doesn't cost me a new code.
7. As a User whose code expired, was replaced or was burned, I want a distinct error, so that the app can offer "send a new code" instead of "try again".
8. As a User who is already verified, I want verifying again to simply succeed, so that a double tap or a retry does no harm.
9. As a User who is already verified, I want a clear answer when I ask for another code, so that the app can show I'm done.
10. As a User, I want the response to my code request to include when the code expires, so that the app can show a countdown.
11. As a User, I want to be told how long to wait if I ask for codes too often, so that I know when I can try again.
12. As a Buyer, I want my email to be verified before I check out, so that my Order emails reach me.
13. As a User becoming a Seller, I want to have verified my email first, so that the platform can reach me about my Shop.
14. As an unverified Buyer, I want to keep browsing and adding to my Cart and Wishlist, so that verification only blocks what needs it.
15. As a User who forgot my password, I want to ask for a Reset link with my email, so that I can get back into my account.
16. As a User, I want the Reset link to work once and for 30 minutes, so that an old email in my inbox can't be used against me.
17. As a User who asked twice, I want only the newest Reset link to work, so that there is exactly one valid link.
18. As a User resetting my password, I want my new password to follow the same rules as at register, so that the rules are predictable.
19. As a User who reset my password, I want every device signed out, so that whoever had my old password loses access.
20. As a User locked out after too many wrong passwords, I want a reset to lift the lockout, so that I don't have to wait 15 minutes.
21. As a User whose account is locked, I want to still be able to request and complete a reset, so that the lockout isn't a dead end.
22. As an unverified User who resets my password, I want my email to count as verified, so that I'm not asked to prove the same inbox twice.
23. As a User, I want to sign in myself after a reset rather than being signed in by the link, so that signing in always works the same way.
24. As a User, I want the reset page to remove the token from the address bar, so that it doesn't linger in my browser history.
25. As someone who used an expired, used or unknown Reset link, I want one clear error, so that I know to ask for a new link.
26. As a User whose email is not registered, I want the reset request to look exactly like it does for a registered email, so that nobody can use it to find out who has an account.
27. As a User, I want reset requests for my email to be rate limited, so that nobody can flood my inbox.
28. As a User, I want guessing Reset links to be rate limited per address, so that brute force is pointless.
29. As a Vietnamese-speaking User, I want the emails in Vietnamese, so that I understand them.
30. As a User with a plain-text mail client, I want a plain-text version of each email, so that I can still read the code or the link.
31. As a User, I want a lost email to be sent again once the app recovers, so that a crash at the wrong moment doesn't swallow my code.
32. As a User, I accept that a crash may occasionally send me the same email twice, as long as both hold the same code or link.
33. As a developer, I want every outgoing email to land in Mailpit locally, so that I can read the codes and links without a real mail provider.
34. As a developer, I want the frontend address in Reset links and the sender address to be configuration, so that each environment sends correct links.
35. As a developer of later features, I want a `UserApi.isEmailVerified` query and a `USER_EMAIL_NOT_VERIFIED` error, so that checkout and seller registration can apply the gate in one line.
36. As a developer of later email features, I want `notification` to already keep a Recipient directory of Users, so that order emails can find who to write to.
37. As an operator, I want codes and tokens never to appear in logs, so that a log leak doesn't hand out account access.
38. As an operator, I want delivered events deleted from the event registry, so that plaintext codes and tokens don't stay in the database.
39. As an operator, I want expired codes and tokens cleaned up daily, so that the tables stay small.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists; each is checked alone without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1, 2, 6–8 | P1 | Register, read the code from the published event, `POST` it, and check the verified state and the error for a wrong code. |
| 15–17, 25, 26 | P1 | Request a reset, take the token from the event, complete the reset, then check that reuse and an unknown email give the documented answers. |
| 19, 22, 37, 38 | P1 | After a reset, a refresh with an old token fails. A log capture holds no code or token. The event publication is deleted once handled. |
| 33, 34 | P1 | Start the app with the test configuration and check the sender and link base come from properties. |
| 3–5, 9–11 | P2 | Ask for a second code, then check that only the newest works, the answer for a verified User, and the `Retry-After` on too many requests. |
| 12–14, 35 | P2 | Call `UserApi.isEmailVerified` and check `USER_EMAIL_NOT_VERIFIED` for an unverified User, while browsing endpoints still work. |
| 18, 20, 21, 23, 24, 27, 28 | P2 | Reset for a locked or unverified User, rate limit a reset request, and check the lock lifts and email counts as verified. |
| 29–32, 36 | P2 | Send each email through `notification` into Mailpit or a stub and check language, plain-text part and the Recipient directory. A redelivered event sends the same code. |
| 39 | P3 | Call the cleanup job directly on backdated rows and check which rows remain. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Codes are stored as an HMAC and reset tokens as a SHA-256 hash. Plaintext exists only in the event (ADR-0026). | `user` IT reading the tables. |
| Security | A code is valid 5 minutes and burned after 5 wrong attempts. A reset token is valid 30 minutes and works once (stories 16, 6, 7). | ITs with the test clock. |
| Privacy | A reset request looks identical for a registered and an unregistered email (story 26). | API test comparing bodies. |
| Limits | Code requests, reset requests and token guesses are rate limited. Values are configuration properties (stories 11, 27, 28). | Rate limit ITs. |
| Reliability | Delivery is at-least-once. A crash may send the same email twice, with the same code or link (stories 31, 32). | Redelivery IT. |
| Retention | Delivered publications are deleted. Expired codes and tokens are cleaned up daily (stories 38, 39). | Registry and cleanup ITs. |
| Observability | Codes and tokens never appear in logs, including listener failures (story 37). | Log capture test. |
| Localisation | Emails are in Vietnamese with a plain-text part (stories 29, 30). | Email content test. |
| Concurrency | The wrong-attempt counter of the Verification code is a conditional update (unexpired, under 5 attempts), so parallel wrong codes can't push `attempts` past 5 or let the right code through after the burn (story 14). A Reset link works once: the token is consumed by a conditional delete, so two submits of one token at the same moment change the password once and the other returns `USER_RESET_TOKEN_INVALID` (story 6). | `EmailVerificationIT.parallelGuessesAreCapped` (20 parallel wrong codes, `attempts` is 5 afterwards, the right code is expired) and `PasswordResetTokenRaceIT.oneTokenSwitchesThePasswordOnce` (8 parallel submits of one token, one 204, the rest 422, only the winner's password signs in). |
| Performance | None set. | none |

## Implementation Decisions

### Modules
- **`notification` is born.** It reacts only to events from `user` (architecture.md). It owns the Recipient directory, the email templates, and a `MailSender` port with an SMTP adapter under `internal.integration` (layering rule 18). Mailpit joins the local Compose file. Production SMTP is settled as Amazon SES over SMTP (OD-08 in [open-decisions.md](../../docs/standards/open-decisions.md), [delivery.md](../../docs/standards/delivery.md#planned)) and is set up at the `production-deploy` milestone.
- **`user` gains** Email verification, Password reset, two new events, `UserApi.isEmailVerified(userId)` and five error codes. Its register flow also publishes the verification event.
- **`platform`** is unchanged. The new limits are new named limits in its existing rate-limit configuration, applied through `RateLimitApi` (ADR-0025).
- Applying the verification gate belongs to checkout (step 11) and seller registration (step 6). This feature only provides the query and the error code.

### Verification code
- 6 digits, valid for 5 minutes. 5 wrong attempts burn it.
- One row per User: a new code replaces the previous one.
- Stored as HMAC-SHA256 with a server-side secret, never as a plain hash, because a plain hash of a 6-digit number is reversed in milliseconds.
- Register publishes `EmailVerificationRequestedEvent` alongside `UserRegisteredEvent`. `UserRegisteredEvent` is unchanged and still carries no secret.

### Password reset
- A 256-bit random token, stored as SHA-256, single-use, valid for 30 minutes. One row per User: a newer request replaces the older token.
- The Reset link is `{marketplace.frontend.base-url}/reset-password?token=…`. The frontend page POSTs `{token, newPassword}` and strips the token from the URL.
- A successful reset:
  - sets the password;
  - deletes the token;
  - revokes every Session;
  - clears the login lockout (count and `locked_until`);
  - sets `email_verified_at` if it's empty;
  - returns 204 without issuing tokens.
- The new password follows register's rules (8–128), and reusing the old one is allowed.
- A locked account may reset. A suspended User may not: step 3 decided it ([admin-user-management](../admin-user-management/spec.md), decision 8).
- The reset request always returns 202 with the same body. An unknown email does comparable work and publishes nothing, so known and unknown emails look the same.

### Events
All are records in `user`'s public API (ADR-0026):
- `EmailVerificationRequestedEvent(userId, email, code, expiresAt)`: published at register and on each code request.
- `PasswordResetRequestedEvent(userId, email, token, expiresAt)`: published only for a known email.

The events carry the email address, so sending never waits on the Recipient directory. The registry deletes a publication once it completes (a global setting). A failed send throws, so the publication stays incomplete and is resubmitted. Duplicate sends after a crash are accepted and not deduplicated. A code or token is never logged.

### Recipient directory
- One row per User: `userId` (key), `email`, `displayName`.
- Projected from `UserRegisteredEvent` by upserting on `userId`.
- Step 5 adds `UserEmailChangedEvent` to keep it up to date.

### Emails
Vietnamese only, rendered by Thymeleaf with an HTML part and a plain-text part. The from-address and the frontend base URL are configuration properties.

### Schema
All changes ship as new Flyway migrations.
- `identity.users.email_verified_at timestamptz NULL`. Email change in step 5 sets it back to NULL. *Amended 2026-12-01 by [profile-and-avatar](../profile-and-avatar/spec.md): the email switches only once the new address is proven, which sets `email_verified_at` to now.*
- `identity.email_verification_codes`: one row per User, with a code hash, `expires_at` and `attempts`.
- `identity.password_reset_tokens`: one row per User, with a token hash and `expires_at`.
- `notification`'s schema: the Recipient directory table.

### API contract

| Method and path | Auth | Success | Failures |
|---|---|---|---|
| `POST /api/v1/me/email-verification/code` | access token | 202 `{expiresAt}` | 409 `USER_EMAIL_ALREADY_VERIFIED`, 429 |
| `POST /api/v1/me/email-verification` `{code}` | access token | 204, idempotent once verified | 422 `USER_VERIFICATION_CODE_INVALID`, 422 `USER_VERIFICATION_CODE_EXPIRED` |
| `POST /api/v1/auth/password-reset/request` `{email}` | public | 202, always | 429 |
| `POST /api/v1/auth/password-reset` `{token, newPassword}` | public | 204 | 422 `USER_RESET_TOKEN_INVALID`, 400 `VALIDATION_FAILED`, 429 |

`USER_EMAIL_NOT_VERIFIED` (403) is declared now for steps 6 and 11. The codes go in `user`'s error code enum, and the committed OpenAPI spec is regenerated.

When each code applies:
- `USER_VERIFICATION_CODE_INVALID`: the code is wrong and attempts remain.
- `USER_VERIFICATION_CODE_EXPIRED`: the code is expired, burned, replaced or was never sent.
- `USER_RESET_TOKEN_INVALID`: the token is unknown, expired, used or replaced. It's one code, so the failure reveals nothing about which case it was.

### Rate limits

| Endpoint | Per IP | Per account |
|---|---|---|
| send Verification code (including the one sent at register) | 20 / hour | 1 / minute and 5 / hour per User |
| reset request (existing values) | 10 / hour | 3 / hour per email, applied whether or not the email exists |
| reset submit | 20 / hour | — |

Wrong codes need no separate limit, because burning the code and the send limits already bound guessing.

### Cleanup
The existing daily ShedLock Session cleanup job also deletes codes and tokens that expired more than a day ago.

## Testing Decisions

### What a good test is here
A test exercises behaviour a client or User can observe: HTTP status and Problem Details `code`, the email that would be sent, and whether signing in or refreshing still works afterwards. It reads the code or link out of the captured email, the way a User would, rather than reading hashes from the database. The database is read directly only where nothing outside can observe the state, as `IdentityDb` already does for lockout and Sessions.

### Seams
1. **The HTTP API in the full app, with outgoing mail captured.** This is the main seam, and it covers nearly every story.
   - Tests use `@IntegrationTest` with `MockMvc`, on the shared Postgres container.
   - The one new seam is a recording `MailSender` test double in place of the SMTP adapter, so no Mailpit in CI. It's the only external system this feature touches.
   - Because listeners run asynchronously after commit, a test waits with **Awaitility** (newly allowed as a test dependency, at the version Spring Boot manages) until the expected email has been captured.
2. **`notification` module test** with `@ApplicationModuleTest` and the Modulith `Scenario`. It covers only the Recipient directory, which nothing reads yet: delivering `UserRegisteredEvent` twice leaves one row with the latest values. testing.md requires this duplicate-delivery test for every listener.
3. **The cleanup job called directly**, as `SessionCleanupIT` does.

### A movable test clock (prefactor)
Expiry is tested by moving time forward, not by backdating rows.
- The shared test infrastructure's fixed `Clock` becomes a test clock that starts at `TestInfrastructure.NOW`, can be advanced by a duration, and is reset to `NOW` after every test.
- Existing tests that rely on `NOW` keep working unchanged.
- Because the clock is shared by the cached application context, a test must never leave it moved, which is what the reset guarantees. Test classes don't run in parallel today, and must not while the clock is shared.
- Bucket4j measures real time, not the application `Clock`. Moving the clock therefore doesn't refill buckets, and limit tests only assert that a 429 is returned.

### Conventions to follow (from the existing tests)
- Full-context tests are `*IT`. Unit tests are `*Test`, with no Spring context or container (enforced by `TestNamingConventionTest`).
- `@DisplayName` sentences, `// given / when / then` sections, one behaviour per test, and constructor injection in test classes.
- A class Javadoc names the ticket it covers.
- Tables are truncated between tests ([testing.md](../../docs/standards/testing.md#infrastructure)). A test still registers its own User with `AuthSupport.newEmail()`, and limit tests use their own client addresses, because buckets live as long as the context.
- The `test` profile sets every limit very high. Each new limit gets a high test value there. A test that exercises a limit lowers only that limit with `@TestPropertySource`, as `AuthRateLimitIT` does.
- Helpers go in `testsupport`:
  - `AuthSupport` drives the endpoints;
  - `IdentityDb` reads or arranges `identity` rows;
  - a captured-mail helper extracts the code or token from an email.
- Postgres only, through Testcontainers. Mockito only at module API boundaries.

### Modules tested and prior art
- **`user`, through the API.** Prior art: `RegisterAndLoginIT`, `LoginLockoutIT`, `ChangePasswordIT`, `AuthRateLimitIT`, `SessionCleanupIT`.
- **`notification`, through the module test.** No prior art yet: this is the first `@ApplicationModuleTest`.
- One end-to-end story: register, read the captured code email, verify, and see `isEmailVerified` true.

## Out of Scope

- Applying the verification gate in checkout (step 11) and seller registration (step 6).
- Email change and `UserEmailChangedEvent` (step 5; it sets `email_verified_at` to now instead of resetting it, per the profile-and-avatar spec).
- A suspended User and Password reset: decided in step 3, [admin-user-management](../admin-user-management/spec.md), decision 8.
- Google sign-in counting as verified (step 19).
- Production SMTP: owned by the `production-deploy` milestone. The provider is decided: Amazon SES over SMTP (OD-08, [delivery.md](../../docs/standards/delivery.md#planned)).
- A verification link, other languages, a per-User locale, and password history: not planned, with no owner. The reason was not recorded when this spec was written, so it is not invented here (standards review S17).
- Deduplicating repeated emails: rejected. Delivery is at-least-once and a repeated email is accepted (see the Reliability requirement and ADR-0026).

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Movable test clock and Awaitility](issues/01-movable-test-clock.md) | — |
| 02 | [Register sends a Verification code, and the User verifies it](issues/02-register-sends-verification-code.md) | 01 |
| 03 | [Rules for the Verification code](issues/03-verification-code-rules.md) | 02 |
| 04 | [Password reset](issues/04-password-reset.md) | 02 |
| 05 | [Recipient directory](issues/05-recipient-directory.md) | 02 |
| 06 | [Cleanup of expired codes and tokens](issues/06-code-and-token-cleanup.md) | 03, 04 |

Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- testing.md says tables are truncated between tests, and that stays the rule. The existing tests isolated with unique data instead, and the test infrastructure is being aligned with the standard (standards review IMP-05, S7).
- ADR-0026 records why plaintext secrets travel in events, and why completed publications are deleted.
- The test clock change touches shared test infrastructure, so it lands first and on its own.
- **Decided 2026-12-19: a late, replaced or used event still sends its email.** The listener does not suppress a stale Verification, Reset or Email change event, so the stale-suppression requirements (NTF-24..32 in the test inventory) are not required. `StaleEmailSuppressionIT` was deleted with this decision (architecture-review ticket 01). A User who gets an older code or link sees it rejected at the endpoint, as the other stories already say.
