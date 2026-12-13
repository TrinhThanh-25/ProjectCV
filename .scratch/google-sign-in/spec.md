# Google sign-in

Status: done. Frozen as a record on 2026-12-05 (specs.md#lifecycle): every ticket is closed with its tests named, after the standards review. A later behaviour change updates the standards and CONTEXT.md.
Grilling: agreed with the user on 2026-11-30. Q1 (the flow) is recorded in ADR-0028. The user accepted every other recommendation (decisions 2–13) and the test seams as written.
Roadmap: step 19 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). The one item it must settle is linking to an existing account with the same email (decision 2).
Blocked by: `accounts-and-auth` (step 1), `email-verification-and-reset` (step 2), `admin-user-management` (step 3, for Account status), and step 5 (email change, for story 9).
Rules: [ADR-0028](../../docs/adr/0028-google-sign-in-by-id-token-exchange.md), [ADR-0006](../../docs/adr/0006-jwt-with-rotating-refresh-tokens.md), [security.md](../../docs/standards/security.md#login-and-account). Terms: [CONTEXT.md](../../CONTEXT.md).

This spec is written against the state after step 18. Each issue is checked against the existing code when it is picked up.

## Problem Statement

Signing up and signing in both need a password, and a new User must also type a Verification code before they can check out. Many buyers already have a Google account and would rather tap one button than make up and remember another password. Each extra step at sign-up loses some of them.

Doing it carelessly is dangerous. If an email that matches an existing User is enough to sign in to that User, then whoever registered that email first, without ever proving they own it, could end up sharing an account with its real owner.

## Solution

On the web or in the mobile app, a visitor taps "Sign in with Google". The app gets proof from Google of who they are and sends it to the backend.

- **No User with that Google account or email:** a new User is created with the `BUYER` role. Their email counts as verified, they have no password, and they're signed in.
- **Returning:** a User who signed in with Google before is recognised by their Google account, even if either email has changed since. They're signed in.
- **Email matches a verified User:** Google is linked to that User and they're signed in. From then on either method works.
- **Email matches an unverified User:** the visitor has just proved they own the inbox, and whoever set that User's password never did. The password is removed and every Session is ended before Google is linked. The rightful owner can set a password again with a Password reset.

Each Google sign-in opens a Session exactly like login does: the same token response, the same cookie or body delivery, the same refresh, logout and sessions list. A User who has no password can set one with a Password reset.

## User Stories

### Signing in with Google
1. [P1] As a visitor, I want to sign in with my Google account, so that I don't need a new password for this marketplace.
   - Independent test: POST a valid test-signed ID token for an unknown Google account to `/api/v1/auth/google`; get 200 and a token response, and the access token works on a `/api/v1/me/**` call.
2. [P1] As a visitor signing in with Google for the first time, I want my account created with the `BUYER` role, so that I can shop right away.
   - Independent test: after story 1, the access token's `roles` is `["BUYER"]`.
3. [P1] As a new Google User, I want my email to count as verified, so that I'm not asked to prove an inbox Google already vouched for.
   - Independent test: after story 1, `UserApi.isEmailVerified` is true, and no `EmailVerificationRequestedEvent` was published.
4. [P1] As a new Google User, I want my display name taken from my Google profile, so that I don't have to type it.
   - Independent test: a token with `name` "Alice Nguyen" creates a User with that display name; a token without `name` uses the email's local part.
5. [P1] As a browser client, I want the Google sign-in response to match login's (the access token in the body, the Refresh token in the strict cookie), so that one piece of client code handles every sign-in.
   - Independent test: without `X-Client-Type`, the body has `accessToken`, `tokenType`, `expiresIn` and no `refreshToken`, and the refresh cookie is set.
6. [P1] As a mobile client sending `X-Client-Type: mobile`, I want both tokens in the body and no cookie, so that I can keep them in secure storage.
   - Independent test: with the header, the body has `refreshToken` and no cookie is set.
7. [P1] As a returning Google User, I want to be recognised by my Google account, so that I land in the same account every time.
   - Independent test: two Google sign-ins with the same `sub` give access tokens with the same `sub` claim, and one User row.
8. [P2] As a Google User whose Google email changed, I want to land in my existing account, so that a Gmail rename doesn't split my history.
   - Independent test: sign in with `sub` S and email A, then with `sub` S and email B; same User, and the stored email is still A.
9. [P2] As a Google User who changed my email here (step 5), I want Google sign-in to keep working, so that the two emails needn't match. *(Built and tested by [profile-and-avatar ticket 05](../profile-and-avatar/issues/05-after-the-switch-and-recipient-directory.md) (ticket 07 before the 2026-12-13 revision), because it needs the Email change. No Google sign-in ticket covers it.)*
   - Independent test: create through Google, change the email through the profile API, sign in with the same `sub`; same User.
10. [P1] As a new Google User, I want other modules told I registered, so that I'm in the Recipient directory like any other User.
    - Independent test: story 1 publishes `UserRegisteredEvent` with the User ID, the normalised email and the display name.

### Rejected tokens
11. [P1] As the platform, I want an ID token whose signature, issuer, audience or expiry is wrong refused, so that only Google-issued tokens meant for our apps sign anyone in.
    - Independent test: each of a wrongly signed token, a wrong `iss`, an `aud` outside the allowlist, and an expired token gets 401 `USER_GOOGLE_TOKEN_INVALID`, and no User is created.
12. [P1] As the platform, I want a Google email that Google hasn't verified refused, so that nobody signs in as an address they don't own.
    - Independent test: `email_verified: false` (or missing) gets 403 `USER_GOOGLE_EMAIL_NOT_VERIFIED`, and no User is created or linked.
13. [P1] As the platform, I want tokens accepted from every one of our client IDs (web, Android, iOS), so that each app can sign in.
    - Independent test: with two client IDs configured, a token for either `aud` is accepted.
14. [P2] As a client, I want a missing or blank `idToken` to give a field-level validation error, so that I can tell a client bug from a bad token.
    - Independent test: `{}` gets 400 `VALIDATION_FAILED` naming `idToken`.
15. [P2] As a client, I want a clear 503 when Google's signing keys can't be fetched, so that I can show "try again later" and suggest password login.
    - Independent test: with the key source failing, the call gets 503 `USER_GOOGLE_UNAVAILABLE`, and password login still works.

### Linking to an existing User
16. [P1] As a verified User who registered with a password, I want Google sign-in with the same email to sign me in to my existing account, so that I don't end up with two accounts.
    - Independent test: register and verify `a@x.com`, then Google sign-in with email `a@x.com`; the token's `sub` is the existing User, the password still logs in, and the existing Sessions still refresh.
17. [P1] As the rightful owner of an email that someone else registered first without verifying, I want my Google sign-in to cut them off, so that they can't share my account (pre-account-takeover).
    - Independent test: register `a@x.com` unverified and keep its Refresh token; Google sign-in with `a@x.com`. The old Refresh token now gets 401, login with the old password gets 401 `USER_INVALID_CREDENTIALS`, the User is verified, and the new Session works.
18. [P1] As a User linked through the unverified branch, I want any Login lockout cleared, so that the lock someone else caused doesn't follow me.
    - Independent test: lock the unverified User with 5 wrong passwords, then Google sign-in with its email; after a Password reset, the new password logs in at once.
19. [P2] As a User, I want a Google account that's linked to another User to stay there, so that a second Google account with my email can't take over my link.
    - Independent test: User U linked to `sub` S1; a token with `sub` S2 and U's email gets 409 `USER_GOOGLE_ACCOUNT_CONFLICT`, and U's link is unchanged.

### Users without a password
20. [P1] As a Google User with no password, I want password login for my email to fail like a wrong password, so that nobody can tell how my account signs in.
    - Independent test: login with a Google-only User's email and any password gets the same 401 body as an unknown email.
21. [P2] As a Google User with no password, I want to set one through a Password reset, so that I can also sign in without Google.
    - Independent test: request a Reset link for a Google-only User, submit a new password, then log in with it.
22. [P2] As a Google User with no password, I want change password to say I have none, so that the app can send me to Password reset instead.
    - Independent test: `POST /api/v1/me/password` as a Google-only User gets 422 `USER_PASSWORD_NOT_SET`, and no Session is revoked.

### Account status, lockout and sessions
23. [P1] As an Admin, I want a suspended User refused at Google sign-in exactly as at login, so that Google isn't a way around suspension.
    - Independent test: suspend a Google User, then sign in with Google; get the same status and code as a suspended login, and no Session is created.
24. [P2] As a User under Login lockout, I want Google sign-in to still work, so that someone guessing my password can't keep me out of an account Google can vouch for.
    - Independent test: lock a verified, linked User; Google sign-in succeeds and the lockout still blocks password login.
25. [P2] As a Google User, I want my Google Sessions in my sessions list and revocable like any other, so that I can manage every device the same way.
    - Independent test: after Google sign-in, `GET /api/v1/me/sessions` lists it, and revoking it makes its Refresh token fail.

### Abuse protection
26. [P2] As the platform, I want Google sign-in rate-limited per IP, so that it can't be used to create Users or hammer Google's keys in bulk.
    - Independent test: past the limit, the next call gets 429 `RATE_LIMITED` with `Retry-After`.

### Priorities and independent tests

The P1 stories 1–7, 10–13, 16, 17, 18, 20 and 23 are a viable slice on their own: a new or returning Google User signs in, bad tokens are refused, and linking is safe. The P2 stories add email-change resilience, conflicts, password-less management, lockout interplay, the sessions list check, the 503 and the rate limit.

## Non-Functional Requirements

| Area | Requirement | How it's tested |
|---|---|---|
| Security | An ID token is accepted only with a valid Google signature, `iss` `https://accounts.google.com` or `accounts.google.com`, an `aud` in the configured allowlist, an unexpired `exp` (default clock skew), and `email_verified: true` (stories 11–13). | API tests with test-signed tokens. |
| Security | An existing User is matched on email only when Google says the email is verified. When the matched User is unverified, the takeover (password removed, Sessions revoked, lockout cleared) commits in the same transaction as the link (story 17). | API test, plus review. |
| Security | A Google-only User fails password login with the identical 401 body and the dummy-hash timing of an unknown email (story 20). | API test comparing bodies. |
| Security | The access token is the same as login's: no email, no Google `sub`, no other PII. | Existing token claim test, run for a Google sign-in. |
| Limits | Google sign-in per IP: 20 / minute, a configuration property. | API test (story 26). |
| Limits | Display name from Google is trimmed and truncated to 100 characters; a blank `name` falls back to the email's local part. | API test. |
| Timing | None of our own. ID tokens live as long as Google sets (about an hour). Google's keys are cached and refetched on an unknown `kid`. | Review. |
| Concurrency | Two first-time Google sign-ins with the same `sub` create one User: the unique constraints on `google_sub` and on email decide, and the loser retries as a returning sign-in or gets 409. The unverified takeover locks the User row, and the row count of `markEmailVerified` decides whether the password, the lockout and the Sessions are cleared. A password login or a password change racing the takeover locks the row only while its hash is still the one it checked, and is refused otherwise (commit fc89c35). | API test with two concurrent calls (`GoogleSignInIT`); `GoogleTakeoverRaceIT` for the takeover against a password login and a password change. |
| Performance | None set. No password hash runs on the Google path. | none |
| Retention | A Linked Google account lives as long as its User. | none |
| Observability | The ID token and Google `sub` are never logged. An email in a log is masked. A rejected token is logged at `INFO` with the reason (signature, issuer, audience, expiry, unverified), never with the token. | Review. |

## Implementation Decisions

### Modules
- **`user`** owns all of it: the endpoint, ID-token checking, the Linked Google account, and every linking decision. Nothing new is public from `user` except error codes. It keeps publishing `UserRegisteredEvent` for new Users.
- **`platform`** gives nothing new. `RateLimitApi` serves the new limit. The backend's own access tokens are still minted through `AccessTokenApi`.
- The ID token is checked with the Nimbus JOSE support that the resource server dependency already brings, configured with Google's JWKS URI. It is a separate decoder from the one that verifies our own access tokens, and it is never used as a resource-server decoder.

### Settled in grilling

| # | Decision | Agreed | Recorded in |
|---|---|---|---|
| 1 | The client sends a Google ID token to `POST /api/v1/auth/google`. There is no server-side redirect flow. | user, Q1 | [ADR-0028](../../docs/adr/0028-google-sign-in-by-id-token-exchange.md), [security.md](../../docs/standards/security.md#login-and-account) |
| 2 | A verified Google email that matches an existing User links to it. If that User is verified, it links and nothing else changes. If it's unverified, the password and the lockout are cleared, every Session is revoked, `email_verified_at` is set, and then it links. | user, Q2 (option b) | this spec |
| 3 | A Linked Google account is keyed by Google `sub`, not by email. Once linked, sign-in matches on `sub` only. Neither Google's email nor ours is updated or compared afterwards. | user | this spec, CONTEXT.md |
| 4 | A User has at most one Linked Google account, and a Google account is linked to at most one User. A different `sub` arriving with the email of a User who already has one is 409 `USER_GOOGLE_ACCOUNT_CONFLICT`. | user | this spec |
| 5 | A new User from Google: role `BUYER`, no password, `email_verified_at` set to now, display name from `name` (else the email's local part). It publishes `UserRegisteredEvent` and no `EmailVerificationRequestedEvent`. | user | this spec |
| 6 | The response is 200 with the shared token response for both new and returning Users. There is no "created" flag. | user | this spec |
| 7 | A User may have no password. Password login for such a User is the ordinary 401 after a dummy hash. Change password answers 422 `USER_PASSWORD_NOT_SET`. A Password reset sets a first password. | user | this spec, CONTEXT.md |
| 8 | The Login lockout does not block Google sign-in (it blocks only actions that check a password), and Google sign-in doesn't reset the failure count. | user | this spec |
| 9 | Account status is checked exactly as at login, with the same response. | user | this spec |
| 10 | Bad signature, issuer, audience or expiry: 401 `USER_GOOGLE_TOKEN_INVALID`. Unverified email: 403 `USER_GOOGLE_EMAIL_NOT_VERIFIED`. Google keys unreachable: 503 `USER_GOOGLE_UNAVAILABLE`. | user | this spec |
| 11 | The audience allowlist is a configuration property (a list of client IDs). An empty list refuses every token with 401, so there's no special "disabled" mode. Under `local` it's empty unless set. | user | this spec |
| 12 | No `nonce` check. A replayed ID token needs the token itself, and whoever holds it already holds the user's Google sign-in on that client. | user | this spec |
| 13 | Per-IP rate limit 20 / minute, a configuration property, keyed by client IP like login. | user | this spec |

No ADR beyond ADR-0028. Decision 2 is a security rule a reader might wonder about, but it's a feature rule that's easy to change, and it's explained here and in security.md.

### Endpoint

| Method and path | Auth | Success | Notes |
|---|---|---|---|
| `POST /api/v1/auth/google` | public | 200, token response | Body: `idToken` (non-blank). Creates, recognises or links a User as decided above, then opens a Session. `X-Client-Type` delivery and the user agent are recorded as at login. |

### Error codes
Declared in the `user` module's enum.

| Code | Status | When |
|---|---|---|
| `USER_GOOGLE_TOKEN_INVALID` | 401 | The ID token is malformed, wrongly signed, from another issuer, for another audience, or expired. |
| `USER_GOOGLE_EMAIL_NOT_VERIFIED` | 403 | Google says the email isn't verified, or doesn't say. |
| `USER_GOOGLE_ACCOUNT_CONFLICT` | 409 | The email's User is already linked to a different Google account. |
| `USER_GOOGLE_UNAVAILABLE` | 503 | Google's signing keys can't be fetched and none are cached for the token's `kid`. |
| `USER_PASSWORD_NOT_SET` | 422 | Change password by a User who has no password. |

The cross-cutting codes used are `VALIDATION_FAILED` and `RATE_LIMITED`. A suspended User gets whatever step 3 answers at login.

### Schema
In schema `identity`, as new expand-only migrations.
- `users.password_hash` becomes nullable. Only an expand: existing rows keep their hash.
- `google_accounts`: `user_id` (unique, FK to `users`), `google_sub` (unique, non-blank), the audit columns. No Google email is stored. Deleted with its User.

### Behaviour that needs care
- **Order of checks:** validation, rate limit, token checks (signature, `iss`, `aud`, `exp`), `email_verified`, then find by `sub`, then find by email. Account status is checked on the User found or linked, before a Session opens.
- **Linking is one transaction:** the takeover, the link and the new Session commit together, so a failure leaves the unverified User untouched.
- **Concurrency** ([concurrency.md](../../docs/standards/concurrency.md)): the unverified takeover locks the User row, and a password login or password change racing it refuses to proceed once the hash it checked is gone (commit fc89c35). Creating and linking are settled by unique constraints on `google_accounts.google_sub`, `google_accounts.user_id` and `users.email`. A first sign-in that loses a race on `google_sub` reads the winner and continues as a returning sign-in. Losing on `user_id` means another Google account was just linked: 409.
- **Keys:** the decoder caches Google's JWKS and refetches on an unknown `kid`. Tests replace the key source, never the checks: `iss`, `aud` and `email_verified` are checked in our code on the decoded token.
- **Password-less checks:** login, change password and the dummy hash must handle a null hash without a `NullPointerException` and without a timing difference from an unknown email.

### Client requirements
- Get the ID token from Google Identity Services (web) or the native Google SDK (mobile) with our client ID for that platform, and send it once, right away.
- Treat 403 `USER_GOOGLE_EMAIL_NOT_VERIFIED` as "use another sign-in method", and 503 as "try again later or use your password".
- For 422 `USER_PASSWORD_NOT_SET`, offer Password reset.

## Testing Decisions

### What a good test is here
A test checks what a client sees: the status, the Problem Details `code`, the token response and cookie, and whether the new Session (and the old ones) still refresh. Linking is proven through the API, by which `sub` the access token carries and which credentials still work, not by reading the link table. Every test signs its own Google ID tokens with a test key, so no test calls Google.

### Seams
1. **The HTTP API in the full app** covers every story. This is the existing seam used by `RegisterAndLoginIT` and the other `user` ITs.
2. **One new test-only replacement: the Google key source.** In tests, the Google ID-token decoder trusts a test RSA key instead of Google's JWKS. It's the only thing replaced. Issuer, audience, expiry and `email_verified` checks still run, so stories 11–13 are real tests. A failing key source is swapped in for story 15.

### Conventions
- Test Google tokens are built with a small builder beside `TestJwt` in `testsupport`, with fields for `sub`, `email`, `email_verified`, `name`, `aud`, `iss` and `exp`.
- Each test makes its own `sub` and email, so tests don't depend on each other.
- Stories that need step 2 or step 3 (verification, reset, suspension) drive those through their own APIs, not the database.

### Modules tested and prior art
- **`user`, through the API:** one IT class per issue. Prior art: `RegisterAndLoginIT` (token delivery, identical 401 bodies, concurrency), `LoginLockoutIT`, `ChangePasswordIT` and `AuthRateLimitIT`.
- No `platform` changes, so no new `platform` tests.

## Out of Scope

- Linking or unlinking Google from account settings while signed in: rejected for now. Linking happens at sign-in, and there's no unlink. A later feature can add both.
- Importing the Google profile picture as the avatar: rejected. Avatars go through `media` (step 5), and the app can still offer an upload.
- Other providers (Facebook, Apple): removed in ticket 07. ADR-0006 names Google only.
- The server-side OAuth2 redirect flow: rejected in ADR-0028.
- A `nonce` check: rejected (decision 12).
- Showing the sign-in method on a Session in the sessions list: deferred, with no owner and no step. It would be added here as a P3 story if wanted. The reason it was left out was not recorded, so none is invented here (standards review S17).
- Storing Google's email or watching it change: rejected (decision 3).
- Google Workspace domain (`hd`) restrictions: rejected. The marketplace is public.

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Google sign-in for new and returning Users](issues/01-google-sign-in-new-and-returning.md) | steps 1–5 |
| 02 | [Link to an existing User, with the unverified takeover](issues/02-link-existing-user.md) | 01 |
| 03 | [Users without a password](issues/03-users-without-a-password.md) | 01 |
| 04 | [Rate limit and Google key outage](issues/04-rate-limit-and-key-outage.md) | 01 |

02, 03 and 04 can run in parallel once 01 is done. Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- The pre-account-takeover risk (story 17) is why decision 2 differs from "just link by email". The unverified User may already hold data from whoever registered first, such as a Cart, Addresses or Follows. That data stays with the account. It can't include Orders or a Shop, because both need a verified email. This is accepted.
- Decision 2 is also stated in security.md under "Login and account".
- A Password reset already counts as Email verification and clears the lockout (step 2). That's what makes it the way for a Google-only User to add a password, with nothing new to build.

## Comments
