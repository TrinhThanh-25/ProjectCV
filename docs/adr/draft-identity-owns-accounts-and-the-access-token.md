# ADR (draft): Identity owns accounts and the access token

- Status: Accepted
- Amended by: draft ADR "A module's public types live in named-interface folders" (`UserId` moves to `identity::id`; `identity::events` becomes `identity::event`)
- Date: 2026-12-07
- Related: [One schema and one Flyway history](draft-one-schema-and-one-flyway-history.md) and [Error codes may be renamed with approval](draft-error-codes-may-be-renamed-with-approval.md), decided in the same refactor (`.scratch/identity-module`).
- Supersedes: the `CurrentUser` and JWT ownership parts of [ADR-0013](0013-platform-module-for-cross-cutting-infrastructure.md), and [ADR-0025](0025-user-depends-on-platform.md) in the part that gave `platform` the access token.
- Amends: [ADR-0033](0033-media-depends-on-platform-for-rate-limits.md) and [ADR-0037](0037-module-edges-declared-in-code.md) (new edges below).

## Context
`UserId`, `SessionId`, `Role` and `CurrentUser` lived in `shared`, and the JWT issuer, key ring, decoder and converter lived in `platform`, only because `platform` needed them for the main filter chain. A reader could not tell who owns the User, and `platform` imported account types.

## Decision
- The `user` module is renamed `identity` and owns the User and everything about accounts and authentication (see the earlier commit). `UserId`, `SessionId`, `Role` and `CurrentUserApi` (renamed from `CurrentUser`, because the root package allows only `*Api`, `*Event`, `*ErrorCode`, records and enums) are in its root package.
- `identity` owns the JWT issue and verify code, `JwtProperties`, the key ring, `AccessTokenConverter`, the auth chain (order 10) and the audience chain for `/api/v1/admin|seller|me/**` (order 20). `platform` keeps the management, docs and deny-all chains and `SecurityChainApi`, whose `bearerToken()` takes `JwtDecoder` and `Converter<Jwt, AbstractAuthenticationToken>` as plain Spring beans.
- `AccessToken` and `IssuedAccessToken` are internal to `identity`: nothing else needs them.
- The auditor stays in `platform`. It reads the `sub` claim of the verified token as a UUID, so it needs no account type.
- `UserId` is part of the `identity::events` named interface, because the events carry it.
- A typed ID belongs to the module that owns the concept. `shared` keeps `TypedId` only.
- New edges: `shop → identity` (the caller and the owner's `UserId`), `media → identity` (the caller and the owner's `UserId`), and `review → identity` (planned, the reviewer's name). Prohibited: `identity → user`, `platform → identity`, `shared → identity`.
- ArchUnit rule 19 allows `platform` and `identity` to read the security context, and the root-package rule allows enums.
- `AddressId` moves from `shared.id` to the `user` module with the Addresses.

## Names in history records
Error-log entries, frozen specs and accepted ADRs keep the names they were written with. They read as follows now:

| Old | New |
|---|---|
| module `user` (accounts, Sessions, admin, verification, reset, Google) | module `identity` |
| `UserApi` | `identity.IdentityApi` |
| `UserErrorCode` (account codes) | `identity.IdentityErrorCode` |
| `shared.id.UserId`, `shared.id.SessionId` | `identity.UserId`, `identity.SessionId` |
| `shared.security.Role`, `shared.security.CurrentUser` | `identity.Role`, `identity.CurrentUserApi` |
| `platform.AccessTokenApi`, `platform.IssuedAccessToken` | `identity.internal.security.AccessToken` (renamed, as it is no longer public), `IssuedAccessToken` (internal) |
| `platform.internal.security.Jwt*`, `KidJwtDecoder`, `AccessTokenConverter` | `identity.internal.security.*` |
| `platform.internal.config.JwtProperties` | `identity.internal.config.JwtProperties` |
| `shared.id.AddressId`, the `Address` classes and `AddressApi` | module `user` |
| `user::events` | `identity::events` |
| schemas `identity`, `media`, `notification`, `platform` | one `public` schema |

## Rejected alternatives
- **Keep the IDs in `shared`:** `shared` would keep an account concept for the sake of `platform`.
- **An `AuthenticationApi` in `platform` implemented by `identity`:** an extra contract for something Spring already models with `JwtDecoder` and `Converter`.

## Consequences
- ADRs that name the `user` module for account concepts now read `identity`.
- Frozen specs keep the old class and package names. This ADR and the rename ADR map them.
