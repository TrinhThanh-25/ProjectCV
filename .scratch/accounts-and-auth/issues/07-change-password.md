# 07: Change password

**What to build:** A signed-in User changes their password by giving their current one. Every other Session is signed out, and the one they're using keeps working. Wrong current passwords count toward the Login lockout.

**Blocked by:** 05 (Logout and the sessions list), 06 (Login lockout)

**Status:** done

Spec: [Accounts and auth](../spec.md), stories 36–38 and 43, decisions 18 and 20.

- [x] `POST /api/v1/me/password` needs an access token. It takes `currentPassword` and `newPassword` (8–128 characters) and returns 204.
- [x] On success, it sets the new Argon2id hash, resets the failure count, and revokes every Session except the current one (`sid`). The current Session keeps working, and no new tokens are issued.
- [x] A wrong `currentPassword` returns 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT`, changes nothing else, and counts as a failed attempt toward the Login lockout. The count survives the error.
- [x] While the account is locked, change password returns 423 `IDENTITY_LOGIN_LOCKED` with `Retry-After`, even with the right current password (decision 20).
- [x] The slow password hash runs outside any transaction.
- [x] `IDENTITY_CURRENT_PASSWORD_INCORRECT` is declared, and the OpenAPI spec is regenerated.
- [x] Tests, through the HTTP API:
  - after a change, other Sessions' Refresh tokens fail and the current one still refreshes;
  - the old password no longer logs in and the new one does;
  - a wrong current password gives 422 and changes nothing;
  - five wrong current passwords lock login, and a locked account then can't change its password;
  - validation of `newPassword`;
  - the endpoint needs an access token.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 36–37 (change signs others out) | `ChangePasswordIT.changePassword` |
| Story 38 (wrong current password, no change) | `ChangePasswordIT.wrongCurrentPassword` |
| Story 43 (lockout, 423) | `ChangePasswordIT.wrongPasswordsCountTowardsTheLockout` |
| Validation and token required | `ChangePasswordIT.validationAndAuthentication` |
| Race with a Suspension or the Google takeover | `SuspensionRaceIT.changeWaitsForAnOpenSuspend`, `GoogleTakeoverRaceIT.changesRacingTheTakeoverSetNoPassword` |

**Contended writes:** 

- **Wrong passwords counting toward the lockout:** the same atomic count as ticket 06.
- **A change racing a Suspension or the Google takeover:** `SuspensionRaceIT.changeWaitsForAnOpenSuspend` and `GoogleTakeoverRaceIT.changesRacingTheTakeoverSetNoPassword`.
