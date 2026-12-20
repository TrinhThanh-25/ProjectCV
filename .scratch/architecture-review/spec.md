# Architecture review refactor

Status: ready-for-agent
Agreed with the user on 2026-12-20 in a grilling session over [the survey](2026-12-19-survey.md) and [the overengineering audit](overengineering-audit.md). Every finding's outcome and reason: [decisions.md](decisions.md). Standards changed by it: `2b4282a`, `56b8bb9`.
Blocked by: none.
Rules: [architecture.md](../../docs/standards/architecture.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [testing.md](../../docs/standards/testing.md), [the two-paths ADR](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

The marketplace grew fast through several concurrency fixes, and the review found the code harder to change safely than it needs to be:

- A write on a User's account can lock the User row through any of five queries and three entry points, so nothing makes the next write take the lock order concurrency.md requires.
- Email change takes its `Idempotency-Key` through the `@Idempotent` filter, which runs the whole request in one transaction. With a key, the BCrypt check of the current password runs inside that transaction, and the User-row lock is held until it commits. That breaks transactions.md.
- About 28 integration tests each declare their own spies on internal beans. Each distinct set builds another Spring context, and a single-JVM `verify` runs out of Postgres connections.
- Tests are grouped by the audit row that found them, not by module. One test is switched off with `@Disabled`, and another waits with `Thread.sleep`.
- Some code is written twice (the token helpers, three email listeners, two parameter exceptions, test helpers in up to 11 files), and some has no caller (`CurrentUserApi.hasRole`, a lock query, interfaces with one implementation and no test double).

## Solution

A behaviour-preserving refactor, cut into nine tickets. Every HTTP route, request and response body, status code, error code, email and security rule stays as it is. Lock order, idempotency replay and every race outcome stay as they are. The only observable difference is internal timing: a keyed Email change start checks the password before any transaction opens, so it no longer holds the User row while BCrypt runs.

The existing integration tests, run over HTTP before and after each ticket, are the proof. A test is moved, merged or deleted only where the ticket states which remaining test covers the same behaviour.

## User Stories

### Account locking (ticket 02)

1. [P1] As a developer, I want every account write to lock the User row through one route, so that a reviewer checks the lock order in one place.
   - Independent test: the account race tests (`PasswordResetRaceIT`, `EmailChangeProofRaceIT`, `VerificationCodeRaceIT`, `PasswordChangeResetRaceIT`, `EmailChangeCredentialRaceIT`, `GoogleLinkRaceIT`) pass unchanged.
2. [P1] As a User, I want sign-in, Seller registration and Address writes to refuse a suspended account exactly as before, so that the refactor opens no gap.
   - Independent test: `LoginCredentialRaceIT`, `SellerRegistrationRaceIT`, `SellerRegistrationTokenRaceIT`, `PasswordResetSuspendedIT`, `AddressRaceIT` and `AddressDefaultIT` pass unchanged.
3. [P2] As a developer, I want `UserLockApi` to lock through the same route, so that `user` and `identity` cannot drift.
   - Independent test: `UserLockApiIT` passes unchanged.

### Email change idempotency (ticket 03)

4. [P1] As a User, I want a retried Email change start with the same `Idempotency-Key` to answer the first outcome and send one code, so that a lost response repeats nothing.
   - Independent test: `EmailChangeIdempotencyTargetIT` (moved by ticket 05) passes unchanged.
5. [P1] As a User, I want a wrong current password on a keyed Email change start to count once and not be replayed, so that retries behave as before.
   - Independent test: `EmailChangeRefusalsIT` and `EmailChangeAttemptRaceIT` pass unchanged.
6. [P1] As a User, I want my other account writes not to wait behind my Email change's password check, so that the account stays responsive.
   - Independent test: the new `EmailChangeIdempotencyIT.passwordCheckRunsOutsideTransaction` holds the BCrypt check with `PasswordCheckGate` and asserts the User row is not locked.
7. [P2] As a developer, I want Email change start, issuance and proof races to end as before, so that the move keeps the lock order.
   - Independent test: `EmailChangeStartRaceIT`, `EmailChangeIssuanceRaceIT`, `EmailChangeProveRaceIT`, `EmailChangeRacesIT` and `EmailChangeFaultIT` pass unchanged.

### Test integrity (tickets 01, 04, 05, 06, 08)

8. [P1] As a developer, I want no test switched off or waiting on a clock, so that a green build means what it says.
   - Independent test: `grep -r "@Disabled\|Thread.sleep" src/test` finds nothing, and `UserLockApiIT` passes.
9. [P1] As a developer, I want fault-injection spies declared once on the `IntegrationTest` base, so that every integration test shares one Spring context.
   - Independent test: `@MockitoSpyBean` appears only on the base, and one single-JVM `./mvnw verify` is green.
10. [P2] As a developer, I want each test in the package of what it tests, so that a change to Shop finds Shop's tests.
    - Independent test: no `idempotencytarget` package or `idempotency-target` tag remains, and the moved classes pass unchanged.
11. [P2] As a developer, I want the idempotency mechanism tested once and each keyed endpoint tested by one replay test plus its own behaviour, so that the suite does not repeat itself.
    - Independent test: `IdempotencyIT`, `IdempotencyRaceIT` and one replay test per keyed endpoint pass; the ticket's PR maps every removed test to the test that covers it.
12. [P3] As a developer, I want one copy of each test helper in `testsupport`, so that a change to a helper is made once.
    - Independent test: the full suite passes with no private `count`, `status` or `isResetMail` copy left.
13. [P3] As a developer, I want each module edge stated once, in `allowedDependencies`, so that changing an edge is a one-place edit.
    - Independent test: `ModularityTest` passes, and the kept `shared.id` rule in `IdentityBoundariesTest` passes.

### Small cleanups (tickets 07, 09)

14. [P2] As a developer, I want one generator for Refresh tokens and Reset links, so that a change to token length or hashing is made once.
    - Independent test: `RegisterAndLoginIT`, `RefreshIT` and `PasswordResetIT` pass unchanged.
15. [P3] As a User, I want verification, reset and Email change emails sent exactly as before after their listeners merge, so that I get one email per event.
    - Independent test: `VerificationEmailServiceIT`, `PasswordResetEmailServiceIT`, `EmailChangeCodeMailModuleIT` and `NotificationRedeliveryIT` pass unchanged.
16. [P3] As an API client, I want a bad header or paging parameter to answer 400 `VALIDATION_FAILED` with the same `errors[]`, so that one exception class changes nothing I see.
    - Independent test: `ProblemDetailsAdviceTest`, `PagingArgumentResolverTest` and `OffsetPagingTest` pass unchanged.
17. [P3] As a developer, I want media's short transactional steps in one bean, so that the self-invocation workaround is written once.
    - Independent test: `UploadSlotIT`, `PendingImageCleanupIT`, `ConfirmImageIT` and `ConfirmFailuresIT` pass unchanged.
18. [P3] As a developer, I want interfaces with one implementation and no test double removed, so that there is one file to read.
    - Independent test: `JwtAccessTokenIssuerTest`, `VipsImageProcessorTest` and `SmtpMailSenderTest` pass against the classes.
19. [P3] As a developer, I want the dead `CurrentUserApi.hasRole` and `lockIfPasswordHashIs` removed, so that no code lives only for its tests.
    - Independent test: `CurrentUserApiTest` and `SecurityContextCurrentUserTest` pass without their `hasRole` cases, and the build compiles.
20. [P3] As a Seller, I want product replace and publish to lock the Product exactly as before, so that racing edits still end in a consistent Product.
    - Independent test: `ProductPublishRaceIT` and `CatalogInvariantIT` pass unchanged.

## Non-Functional Requirements

- **Security:** no change. Tokens stay hashed with SHA-256, Reset links and codes are never stored by the idempotency store. Checked by the tests in stories 2 and 14 and by `SecuredEndpointsIT`.
- **Limits and timing:** none changed.
- **Concurrency:** the lock order in concurrency.md "Locking rule" is unchanged, and no keyed request holds the User row during a BCrypt check. Checked by the race tests in stories 1, 2 and 7, and by story 6.
- **Performance:** one Spring context for every integration test that uses only the shared fault seams, so a single-JVM `./mvnw verify` passes without running out of Postgres connections. Checked by story 9.
- **Retention:** none.
- **Observability:** log lines and their masking are unchanged. Checked by `EmailChangeLoggingIT`.
- **API contract:** `docs/api/openapi.yaml` is unchanged. Checked by `OpenApiDriftIT`.

## Implementation Decisions

- **Account locking (`identity`):** `UserLocks.lock`, returning a `LockedUser`, is the only way to lock the User row. The active and password-hash guards are `LockedUser` checks. `UserLockService`, behind `UserLockApi`, delegates to it. The other User lock queries, the dead one included, and the static `AuthService` lock helpers go. concurrency.md's "Not yet on `UserLocks`" line is removed in the same commit.
- **Email change idempotency (`identity`, `platform` unchanged):** Email change drops `@Idempotent`. Its writer calls `IdempotencyApi.execute` in its own transaction, like Email verification and Password reset, so the orchestrator's BCrypt check runs before any transaction opens. The orchestrator/writer split stays (transactions.md). The three private `once(...)` helpers MAY collapse into one if this adds a fourth copy.
- **Fault seams (tests):** every `@MockitoSpyBean` used for fault injection or interleaving is declared once on the `IntegrationTest` base and reset after each test. Existing gates (`MethodGate`, `PasswordCheckGate`, `HeldRowLock`, `FailCompletion`) stay the hooks.
- **Test layout:** tests move into the package of the code they test. The `idempotencytarget` package, its tag and its `Targets` helper go.
- **Token helpers (`identity`):** one opaque-token generator in the identity service root replaces the Reset and Refresh copies, with the same length and hash.
- **Email listeners (`notification`):** the three listeners become one class with one method per event. The app is not deployed, so no pending event publication names the old classes.
- **Media:** the image registration and stale-batch deletion steps join the existing image-records bean, each still in its own transaction.
- **Errors (`platform`):** the header and paging parameter exceptions become one exception with one handler.
- **Kept, with reasons in decisions.md:** `IdentityApi` and `AddressApi` with no caller until `order`; keyset paging; the two constraint-violation copies; SQL seeding through `IdentityDb`; the identity sub-package re-layout.
- No schema change, no migration, no API change, no new dependency.

## Testing Decisions

- The seam is HTTP, through the existing MockMvc integration tests. Behaviour is proved by the same tests passing before and after each ticket, not by new tests that name internal classes.
- New tests only where a ticket already plans one: `EmailChangeIdempotencyIT` (story 6 and the replay and race rows of ticket 03) and an `OpaqueTokensTest` unit test for the merged generator.
- A test is moved, merged or deleted only with a stated covering test, written in the commit or PR (testing.md "Test integrity"). Deleting `StaleEmailSuppressionIT` is allowed because its behaviour was dropped by the 2026-12-19 decision, which ticket 01 records in the owning spec first.
- Prior art: the race tests use `RaceSupport.raceAll` and the gates in `testsupport`; idempotency replay follows `VerificationResetIdempotencyIT`; transaction-timing assertions follow `AuthTransactionIT` and `VerificationResetTransactionIT`.
- Run each ticket's listed classes with `-Dit.test=<ClassIT>` after each edit, then `./mvnw verify` before done. Until ticket 04 lands, a single-JVM `verify` can fail with "too many clients" (error log `20261219-2040-test-contexts-exhaust-postgres-connections-again`).

## Out of Scope

- Merging `EmailChangeService` and `EmailChangeWriter`: open, needs a prototype first, and a merge would change transactions.md.
- Re-laying out `identity/internal/service` into an account core with an automated no-cycle rule: deferred until the credential-change rule next changes (decisions.md Q5).
- Deleting `IdentityApi` and `AddressApi`: rejected, they wait for `order` (decisions.md Q6).
- Moving every idempotent endpoint to the service-level path: rejected (the two-paths ADR).
- Seeding test data over HTTP: rejected, it slows every integration test (decisions.md Q8).
- Deleting keyset paging and extracting a constraint-violation helper: rejected for now (decisions.md Q10).
- Rate-limit values (OD-05) and the CORS allowlist (OD-07): not touched.

## Issues

| # | Ticket | Stories | Blocked by |
|---|---|---|---|
| 01 | [Fix the two verified test breaks](issues/01-fix-verified-test-breaks.md) | 8 | none |
| 02 | [One User-row lock route](issues/02-one-user-row-lock.md) | 1–3, 19 (lock query) | none |
| 03 | [Email change takes its idempotency key in the writer](issues/03-email-change-service-level-idempotency.md) | 4–7 | 02 |
| 04 | [One shared set of fault seams](issues/04-shared-fault-seams.md) | 9 | 02 |
| 05 | [Move audit-shaped tests; one replay test per endpoint](issues/05-rehome-audit-tests.md) | 10, 11 | 03, 04 |
| 06 | [Collapse duplicated test helpers](issues/06-collapse-test-helpers.md) | 12 | 05 |
| 07 | [Merge the token helpers](issues/07-opaque-tokens-and-identity-api-test.md) | 14 | none |
| 08 | [Drop duplicate architecture tests](issues/08-drop-duplicate-architecture-tests.md) | 13 | none |
| 09 | [Small cleanups](issues/09-small-cleanups.md) | 15–20 | 02, 04 |

## Further Notes

- Ticket 03 resolves error-log entry `20261219-2130-email-change-bcrypt-inside-idempotency-transaction`; ticket 01 resolves `…-2131-stale-email-suppression-it-disabled` and `…-2132-user-lock-api-it-waits-with-thread-sleep`; ticket 04 should resolve `20261219-2040-test-contexts-exhaust-postgres-connections-again`.
- Each ticket gets its own branch and a green `./mvnw verify` (git.md).
