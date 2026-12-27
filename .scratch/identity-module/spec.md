# Identity module

Status: frozen (specs.md#lifecycle). Tickets 01–05 are done on branch `refactor/identity-module`. Unrun: `docker compose down -v` on the local database.
Agreed with the user on 2026-12-07 after a review of the first plan (the "Introduce the Identity Module" document, now reference material only). Decisions the user approved: keep the `User` entity whole, one PostgreSQL schema, migrations edited in place, keep `ON DELETE CASCADE` on `addresses`, rename the account error codes to `IDENTITY_*`, and allow an error-code rename when the developer approves it.
Blocked by: none. It builds on `feat/marketplace-foundation` (the accounts, addresses, email-verification, Google sign-in, admin and media features are all merged there).
Rules: [architecture.md](../../docs/standards/architecture.md), [persistence.md](../../docs/standards/persistence.md), [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [testing.md](../../docs/standards/testing.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

The `user` module is really the identity module: it owns accounts, credentials, Sessions, Google links, verification, password reset, admin account management and the `/api/v1/auth/**` filter chain, and it owns the `identity` database schema. Addresses sit inside it only because they were built next to it.

The pieces that belong with identity are spread out. `UserId`, `SessionId`, `Role` and `CurrentUser` live in `shared`, because `platform` needs them for the access token and the main filter chain. The JWT issuer, key ring, decoder and converter live in `platform`. A reader cannot tell who owns the User, and `platform` imports account types.

Four database schemas (`identity`, `media`, `notification`, `platform`) forbid foreign keys and joins across modules, even though the business domains (orders, reviews, shops) are tightly related. Spring Modulith's module-aware Flyway adds one history table per module, with no guaranteed order between modules.

## Solution

A dedicated `identity` module owns the `User` entity and everything about accounts and authentication. It is the current `user` module, renamed. The `user` name is reused for a small new module that holds only Addresses, and it reaches identity through public contracts only.

`platform` keeps generic infrastructure and no longer imports any account type. `shared` keeps only generic value types. All tables live in one `public` schema with one Flyway history, so foreign keys and read-only joins across modules are allowed. Java module boundaries stay strict: no cross-module entity, repository or entity association.

No HTTP route, request or response body, role, token lifetime, or security rule changes. One external change is deliberate: the account error codes become `IDENTITY_*` (it is a breaking change for clients, and the user approved it).

## User Stories

1. [P1] As a developer, I want every table in one schema with one migration history, so that tables owned by different modules can have foreign keys and joins.
2. [P1] As a developer, I want the `user` module renamed to `identity`, with its account error codes renamed to `IDENTITY_*`, so that the module name says what it owns.
3. [P1] As a developer, I want `identity` to own `UserId`, `SessionId`, `Role`, `CurrentUserApi` and the JWT issue and verify code, so that `shared` and `platform` hold no account concepts.
4. [P1] As a developer, I want Addresses in their own `user` module that depends on `identity` only through public contracts, so that ownership is explicit.
5. [P1] As an API client, I want every route, body, status and security rule to behave as before, so that the refactor changes nothing I use. Only the account error `code` strings change.
6. [P2] As a reviewer, I want architecture tests that fail when a module breaks the new boundaries, so that the structure doesn't erode.
7. [P2] As a developer, I want the standards, ADRs, `CONTEXT.md` and the module table to describe the new structure, and a table-ownership map, so that I don't follow a rule that no longer holds.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1 | P1 | Start an empty PostgreSQL, run the migrations, and check there is one history table, no `identity`, `media`, `notification` or `platform` schema, and that Hibernate `validate` and every integration test pass. |
| 2 | P1 | `ModularityTest` passes with module `identity` and no module `user` yet. Registering with a taken email returns 409 `IDENTITY_EMAIL_TAKEN`. |
| 3 | P1 | `ModularityTest` passes with `platform` allowed only `shared` (so no `platform → identity`), and `ArchitectureRulesTest` rule 12 passes (so no `shared → identity`). No account type is left in `shared`. Login, refresh and a protected call still work. |
| 4 | P1 | `ModularityTest` passes with `user` allowed `shared` and `identity`, and `identity` allowed `shared` and `platform` only, so `user` reaches `identity` only through its root package and `identity` has no dependency on `user`. The address tests, including the races, pass. |
| 5 | P1 | `SecurityFilterChainIT`, `SecuredEndpointsIT` and every pre-existing integration test pass. The regenerated OpenAPI spec differs from the old one only in the error code enum. |
| 6 | P2 | Add a deliberate violation on a scratch branch for each new rule and check that the rule fails it. |
| 7 | P2 | A search of `docs/standards/`, `CONTEXT.md`, the living specs and the new ADRs (history records excluded: `docs/error-log/`, frozen specs, and the text of older ADRs) finds no mention of the `identity` schema, `shared.id.UserId`, `user::events` or the old module table rows. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Behaviour | No test is deleted, disabled or weakened. The number of `@Test` methods after each ticket is at least the baseline recorded in ticket 01. Only imports, packages, schema names and renamed error codes change in existing tests. | Baseline count in ticket 01 compared in each ticket's review. |
| Security | Filter-chain order, matchers and URL rules are unchanged: management, docs, auth, then the audience chain, then deny-all. The token claims, `kid` handling, issuer rules and lifetimes are unchanged. | `SecurityFilterChainIT`, `SecuredEndpointsIT`, `JwtAccessTokenIssuerTest`, `KidJwtDecoderTest`, `JwtKeyRingTest`, `AccessTokenConverterTest` (moved with their classes). |
| Security | `platform` and `shared` import no account type after ticket 03. | New ArchUnit rule (ticket 05, enforced from ticket 03 on). |
| Concurrency | Every Address write still takes `SELECT … FOR UPDATE` on the owning `users` row, in the caller's transaction, before it counts or moves the default. | Existing `AddressCapIT.racingCreatesStopAtTen` and `AddressDefaultIT.racingMakeDefaultLeavesOne`, plus `UserLockApiIT` (ticket 04). |
| Data integrity | `addresses.user_id` keeps its foreign key to `users` with `ON DELETE CASCADE` (user decision, 2026-12-07). | Migration IT in ticket 04 that deletes a user row and finds no address row. |
| Compatibility | Routes and HTTP methods are unchanged. The OpenAPI diff contains only the `code` enum rename. | `OpenApiDriftIT`, plus a diff review in ticket 02. |
| Compatibility | The only client-visible break is the account `code` rename. It lands in one commit titled with `!`, with the list of old and new codes in its body. | Commit review in ticket 02. |
| Migration order | A fresh database migrates in one run, with the foreign key from `addresses` to `users` valid, in version order across all folders. | Ticket 01 fresh-database check, then the whole suite on an empty database. |
| Observability | No new logging. Nothing that was masked or omitted becomes logged. | Existing log-capture tests (`VerificationAndResetLoggingIT`, `AddressesIT.logsNoPersonalData`, `AddressDetailIT.editLogsNoPersonalData`) pass unchanged. |
| Performance | none. | none |
| Retention | Event publications are still deleted on completion (ADR-0026). Outstanding publications are still re-sent on restart. | Existing notification ITs. |

## Implementation Decisions

### Modules and edges

| Module | Owns | Depends on |
|---|---|---|
| `identity` | `User` and its table, roles, Sessions, refresh tokens, Google accounts, verification and reset tokens, login lockout, admin account management, `UserId`, `SessionId`, `Role`, `CurrentUserApi`, the JWT code and keys, the audience and auth filter chains, the auditor, account events, `IdentityErrorCode`, `IdentityApi`, `UserLockApi` | `shared`, `platform` |
| `user` | `Address`, `AddressId`, `AddressApi`, `AddressCopy`, the address `UserErrorCode` (`USER_ADDRESS_*`) | `shared`, `identity` |
| `platform` | The management, docs and deny-all chains, `SecurityChainApi`, rate limiting, Problem Details, CORS, request limits, paging, clock, auditing setup, ShedLock and the event publication tables | `shared` |
| `shared` | `TypedId`, errors, `Money`, paging, image contracts | none |
| `media` | unchanged | `shared`, `platform`, `identity` (new) |
| `notification` | unchanged | `shared`, `identity::events` |

Prohibited: `identity → user`, `platform → identity`, `platform → user`, `shared → anything else`, cross-module internal access, cross-module repository access, cross-module JPA associations, circular modules.

### Identifiers

A typed ID belongs to the module that owns the concept. Another module that needs it gets it from the owner's public root package. Use by another module does not move an ID into `shared`. `TypedId` stays in `shared`. This replaces the rule at `architecture.md` "Typed IDs used across modules live in `shared.id`".

| From | To |
|---|---|
| `shared.id.UserId`, `SessionId` | `identity.UserId`, `identity.SessionId` |
| `shared.id.AddressId` | `user.AddressId` |
| `shared.security.CurrentUser` | `identity.CurrentUserApi` (renamed like ADR-0025's `SecurityChainApi`, because the root package allows only `*Api`, `*Event`, `*ErrorCode` and records) |
| `shared.security.Role` | `identity.Role` (an enum, so `moduleRootHoldsOnlyPublicApiTypes` is amended to allow enums) |

### Persistence

- One database, one `public` schema, one Flyway history. Turn off `spring.modulith.runtime.flyway-enabled`. Keep `db/migration/<module>/` as folders (Flyway scans them recursively), so version order is global and deterministic. Ticket 02 renames the folder `user` to `identity`, and ticket 04 moves the `addresses` migration into a new `user` folder.
- Edit the existing migrations in place: remove `CREATE SCHEMA` and every schema prefix. Keep tables, columns, constraints, indexes and the version numbers. The `addresses` migration keeps a version later than the `users` migration, so the foreign key resolves.
- Event publication and ShedLock tables move to `public`. Remove `spring.modulith.events.jdbc.schema`.
- Remove `schema =` from every `@Table` and `@CollectionTable`. Update native SQL, the test support (`IdentityDb`, `DatabaseCleanupListener`) and the schema ITs.
- Table ownership map (kept in `persistence.md`): `users`, `user_roles`, `sessions`, `refresh_tokens`, `google_accounts`, `email_verification_codes`, `password_reset_tokens` → `identity`; `addresses` → `user`; `images` → `media`; `recipients` → `notification`; `event_publication`, `shedlock` → `platform`.
- Cross-module foreign keys are allowed. Cross-module read-only joins need an owner named in the query's Javadoc and may not bypass the owning module's rules. Cross-module writes and repository access stay prohibited. The `addresses → users` cascade is kept on purpose: users are suspended, not deleted (ADR-0034). Ticket 01 confirms that no code path hard-deletes a user, and records the cascade in `persistence.md`'s ownership map as the one approved cross-module `ON DELETE CASCADE` (user decision, 2026-12-07). Any other cross-module cascade needs its own approval.
- A local database from before this change must be recreated (`docker compose down -v`), because Flyway's checksums and history names change. This one-time exception to "never edit a merged migration" is recorded in an ADR and ends when the first shared environment exists (precedent: ADR-0035).

### Security

- `identity` owns the JWT issue and verify code, `JwtProperties` (same property prefix), `JwtKeyRing`, `KidJwtDecoder`, `PublicKeys`, `AccessTokenConverter`, `AccessTokenAuthentication`, the current-user resolver, the auditor, the auth chain and the audience chain (`/api/v1/admin|seller|me/**`). `platform` keeps `SecurityChainApi`, `StatelessApiSecurity`, `ProblemSecurityHandlers`, `RequestSizeLimitFilter`, CORS, the management and docs chains and the deny-all chain.
- Chain order: management (1), docs (2), auth (10), audience (20, new value), deny-all (lowest). The audience chain matches `/api/v1/admin/**`, `/api/v1/seller/**` and `/api/v1/me/**` only, so the deny-all chain still sees everything else.
- `SecurityChainApi.bearerToken()` in `platform` takes the converter and decoder as standard Spring beans (`JwtDecoder`, `Converter<Jwt, AbstractAuthenticationToken>`), so `platform` imports no `identity` class.
- `AccessTokenApi` and `IssuedAccessToken` become internal to `identity` when no other module needs them.
- ArchUnit rule 19 ("only `platform` reads the security context") is amended to `platform` and `identity`.
- Auditing: `AuditingConfiguration` stays in `platform`. If `AccessTokenAuthentication` can be read as a plain `Jwt` subject, the auditor stays in `platform` too. Otherwise the `AuditorAware` bean is provided by `identity` under a documented bean name. Ticket 03 decides, and records which.

### Address locking

- `identity` exposes `UserLockApi.lockUser(UserId)`. It lives in `identity.internal.service`, is `@Transactional(propagation = MANDATORY)` and runs the same `PESSIMISTIC_WRITE` query as `UserRepository.lockById`.
- `MANDATORY` is a recorded deviation from `transactions.md` ("Default propagation `REQUIRED`"): the row lock is useful only inside the caller's transaction, so a call without one is a bug and must fail rather than open and commit a transaction of its own.
- A missing user throws a `DomainException` with `IDENTITY_USER_NOT_FOUND`. This is a change: today `AddressService` ignores the empty result and the insert fails later on the foreign key. It is covered by a new test.
- An address route can therefore answer 404 `IDENTITY_USER_NOT_FOUND`, another module's code (`api.md` gives each module its own 404 code). This is accepted: it happens only when a valid access token outlives its user row, and no code path deletes a user.
- `AddressService` calls `UserLockApi` in place of `UserRepository`. `user` has no access to the `User` entity or its repository.

### Error codes

- `IdentityErrorCode` (in `identity`) holds every account code, each `IDENTITY_*` (the old `USER_*` prefix replaced; `USER_NOT_FOUND` becomes `IDENTITY_USER_NOT_FOUND`). The address `UserErrorCode` (in `user`) keeps `USER_ADDRESS_NOT_FOUND`, `USER_ADDRESS_LIMIT_REACHED` and `USER_ADDRESS_DEFAULT_CONFLICT`. HTTP statuses and descriptions do not change.
- ADR-0019 and `api.md#error-code-catalog` are amended: a code is never reused for a different meaning, and it may be renamed only when the developer has explicitly approved it. The approval is recorded in two places: the feature spec (with its date), and the body of the `!` commit that renames the codes, which lists each old and new code. The amendment is drafted as a `draft-*.md` ADR in the commit that renames the codes, so the rule and its first use are reviewed together. ADR-0019 stays `Accepted` and gets an `Amended by:` line (standards README, ADRs).
- This rename is approved: user decision, 2026-12-07.
- While the address codes still sit in `identity` (between tickets 02 and 04), `ErrorCodeConventionTest` exempts exactly those three constants. Ticket 04 removes the exemption, and a test asserts the list is empty. This is the only change to that test's strictness, and it is time-boxed.

### ADRs

- New: the single-schema and single-history persistence decision (supersedes ADR-0005's schema part, keeps UUIDv7, amends ADR-0035's note), and the identity-module decision (supersedes ADR-0013's `CurrentUser` and JWT ownership and ADR-0025, and records the new edges next to ADR-0033 and ADR-0037).
- Amended: ADR-0019 (above), `architecture.md` (typed ID rule, module table, edge list), `persistence.md` (schemas, foreign keys and joins across modules, migration exception, ownership map), `security.md` and `git.md` (the `identity` scope).
- Accepted ADRs keep their text. One that is replaced gets a "Superseded by" status. One that is changed in part (ADR-0005, ADR-0013, ADR-0019, ADR-0035) stays `Accepted` with an `Amended by:` line.

### Commits

Branch `refactor/identity-module`. Every commit builds and passes `./mvnw verify`. Ticket order is the commit order. Ticket 02 is the one client-visible break and carries `!` in its title. Ticket 02's package move and code rename are one commit: `ErrorCodeConventionTest` takes the required prefix from the enum's package, so `USER_*` codes in module `identity` fail it, and a move-only commit cannot be green. Git still detects the moved files as renames by similarity. Commit scopes follow [ADR-0023](../../docs/adr/0023-commit-scopes-outside-modules.md), and `identity` is added to the commitlint `scope-enum` in ticket 02.

## Testing Decisions

- Existing tests move with the code they test and keep their assertions. Where a test class changes package or name, the ticket lists it.
- New tests: `UserLockApiIT` (lock blocks a second transaction, throws without a transaction, throws for a missing user), a migration-order and foreign-key check on an empty database (ticket 01), `IdentityBoundariesTest` and `TableOwnershipTest` (ticket 05), and the cascade check.
- Required tests ([testing.md](../../docs/standards/testing.md#required-tests)): the secured-endpoint check (`SecuredEndpointsIT`), the ownership negative tests and the contended-write race tests exist already and must pass unchanged. Nothing new is a bug fix.
- The ArchUnit and Modulith tests are updated only as the Implementation Decisions say: rule 19, the root-package rule, the error-code exemption, `ModularityTest` module names and `notification → identity::events`. Each amendment is listed in the ticket that makes it.
- `./mvnw verify` on the base commit, run before ticket 01, is the baseline. Its result and the `@Test` count are recorded in ticket 01.

## Out of Scope

- An `Account` or `UserProfile` split, a profile table, display-name snapshots, profile events: rejected by the user. The avatar and profile feature belongs in the new `user` module later (`user → media → identity`), never in `identity`, or `media` and `identity` would form a cycle.
- New authentication features, a change to the JWT scheme, token or refresh lifetimes, session revocation, Google sign-in, password rules, role names or routes: this refactor changes none.
- Microservices, several databases, schema-per-module: rejected.
- Foreign keys from `images` or `recipients` to `users`: allowed now but not added. A feature that needs one adds it.
- Event payload changes: only package names move. No event data migration, because completed publications are deleted and no environment holds outstanding ones (ticket 01 confirms).
- A second public contract for `identity` (for example reading profile data): added when a feature needs it.
- Updating the frontend for the code rename: the client owner does it. The commit body lists the codes.

## Issues

| # | Ticket | Covers stories |
|---|---|---|
| 01 | [One schema and one Flyway history](issues/01-one-schema-and-flyway-history.md) | 1 |
| 02 | [Rename `user` to `identity` and the account codes to `IDENTITY_*`](issues/02-rename-user-to-identity.md) | 2, 5 |
| 03 | [Identity owns identifiers and the JWT code](issues/03-identity-owns-auth.md) | 3, 5 |
| 04 | [Extract the `user` module and `UserLockApi`](issues/04-extract-user-module-and-lock-api.md) | 4, 5 |
| 05 | [Boundary rules and documentation](issues/05-boundary-rules-and-docs.md) | 6, 7 |

## Further Notes

- The first plan's review found five blockers that this spec resolves: the root-package rule, ArchUnit rule 19, the error-code prefix test, the reverse direction of the move (rename first, then extract), and Flyway ordering.
- Open points settled inside tickets: the auditor placement (ticket 03) and whether any path hard-deletes a user (ticket 01). The missing-user error is decided above (`DomainException` with `IDENTITY_USER_NOT_FOUND`).
- History records are not rewritten for the rename: `docs/error-log/` entries (error-log README) and frozen specs (`email-verification-and-reset`, `google-sign-in`, `admin-user-management`, specs.md#lifecycle) keep the old code and class names. The identity-module ADR states that `USER_*` account codes and `user`-module class names in those records now read as `IDENTITY_*` and `identity`. Living specs (`accounts-and-auth`, `addresses`) are updated.
- Merge the open `addresses` ticket 01 (the `Location` header removal) before ticket 04, or expect a conflict in the address controller.
- `architecture.md` plans `order → user` for Address lookup, which stays correct, and `review → user` for the reviewer's display name, which must become `review → identity`. Ticket 05 fixes the table.
- Record real failures met during the work in `docs/error-log/`, per the project rule.
