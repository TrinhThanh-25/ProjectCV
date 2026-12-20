# Architecture review: decisions

Decided 2026-12-20 in a grilling session over [the survey](2026-12-19-survey.md) and [the overengineering audit](overengineering-audit.md). No open `OD-NN` item was touched (OD-05 and OD-07 are not involved: rate limits need no change). No domain term was renamed, so `CONTEXT.md` is unchanged.

Outcome: **a** change the code, **b** change the standard, **c** keep it, reason recorded.

| # | Finding (source) | Outcome | Reason | Standard / ADR changed | Ticket |
|---|---|---|---|---|---|
| Q1 | `StaleEmailSuppressionIT` `@Disabled`; `Thread.sleep` in `UserLockApiIT` (survey 5) | a | Both break testing.md. The disabled class tests behaviour dropped on 2026-12-19, so it is deleted with that decision recorded, not weakened. | none | [01](issues/01-fix-verified-test-breaks.md) |
| Q2 | Idempotency filter holds the transaction over BCrypt (survey 2; audit "kept") | b + a | Keep both paths, split by slow work. Moving every endpoint to the service path would rewrite five endpoints to fix one. | concurrency.md, Idempotent requests: new bullet naming both paths; [ADR draft](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md) | [03](issues/03-email-change-service-level-idempotency.md) |
| Q3 | Five User-row lock queries, three entry points (survey 1; audit 6, 10) | a | One lock route makes the lock order checkable in one place. | concurrency.md:22 "Not yet on `UserLocks`" is removed by the ticket's commit | [02](issues/02-one-user-row-lock.md) |
| Q4 | ~25 ITs spy internal beans; each spy set is a new context (survey 4) | b + a | Race and fault tests need internal seams; one shared seam set stops the context explosion (open error `20261219-2040-test-contexts-exhaust-postgres-connections-again`). | testing.md, Test rules: Mockito mocks only at API boundaries; fault-injection spies only through the shared seam set on `IntegrationTest` | [04](issues/04-shared-fault-seams.md) |
| Q5 | `identity/internal/service` sub-packages import each other in cycles (survey 3; audit 3) | a (tokens) + c (re-layout) | Merge `ResetTokens`/`RefreshTokens` now. The re-layout and an automated no-cycle rule cost a lot while the code still settles; revisit when the credential-change rule next changes. | architecture.md: feature sub-packages SHOULD depend on the service root, not each other | [07](issues/07-opaque-tokens-and-identity-api-test.md) |
| Q6 | `IdentityApi`, `AddressApi` have no production caller (audit 4) | c | Shapes are decided in ADRs for `order`; each is under 40 lines; deleting means editing the module table and two ADRs, then re-adding. `EmailVerificationIT` stops relying on `IdentityApi` by accident. | architecture.md module table: both marked "no caller until `order`" with the reason | [07](issues/07-opaque-tokens-and-identity-api-test.md) |
| Q7 | Tests grouped by audit row, not module (survey 5) | a | testing.md: test classes mirror the production package. | concurrency.md:39 tag updated by the ticket's commit | [05](issues/05-rehome-audit-tests.md) |
| Q8 | Duplicated test helpers; SQL seeding of identity tables from 40 files (survey 6; audit 1) | a (helpers) + c (SQL seeding) | HTTP seeding slows every IT; identity's columns already live in one file. | testing.md: identity data seeded with SQL only through `IdentityDb` | [06](issues/06-collapse-test-helpers.md) |
| Q9 | Architecture tests repeat `modules.verify()` (survey 7) | a | ADR-0037 makes `allowedDependencies` the source of truth. | none | [08](issues/08-drop-duplicate-architecture-tests.md) |
| Q10 | Small cleanups (audit 2, 5, 7, 8, 9, 13) | a | No standard requires them; each removes a copy or a dead path. | none | [09](issues/09-small-cleanups.md) |
| Q10 | Keyset paging has no endpoint (audit 11) | c | api.md makes keyset the rule for buyer feeds; the shape is decided. | none | — |
| Q10 | Shared constraint-violation helper (survey 8; audit 12) | c | Two copies is the edge; extract at the third caller. | none | — |
| Q11 | ADR for the two idempotency paths | written | Passes the ADR test: hard to reverse, surprising, real trade-off. | [ADR draft](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md) | — |
| Q12 | Per-endpoint idempotency tests | a | Mechanism tested once; each endpoint keeps one replay test plus its own behaviour. The PR maps each removed test to the test that covers it. | none | [05](issues/05-rehome-audit-tests.md) |

Error-log entries for the verified findings: `20261219-2130-email-change-bcrypt-inside-idempotency-transaction`, `20261219-2131-stale-email-suppression-it-disabled`, `20261219-2132-user-lock-api-it-waits-with-thread-sleep`.

Order: 01 and 02 first (lowest risk, clear the ground), then 03, 04, 05, then the rest. One branch and one green `./mvnw verify` per ticket.
