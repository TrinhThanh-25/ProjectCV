# 01: Google sign-in for new and returning Users

**What to build:** A visitor taps "Sign in with Google" and the app sends the Google ID token to the backend. If nobody has used that Google account before, a new User is created with a verified email and no password, and signed in. If they have, they are recognised by their Google account, even if either email has changed since, and signed in. The response and delivery are the same as login's. A User with no password can't be logged in with a password, and nothing reveals how their account signs in.

**Blocked by:** None within this feature (can start immediately once roadmap steps 1–5 are built, which they are by step 19).

**Status:** done

Spec: [Google sign-in](../spec.md), stories 1–8, 10–14, 20, 23 and 25, decisions 1, 3, 5–7 and 9–12. Rules: [ADR-0028](../../../docs/adr/0028-google-sign-in-by-id-token-exchange.md), [security.md](../../../docs/standards/security.md#login-and-account).

- [x] `POST /api/v1/auth/google` is public and takes `idToken` (non-blank). A missing or blank one is 400 `VALIDATION_FAILED` naming `idToken`.
- [x] The ID token is checked against Google's signing keys (cached, refetched on an unknown `kid`), then in our own code: `iss` is `https://accounts.google.com` or `accounts.google.com`, `aud` is in the configured client ID allowlist, and `exp` hasn't passed. Any failure is 401 `USER_GOOGLE_TOKEN_INVALID`. An empty allowlist refuses every token.
- [x] `email_verified` false or missing is 403 `USER_GOOGLE_EMAIL_NOT_VERIFIED`, and nothing is created.
- [x] An unknown `sub` whose normalised email belongs to no User creates a User:
  - role `BUYER`, no password, `email_verified_at` set to now;
  - display name from `name`, trimmed and truncated to 100 characters, or the email's local part if blank or missing;
  - a Linked Google account for that `sub`;
  - `UserRegisteredEvent` published, and no `EmailVerificationRequestedEvent`.
- [x] An unknown `sub` whose email belongs to an existing User is not handled here. Return 409 `USER_GOOGLE_ACCOUNT_CONFLICT` for now, and ticket 02 replaces this with linking.
- [x] A known `sub` signs in its linked User. Google's email and ours are neither compared nor updated.
- [x] Account status is checked as at login, with the same response, before a Session opens.
- [x] Success is 200 with the shared token response. Delivery depends on `X-Client-Type` as at login, the user agent is recorded on the Session, and the Session appears in the sessions list and can be revoked.
- [x] Schema, in expand-only migrations: `identity.users.password_hash` becomes nullable, and `identity.google_accounts` (unique `user_id`, unique non-blank `google_sub`, audit columns) is added.
- [x] Password login for a User with no password runs the dummy hash and returns the identical 401 `USER_INVALID_CREDENTIALS` body, with no `NullPointerException`.
- [x] The Google client ID allowlist is a configuration property, empty by default.
- [x] The ID token and `sub` are never logged. A rejected token is logged at `INFO` with its reason only.
- [x] The new error codes are declared, `CONTEXT.md` terms are used, and the OpenAPI spec is regenerated.
- [x] Test support: a Google ID token builder beside `TestJwt` (`sub`, `email`, `email_verified`, `name`, `aud`, `iss`, `exp`), signed with a test RSA key. In tests, the Google key source trusts that key, and nothing else is replaced.
- [x] Tests, through the HTTP API:
  - a new User as a browser (body and cookie) and as mobile (both tokens in the body), with `roles` `["BUYER"]`, verified, and the event published;
  - the display name from `name`, and the local-part fallback;
  - the same `sub` twice gives one User, including with a changed Google email (the case of a User who changed their email through the profile API is story 9, covered by profile-and-avatar ticket 05 (ticket 07 before the 2026-12-13 revision));
  - each of a bad signature, wrong `iss`, `aud` not allowed, and expired token gives 401, and none creates a User;
  - a token for either of two configured client IDs is accepted;
  - unverified email gives 403;
  - a Google-only User's password login gives the same 401 body as an unknown email;
  - a suspended User is refused as at login;
  - the Google Session is listed and revocable.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 1–8, 10–14 (sign-in, tokens, display name) | `GoogleSignInIT.newUserAsBrowser`, `.newUserAsMobile`, `.newUserIsABuyerAndVerified`, `.displayNameFromName`, `.displayNameFallsBackToTheLocalPart`, `.returningUserIsTheSameUser`, `.changedGoogleEmailKeepsTheUser`, `.returningUserPublishesNoEvent` |
| Token checks | `GoogleSignInIT.wrongSignature`, `.wrongIssuer`, `.audienceNotAllowed`, `.expiredToken`, `.malformedToken`, `.bareIssuerIsAccepted`, `.everyConfiguredClientIdIsAccepted`; `GoogleIdTokenRulesTest` |
| Unverified email 403 | `GoogleSignInIT.unverifiedEmail`, `.missingEmailVerified`, `.emailVerifiedAsText` |
| Validation, suspended, Session | `GoogleSignInIT.missingIdToken`, `.suspendedUserIsRefused`, `.googleSessionIsListedAndRevocable`, `.googleSessionRefreshes` |
| Password login of a Google-only User | `GoogleSignInIT.passwordLoginOfAGoogleUserLooksLikeAnUnknownEmail` |
| NFR Security: no PII in the token | `GoogleSignInIT.accessTokenWorksAndHasNoPii` |

**Contended writes:** 

- **Two first-time sign-ins with one `sub`:** `GoogleSignInIT.concurrentFirstSignInsCreateOneUser`.

**Review note (2026-12-05):** Story 9 (a Google User who changed their email here) is no longer in this ticket: it is covered by profile-and-avatar ticket 05 (ticket 07 before the 2026-12-13 revision).
