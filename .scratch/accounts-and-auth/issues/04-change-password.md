# Change password

Status: ready-for-agent
Blocked by: 01, 05
Spec: [Accounts and auth](../spec.md)

## What

A signed-in User changes their password by giving the current one. Every other Session is signed out.

## Acceptance criteria

- [ ] `POST /api/v1/me/password` with `currentPassword` and `newPassword` (8–128) returns 204.
- [ ] On success, it revokes every Session except the current one (`sid`). The current Session keeps working, and no new tokens are issued.
- [ ] A wrong `currentPassword` returns 422 `USER_CURRENT_PASSWORD_INCORRECT` and counts as a failed attempt toward the login lockout.
- [ ] While the account is locked, change password returns 423 `USER_LOGIN_LOCKED`, even with the right current password.
- [ ] `USER_CURRENT_PASSWORD_INCORRECT` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests:
  - other Sessions' refresh tokens fail after a change, and the current one still refreshes;
  - five wrong current passwords lock login;
  - the old password no longer logs in.
