# ADR-0006: Self-issued JWT with rotating hashed refresh tokens

- Status: Accepted
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below
- Amended by: [ADR-0028](0028-google-sign-in-by-id-token-exchange.md) (Google sign-in by ID-token exchange)

## Context
The API serves a browser SPA and possibly a mobile app, for buyers, sellers, and admins.

## Decision
- Short-lived (15 min) asymmetrically signed access JWTs.
- Opaque refresh tokens, stored hashed, rotated on every use, with reuse detection that revokes the token family.
- Browsers receive the refresh token in an `HttpOnly` cookie.
- Email + password and Google login. Passwords hashed with Argon2id.
- Rules: [security.md](../standards/security.md).

## Rejected alternatives
- **Server-side sessions:** awkward for mobile clients.
- **An external identity provider** (Keycloak, Cognito, Auth0): one more service to run, and it hides the auth logic the project is meant to demonstrate.

## Note (2026-12-04)
Terminology: "the token family" in the Decision is what [CONTEXT.md](../../CONTEXT.md) calls a **Session**. Reuse detection revokes the whole Session. The decision is unchanged.
