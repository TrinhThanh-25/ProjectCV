# 03: Start and prove an Email change, with its refusals

**What to build:** a User starts an Email change with their current password and the new address. The address becomes their Pending email, and a Verification code is emailed to it. The old address keeps working until the User proves the code, and then the email switches in one step and counts as Email verification. The start and the proof refuse clearly when the password is wrong or missing, the account is locked, the address is taken or unchanged, or the code is wrong or expired. All of it is in `identity`. Covers stories 10–16 (P1).

**Blocked by:** 01

**Status:** done

Spec: [Profile and avatar](../spec.md) (Email change rules, Schema, API contract)

### Main flow
- [x] A new `identity` migration (expand only) creates `email_change_codes`, mirroring `email_verification_codes`: a unique `user_id` with a foreign key to `users` that cascades on delete, `pending_email varchar(254)`, `code_hash`, `expires_at`, `attempts` (CHECK ≥ 0), `created_at` and `updated_at`. persistence.md's table ownership map and `TableOwnershipTest` list it under `identity`.
- [x] `POST /api/v1/me/email-change { newEmail, currentPassword }`:
  - the password check runs outside any transaction, as in change password;
  - the address is trimmed and lower-cased;
  - it upserts the caller's one Pending email row with an HMAC of a new 6-digit code, an `expires_at` 5 minutes ahead (the existing Verification code properties) and zero attempts;
  - it publishes `EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt)` (ADR-0026), a record in `identity`'s root package annotated `@NamedInterface("events")`;
  - it returns 202 with no body.
- [x] `notification` listens to `EmailChangeRequestedEvent` and emails the code to the Pending email. The email is Vietnamese, with HTML and plain-text parts.
- [x] `POST /api/v1/me/email-change/verify { code }`, given a valid code, runs one transaction that:
  - conditionally deletes the row on its ID and `expires_at > now` (ADR-0029);
  - sets `email` to the Pending email and `email_verified_at` to now;
  - publishes `UserEmailChangedEvent(userId, oldEmail, newEmail, changedAt)`;
  - returns 200 with the User view.
- [x] `GET /api/v1/me` shows an unexpired Pending email in `pendingEmail`, and null otherwise.
- [x] The switch doesn't touch Sessions, refresh tokens, the password, the lockout or the Linked Google account.
- [x] Logs mask emails, never contain the code, and record the User ID and the outcome of a switch.

