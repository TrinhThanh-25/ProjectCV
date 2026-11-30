# 04: Password reset

**What to build:** a signed-out User asks for a Reset link by email, opens it, and sets a new password. The reset signs them out everywhere, lifts any login lockout and counts as Email verification. Nobody can use the request to find out which emails are registered.

**Blocked by:** 02 (Register sends a Verification code, and the User verifies it).

**Status:** ready-for-agent

Spec: [Email verification and password reset](../spec.md)

- [ ] A migration creates `identity.password_reset_tokens`: one row per User, a SHA-256 hash and `expires_at`.
- [ ] `POST /api/v1/auth/password-reset/request` `{email}`:
  - it always returns 202 with the same body, and the email is normalised as at register;
  - a known email gets a new 256-bit token, replacing any earlier one, and `PasswordResetRequestedEvent(userId, email, token, expiresAt)` is published;
  - an unknown email does comparable work and publishes nothing.
- [ ] `notification` sends the reset email with `{marketplace.frontend.base-url}/reset-password?token=…`. The token is never logged.
- [ ] `POST /api/v1/auth/password-reset` `{token, newPassword}`:
  - `newPassword` follows register's rules (8–128), and reusing the old one is allowed;
  - success returns 204 and issues no tokens;
  - success sets the password, deletes the token, revokes every Session, clears the lockout, and sets `email_verified_at` if it's empty;
  - an unknown, expired, used or replaced token returns 422 `USER_RESET_TOKEN_INVALID`.
- [ ] New limit: reset submit 20/hour per IP. The existing reset request limits (10/hour per IP, 3/hour per email) are applied whether or not the email exists. The `test` profile gets high values for each.
- [ ] The error code is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the API with captured mail:
  - after a reset, the new password logs in, the old one doesn't, and old refresh tokens fail;
  - the token works once;
  - after moving the clock past 30 minutes, the token is invalid;
  - a newer request makes the older link invalid;
  - a locked account can reset and then log in;
  - an unverified User is verified after a reset;
  - unknown and known emails get identical responses, and only the known one gets an email;
  - with lowered limits, the request and submit limits return 429.
