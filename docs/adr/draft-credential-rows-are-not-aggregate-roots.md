# ADR (draft): Credential rows are not aggregate roots

- Status: Accepted
- Date: 2026-12-05
- Amends: persistence.md#tables-and-columns and #repositories-and-queries (no earlier ADR).

## Context
persistence.md gives every aggregate root `version`, `created_by` and `updated_by`, and says there is one repository per aggregate root. `RefreshToken`, `EmailVerificationCode` and `PasswordResetToken` each have a repository, so they read as aggregate roots, but none has those columns. The user-module review (U6) asked whether to add them in a migration or to document an exception.

## Decision
- A **credential row** is a short-lived row that proves something about a User: a refresh token, a Verification code, a Reset link token. It is created, replaced or deleted by a single conditional statement and never edited by two actors in turn. Writes go through guarded statements, not load-modify-save, so `@Version` would never be read.
- A credential row carries `created_at` and `updated_at` only. It has no `version`, `created_by` or `updated_by`.
- A credential row MAY have its own repository. It is not part of the User's aggregate, and the one-repository-per-root rule does not apply to it.
- The credential rows today are `identity.refresh_tokens`, `identity.email_verification_codes` and `identity.password_reset_tokens`. A new one is added to this list in the same change.

## Rejected alternatives
- **A migration adding the three columns:** touches three tables and entities for columns nothing reads. `created_by` would be the same User as `user_id`, and `updated_by` is never set by anyone else. ADR-0009 says they are not an audit trail anyway.
- **Treating them as children of `Session` or `User`:** a Verification code and a Reset link are looked up by token hash, not through a parent, so a root-only repository would hide the real access path.

## Consequences
- persistence.md names the exception. The migrations and entities stay as they are.
- `notification`'s `Recipient` is a different case (a record kept for delivery, not a credential). It is not decided here.
