# ADR-0026: Email verification codes and reset tokens travel in plaintext inside events

- Status: Accepted
- Date: 2026-11-30

## Context
The email-verification-and-reset feature (`.scratch/email-verification-and-reset/`) gives `user` two secrets to email: a Verification code and a Reset link token. `user` generates them and stores only their hash (security.md). Emails belong to `notification`, which is events-only (architecture.md), so it can't ask `user` for anything. The plaintext must therefore travel in an event. Events are durable: the Spring Modulith Event Publication Registry serialises the payload into `platform.event_publication`, so the plaintext sits in the database until the email is sent.

security.md also said "verification tokens are valid for 5 minutes", which suits a code typed into the app better than a link opened from a mail client.

## Decision
- `user` publishes `EmailVerificationRequestedEvent(userId, email, code, expiresAt)` and `PasswordResetRequestedEvent(userId, email, token, expiresAt)` with the plaintext secret. `user`'s own tables keep only hashes: HMAC-SHA256 with a server secret for the 6-digit code (a plain hash of a 6-digit number is reversed in milliseconds), and SHA-256 for the 256-bit reset token.
- The registry deletes a publication once it completes (`spring.modulith.events.completion-mode: delete`). This applies to every event, because the setting is global. Incomplete publications are kept and resubmitted on restart.
- A secret is never logged, including in listener failure logs.
- Email verification uses a **6-digit code** that a signed-in User types in. It's valid for 5 minutes and burned after 5 wrong attempts. It replaces the "verification token" wording in security.md. Password reset keeps a link token, valid for 30 minutes.

The exposure is bounded. A plaintext secret sits in `event_publication` only until the email is sent, and is useless after 5 or 30 minutes. Reading that table already requires database access, which would expose much more than these secrets.

## Rejected alternatives
- **`user` sends these two emails itself through a mail port:** that splits transactional email across two modules, so templates, the sender and Mailpit config would live in both.
- **Encrypt the secret in the event with a key only `notification` holds:** this adds a key to manage and rotate, and protects a 5–30 minute secret against an attacker who already has database access.
- **Keep completed publications:** they would leave every past code and token in the database for as long as they are kept. ADR-0009 already rules out an audit trail, so their debugging value doesn't outweigh that.
- **A verification link valid for 5 minutes:** too short for a link opened from an inbox later or on another device. Making the link longer-lived was the other option, and a code typed into the app was preferred.

## Consequences
- The register flow publishes `EmailVerificationRequestedEvent` alongside `UserRegisteredEvent`. `UserRegisteredEvent` still carries no secret.
- Delivery is at-least-once, so a crash between the SMTP send and marking the publication complete sends the same email twice. The duplicate holds the same code or link, so it's accepted and not deduplicated.
- Debugging completed events can't rely on the registry. Failures are still visible as incomplete publications.
