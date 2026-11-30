# ADR-0028: Google sign-in by ID-token exchange

- Status: Accepted
- Date: 2026-11-30
- Supersedes: the "OAuth2 client; the Google callback issues our own tokens" wording in security.md, from ADR-0006

## Context
ADR-0006 keeps Google login next to email and password. security.md described it as an OAuth2 client whose callback issues our own tokens, which is the server-side authorization-code redirect flow (Spring `oauth2Login`).

That flow fits the rest of the API badly:
- The `state` and PKCE handshake needs a server-side `HttpSession` or a cookie-based request store. Every other part of the API is stateless.
- The callback is a browser redirect, so it can't return the token response that login, register and refresh share. The SPA would have to land on a page and then call refresh.
- Mobile clients get both tokens in the response body and no cookie (`X-Client-Type: mobile`). A redirect can only hand tokens over in a cookie or in the URL.

## Decision
- The client gets a Google **ID token** itself: the web app through Google Identity Services, and mobile apps through the native Google SDK.
- It sends the ID token to `POST /api/v1/auth/google`. The backend checks it:
  - the signature, against Google's published keys;
  - `iss`;
  - `aud`, which must be one of our configured Google client IDs (web, Android, iOS);
  - `exp`;
  - `email_verified`.
- The backend then opens a Session and returns the same token response, with the same delivery by client type, as login.
- The backend holds only Google client IDs, no client secret.

## Rejected alternatives
- **Server-side redirect flow (`oauth2Login`):** it needs server-side state, a redirect-then-refresh step in the SPA, and a separate way to hand tokens to mobile clients.
- **Redirect flow with tokens in the redirect URL:** tokens would end up in browser history, logs and `Referer` headers.

## Consequences
- The Google endpoint shares the token response, cookie handling, Session creation and rate limiting with login.
- The backend fetches Google's signing keys over HTTPS and caches them. Google sign-in fails while those keys can't be fetched, and the other sign-in methods keep working.
- Each client platform registers its own Google client ID, and the backend's audience allowlist is a configuration property.