### Refusals
- [x] Start, in the spec's order:
  - no password returns 422 `IDENTITY_PASSWORD_NOT_SET`;
  - a locked account returns 423 `IDENTITY_LOGIN_LOCKED` with `Retry-After`;
  - a wrong password returns 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT` and counts a failed attempt;
  - a suspended User returns 403 `IDENTITY_ACCOUNT_SUSPENDED`, after the password check;
  - the current address, after normalising, returns 422 `IDENTITY_EMAIL_UNCHANGED`;
  - another User's address returns 409 `IDENTITY_EMAIL_TAKEN`;
  - a malformed address or one over 254 characters returns 400 `VALIDATION_FAILED`.
- [x] Prove:
  - a wrong code increments attempts and returns 422 `IDENTITY_VERIFICATION_CODE_INVALID`, and the fifth wrong attempt burns the row and returns `IDENTITY_VERIFICATION_CODE_EXPIRED`;
  - no row, an expired row or a burned row returns 422 `IDENTITY_VERIFICATION_CODE_EXPIRED`.
- [x] The wrong-code attempt increment is a conditional update that carries its guard (unexpired and under 5 attempts; ADR-0029). The row count decides the response, so parallel wrong codes can't push `attempts` past 5.
- [x] `IDENTITY_EMAIL_UNCHANGED` (422) is added to `IdentityErrorCode`.
- [x] The committed OpenAPI spec is regenerated.

### Tests (HTTP seam, code read from the mail captured for the new address)
- [x] After the start, the old email and password still sign in, and `GET /api/v1/me` shows `pendingEmail`.
- [x] After the proof, the User view shows the new email, `emailVerified: true` and `pendingEmail: null`; the new address signs in, and the old one returns 401.
- [x] An unverified User who completes an Email change ends up verified.
- [x] The stored code is a hash, not the plaintext (`IdentityDb`).
- [x] A log capture of the flow holds neither the code nor an unmasked email.
- [x] Five wrong passwords, then a sixth attempt, return 423, and signing in is locked too.
- [x] The current address in different case returns `IDENTITY_EMAIL_UNCHANGED`; a taken address returns 409, and no code is sent.
- [x] A wrong code, then the right one, still switches; five wrong codes burn the right one.
- [x] More than 5 wrong codes sent together (`RaceSupport.raceAll`) leave `attempts` at most 5, the row burned, and the right code refused afterwards.
- [x] More than 5 wrong passwords sent together lock the account and leave the failed-attempt count at the threshold or above.
- [x] A code proven after moving the test clock 5 minutes and 1 second ahead returns `IDENTITY_VERIFICATION_CODE_EXPIRED`.
- [x] A password-less Google User gets `IDENTITY_PASSWORD_NOT_SET`.

## Requirements → tests

The tests exist.

| Requirement | Test |
|---|---|
| Story 10 | `EmailChangeIT.startSendsCodeToPendingAddress` |
| Story 11 | `EmailChangeIT.oldAddressStillSignsInWhilePending` |
| Story 12 | `EmailChangeIT.proofSwitchesEmailAndVerifies`, for a verified and an unverified User |
| Story 13 | `EmailChangeRefusalsIT.wrongPasswordIsRefusedAndLocks` |
| Story 14 | `EmailChangeRefusalsIT.takenAndUnchangedAddressesAreRefused` |
| Story 15 | `EmailChangeRefusalsIT.wrongCodeThenRightCode`, `fiveWrongCodesBurnTheRightOne`, `expiredCodeIsRefused` |
| Story 13 (suspended) | `EmailChangeRefusalsIT.suspendedUserIsRefused` |
| Story 16 | `EmailChangeRefusalsIT.passwordlessUserIsToldToSetOne` |
| NFR Security: the code is stored as an HMAC | `EmailChangeIT.storedCodeIsAHash` through `IdentityDb` |
| NFR Security: a Pending email signs nobody in | `EmailChangeIT.pendingAddressCannotSignIn` |
| NFR Security: a Pending email reserves nothing | `EmailChangeLifecycleIT.addressTakenBeforeProofIsRefused`, `EmailChangeProveRaceIT.twoUsersProveTheSameAddress` |
| NFR Timing: code valid 5 minutes, burned after 5 wrong attempts | `EmailChangeRefusalsIT` with the movable test clock |
| NFR Concurrency: the attempt counter carries its guard | `EmailChangeAttemptRaceIT.parallelWrongCodesBurnTheRowOnce` |
| NFR Observability: no code, the User ID and the outcome of every proof | `EmailChangeLoggingIT.noSecretsInLogs`, `failedProofsLogTheirOutcome` |
| Required test: lockout threshold race | `EmailChangeRefusalsIT.parallelWrongPasswordsLockTheAccount` |
| Required test: heavy read, N+1 guard | `MeIT.queryCountIsConstant` (ticket 01), run with a Pending email present |
| Required test: event listener delivered twice | `EmailChangeCodeMailModuleIT.codeListenerDeliveredTwice` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (existing) |

**Contended writes:**

- **The wrong-code attempt counter** (burn after 5). A conditional update carries its guard (ADR-0029). `EmailChangeAttemptRaceIT` sends more than 5 wrong codes together with `RaceSupport.raceAll`, then asserts that `attempts` is at most 5, the row is burned, and the right code is refused afterwards.
- **Wrong-password count toward Login lockout.** It reuses the existing atomic increment from Login lockout. The test sends more than 5 wrong passwords together and asserts the account is locked and the failed-attempt count was not undercounted.
- The start's upsert and the proof's switch are race-tested in ticket 04.
