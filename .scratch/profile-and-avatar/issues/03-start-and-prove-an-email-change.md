# 03: Start and prove an Email change

**What to build:** a User starts an Email change with their current password and the new address. The address becomes their Pending email, and a Verification code is emailed to it. The old address keeps working until the User proves the code, and then the email switches in one step and counts as Email verification. This ticket covers only the main flow; ticket 04 adds the refusals. Covers stories 9–11 (P1).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Email change rules, Schema, API contract)

- [ ] A new `user` migration (expand only) creates `identity.email_change_codes`, mirroring `identity.email_verification_codes`. It has a unique `user_id` with a foreign key that cascades on delete, `pending_email varchar(254)`, `code_hash`, `expires_at`, `attempts` (CHECK ≥ 0), `created_at` and `updated_at`.
- [ ] `PUT /api/v1/me/email { newEmail, currentPassword }`:
  - the password check runs outside any transaction, as in change password;
  - the address is trimmed and lower-cased;
  - it upserts the caller's one Pending email row with an HMAC of a new 6-digit code, an `expires_at` 5 minutes ahead (the existing Verification code properties) and zero attempts;
  - it publishes `EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt)` (ADR-0026);
  - it returns 202 `{ pendingEmail, expiresAt }`.
- [ ] `notification` listens to `EmailChangeRequestedEvent` and emails the code to the Pending email. The email is Vietnamese, with HTML and plain-text parts.
- [ ] `POST /api/v1/me/email/verify { code }`, given a valid code, runs one transaction that:
  - conditionally deletes the row on its ID and `expires_at > now` (ADR-0029);
  - sets `email` to the Pending email and `email_verified_at` to now;
  - publishes `UserEmailChangedEvent(userId, oldEmail, newEmail, changedAt)`;
  - returns 200 with the Profile.
- [ ] The Profile's `pendingEmail` shows an unexpired Pending email, and null otherwise.
- [ ] The switch doesn't touch Sessions, refresh tokens, the password, the lockout or the Linked Google account.
- [ ] Logs mask emails, never contain the code, and record the User ID and the outcome of a switch.
- [ ] The `user` and event records are public API in `user`. The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam, code read from the mail captured for the new address):
  - after the start, the old email and password still sign in, and the Profile shows `pendingEmail`;
  - after the proof, the Profile shows the new email, `emailVerified: true` and `pendingEmail: null`; the new address signs in, and the old one returns 401;
  - an unverified User who completes an Email change ends up verified;
  - the stored code is a hash, not the plaintext (`IdentityDb`);
  - a log capture of the flow holds neither the code nor an unmasked email.
