# 03: Identity owns identifiers and the JWT code

**What to build:** `UserId`, `SessionId`, `Role` and the current-user contract move from `shared` to `identity`, and the JWT code and the audience filter chain move from `platform` to `identity`. They move together because `platform` uses all of them, and no intermediate state may have `platform → identity`. Covers stories 3 and 5 (P1).

**Blocked by:** 02

**Status:** needs-triage

Spec: [Identity module](../spec.md)

- [ ] `identity.UserId`, `identity.SessionId`, `identity.Role` and `identity.CurrentUserApi` (renamed from `CurrentUser`) created. Validation, equality and serialisation of the IDs are unchanged. The `shared` versions and `shared.security` are gone.
- [ ] Moved from `platform` to `identity.internal.security`: `JwtAccessTokenIssuer`, `JwtKeyRing`, `KidJwtDecoder`, `PublicKeys`, `AccessTokenConverter`, `AccessTokenAuthentication`, and the current-user resolver (renamed with the `Api` rename). `JwtProperties` moves to `identity.internal.config` with the same property prefix. The `JwtKeyRing` and `JwtDecoder` beans move with it.
- [ ] `AccessTokenApi` and `IssuedAccessToken` become internal to `identity` unless a remaining module needs them (none does at present).
- [ ] `platform` keeps the management, docs and deny-all chains. The `/api/v1/admin|seller|me/**` rules move to an audience chain in `identity` at order 20. The deny-all chain stays last and still denies everything the other chains did not match.
- [ ] `SecurityChainApi.bearerToken()` takes `JwtDecoder` and a `Converter<Jwt, AbstractAuthenticationToken>` bean, and `platform` imports no `identity` class.
- [ ] The auditor placement is decided and recorded here: it stays in `platform` as a generic `Jwt`-subject reader, or `identity` provides the `AuditorAware` bean under a documented name that `AuditingConfiguration` references.
- [ ] ArchUnit rule 19 is amended to allow `platform` and `identity` to read the security context. `moduleRootHoldsOnlyPublicApiTypes` is amended to allow enums. Neither amendment changes anything else.
- [ ] `media` depends on `identity` (`UserId`, `CurrentUserApi`), and its `allowedDependencies` gains `identity`. Ownership checks are unchanged.
- [ ] The 9 platform tests that use JWT internals move with their classes to `identity`, assertions unchanged:
  - to `identity.internal.security`: `AccessTokenConverterTest`, `JwtAccessTokenIssuerTest`, `JwtKeyRingTest`, `KidJwtDecoderTest`, `PublicKeysTest`, `SecurityContextCurrentUserTest` (renamed with the `CurrentUserApi` resolver);
  - to `identity.internal.config`: `JwtIssuerProfileTest`, `JwtKeyRingProfileTest`, `JwtPropertiesBindingTest`.
- [ ] Platform tests that stay in `platform`, with imports updated only:
  - `SecurityFilterChainIT` stops using `AccessTokenApi` and `IssuedAccessToken` (now internal to `identity`) and mints tokens through `testsupport.TestJwt`, like `ChunkedBodyLimitIT` and `SecuredEndpointsIT`;
  - `ProblemDetailsAdviceTest` uses `identity.UserId`, `identity.SessionId`, `identity.Role` and `identity.CurrentUserApi` (public root-package types; the module rules skip tests).
  No `platform` test imports an `identity.internal` class.
- [ ] `testsupport.TestJwt` and `TestJwtKeysInitializer` point at the moved JWT classes.
- [ ] A draft ADR supersedes the `CurrentUser` and JWT ownership of ADR-0013 and ADR-0025, and records the new edges next to ADR-0033 and ADR-0037. `architecture.md`'s typed ID rule becomes the ownership rule, and `security.md` is updated.
- [ ] Tests:
  - login, refresh, logout, a protected call, role checks and the 401 and 403 responses behave as before;
  - the chain order and matching are unchanged (the existing chain tests);
  - key rotation and issuer rules are unchanged (the existing JWT unit tests).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 3 | `ModularityTest.verifiesModuleStructure`, `ArchitectureRulesTest` (amended rules), `RegisterAndLoginIT`, `RefreshIT` |
| Story 5 | `SecurityFilterChainIT`, `SecuredEndpointsIT`, `ProblemDetailsAdviceTest`, `SecurityContextCurrentUserTest` (moved) |
| NFR Security: chains, claims, `kid`, issuer | `SecurityFilterChainIT`, `JwtAccessTokenIssuerTest`, `KidJwtDecoderTest`, `JwtKeyRingTest`, `AccessTokenConverterTest`, `JwtIssuerProfileTest`, `JwtKeyRingProfileTest`, `JwtPropertiesBindingTest` |
| NFR Security: `platform` and `shared` import no account type | `ModularityTest` (platform) and `ArchitectureRulesTest` rule 12 (shared) here, then `IdentityBoundariesTest` in ticket 05 |
| Required test: ownership negative | `media` ownership ITs (unchanged) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |

**Contended writes:** none changed. The auth races listed in ticket 02 pass unchanged.
