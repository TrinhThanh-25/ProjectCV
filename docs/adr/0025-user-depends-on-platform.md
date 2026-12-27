# ADR-0025: `user` depends on `platform` for tokens, rate limits and the shared filter-chain setup

- Status: Accepted
- Amended by: draft ADR "A module's public types live in named-interface folders" (public types leave the root package)
- Amended by: draft ADR "Identity owns accounts and the access token" (the access token moves to `identity`; the rate-limit and filter-chain edges stay)
- Date: 2026-11-30
- Amended: 2026-12-05, see the note below
- Amended by: [ADR-0037](0037-module-edges-declared-in-code.md) (edges are declared in code)

## Context
The accounts-and-auth feature (`.scratch/accounts-and-auth/`) gives the `user` module three jobs that need pieces `platform` owns (ADR-0013):
- It issues access tokens. The token is verified by `platform`'s resource server, and `platform` holds the key configuration. A token minted anywhere else would have its format and its keys defined in two places.
- It applies the Bucket4j limits to login, register and refresh. The building block belongs to `platform`, and the architecture table lists `platform` as the owner of the rate-limit mechanism.
- It contributes the `/api/v1/auth/**` filter chain (ADR-0013). The chain must have the same CORS, headers, size limit, Problem Details and token verification as the main chain, which `platform` builds.

The module table said `user` depends only on `shared` and `media`, so each of these is a new edge.

## Decision
- Add the edge `user → platform`. The graph stays acyclic: `platform` depends only on `shared`.
- `platform` exposes three things in its public API, and nothing else of its internals:
  - `AccessTokenApi`, which mints an access token for a user, their roles and a Session. `platform` owns the signing keys (a list with one active `kid`, and an ephemeral pair under `local`) and the verification, so the token format has one home.
  - `RateLimitApi`, which takes a token from a named limit's bucket for a key. The limits and their sizes are configuration properties under `marketplace.rate-limit.limits`.
  - `ApiSecurity`, the common setup of an API filter chain and the bearer-token resource server, so a module's chain only writes its own URL rules.
- `shared` gains `SessionId`, `CurrentUser.sessionId()` (read from the `sid` claim), and response headers on `DomainException`, so a domain failure can carry `Retry-After` or clear a cookie without the module touching the web advice.
- `user` still owns the sign-in decisions: credentials, lockout, Sessions and refresh tokens. `platform` knows nothing of them.

## Rejected alternatives
- **`user` holds the signing keys and `platform` fetches the public keys from it:** `platform` cannot depend on `user`, and the ephemeral key pair under `local` would have to reach `platform`'s decoder by some side channel.
- **Rate limiting as a filter in `platform` with the paths hard-coded:** `platform` would know each module's endpoints, and the per-account keys (the email in the body, the Session of a token) are not known to a filter before the body is read.
- **Copy the chain setup into `user`:** two copies of the headers, CORS and size-limit rules that must change together.

## Note (2026-12-05)
`ApiSecurity` was renamed `SecurityChainApi`, so that every public type in a module's root package is an `*Api`, `*Event`, `*ErrorCode` or a record ([architecture.md](../standards/architecture.md#planned)). The decision is unchanged.
