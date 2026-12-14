# 01: Platform auth plumbing (prefactor)

**What to build:** `platform` can mint and verify our own access tokens, and gives any module a ready-made API filter chain. `shared` can name the caller's Session. Nothing a User can see changes yet. This makes the `identity` tickets small ([ADR-0025](../../../docs/adr/0025-user-depends-on-platform.md)).

**Blocked by:** None (can start immediately). The bootstrap must be in place.

**Status:** done

Spec: [Accounts and auth](../spec.md)

- [x] `platform` exposes `AccessTokenApi` in its public API. Given a User ID, roles and a Session, it returns an RS256 access token valid for 15 minutes, with its expiry in seconds.
- [x] The token has a `kid` header and the claims `sub`, `roles`, `sid`, `iss`, `iat` and `exp`, with no email or other PII.
- [x] Signing keys are configured as a list with exactly one active `kid`. Verification accepts any configured key, chosen by `kid`. Under `local`, an ephemeral key pair is generated when no key is configured. In any other profile, a missing key fails startup.
- [x] `platform` exposes `SecurityChainApi`, the common setup of an API filter chain: CORS, security headers, the request size limit, Problem Details for 401 and 403, and the bearer-token resource server. The main chain is built with it, so a module chain only adds its own URL rules.
- [x] `shared` gains `SessionId`, and `CurrentUser` gains `sessionId()`, read from the `sid` claim.
- [x] A `DomainException` can carry response headers, and the Problem Details advice writes them. This lets a domain failure set `Retry-After` or clear a cookie.
- [x] Nothing else of `platform`'s internals is exposed, and the modularity test passes.
- [x] Tests:
  - unit tests for the token issuer (claims, `kid`, expiry) and for selecting a key by `kid`;
  - startup fails outside `local` without keys;
  - a token minted in a test is accepted on a protected route, and a token signed with an unknown key gets 401 `AUTHENTICATION_REQUIRED`;
  - a `DomainException` with headers comes back with those headers.

## Requirements → tests

| Requirement | Test |
|---|---|
| Access token: claims, `kid`, 15 minutes | `JwtAccessTokenIssuerTest` |
| Key selection by `kid`; ring config | `JwtKeyRingTest`, `KidJwtDecoderTest`, `PublicKeysTest` |
| Startup fails outside `local` without keys | `JwtKeyRingProfileTest` |
| Token accepted; unknown key gets 401 | `AccessTokenConverterTest`, `SecurityFilterChainIT` |
| A `DomainException` carries headers | `DomainExceptionTest`, `ProblemDetailsAdviceTest` |
| `CurrentUser.sessionId()` | `SecurityContextCurrentUserTest`, `CurrentUserTest` |

**Contended writes:** none. Token minting and verification write nothing.
