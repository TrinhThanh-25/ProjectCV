# Implementation Plan: Backend Behavior, Requirements, and Convention Audit

**Branch**: `codex/version-1` (actual Git branch at planning; feature identifier 001-backend-audit)
**Date**: 2026-10-23 | **Spec**: [spec.md](spec.md)

**Input**: specs/001-backend-audit/spec.md, including the confirmed test-execution clarification.
This is an audit execution plan. “Implementation” in the template means producing audit
evidence/reports, never implementing future recommendations. Planning does not execute the audit.

## Summary

Review the entire current backend through a reconciled unit inventory, risk-prioritized
source traces, assertion mapping, and relevant existing tests on disposable infrastructure.
Deliver classified findings, field/state matrices, a clarification backlog and five independent
completion measures. Preserve current working-tree changes and confirmed session decisions.
Do not fix findings, modify tests/configuration, write migrations or perform concurrency tests.

## Technical Context

**Language/Version**: Existing Java 25 project; Markdown audit records and existing Maven wrapper.
**Primary Dependencies**: Spring Boot 4.1.1, MVC/Security/JPA/Validation/OIDC, Flyway, AWS SDK.
No new dependency or framework is planned.
**Storage**: PostgreSQL through existing Testcontainers postgres:18-alpine; existing S3 boundary
reviewed statically unless a selected existing test proves isolated storage. Audit data is files.
**Testing**: JUnit 5, AssertJ, Mockito, MockMvc; Surefire Test classes, Failsafe configured
RepositoryIT/ServiceIT/ControllerIT/FlowIT includes. Select by actual class/package, not only suffix.
**Target Platform**: Current Windows/PowerShell workspace; JDK 25, wrapper Maven, Docker for ITs.
**Project Type**: Documentation-only backend audit using existing executable verification.
**Performance Goals**: No new latency/throughput target. Audit completeness uses reconciled
inventory and evidence counts, not arbitrary coverage percentages.
**Constraints**: No production/test/migration/dependency/deployment changes; no dev/prod data;
no external Google/AWS calls; no concurrency tests; no unsupported business policy.
**Scale/Scope**: Every discovered production unit, HTTP/internal workflow, supporting component,
configuration group and test class. Denominators are measured at audit baseline, not invented.

## Constitution Check

Gate before research: PASS. Constitution v1.1.0 requires retrospective evidence separation,
field-presence semantics, security/ownership, existing persistence architecture, real test
boundaries, non-destructive changes and no invented completion. This plan preserves all.
Existing violations are audit findings rather than gate-triggered automatic repairs.

Gate after design: PASS. Records in [data-model.md](data-model.md), evidence contracts in
[contracts/reporting.md](contracts/reporting.md), and [quickstart.md](quickstart.md) retain those
boundaries. No new API, database table, test helper or configuration is designed. Runtime
limitations remain separate from source-review completion. No constitution exception needed.

## Project Structure

### Documentation (this feature)

- spec.md: accepted scope/decisions; unchanged by planning.
- plan.md: this execution sequence and requirement mapping.
- research.md: repository-grounded choices, alternatives, test/discovery/isolation limits.
- data-model.md: audit-record identities, relationships and status rules; no JPA changes.
- contracts/reporting.md: audit deliverable formats, referential checks and classification rules.
- quickstart.md: later execution/validation guide and test command patterns.
- audit/: later execution outputs only; do not prefill findings or reviewed statuses now.
  inventory.csv, authority.md, field-semantics.md, workflows.md, test-evidence.csv,
  executions.csv, findings.md, clarifications.md, coverage.csv, report.md, evidence/.
- tasks.md: not generated during planning; any later task breakdown must execute this audit only.

### Source Code (repository root)

Existing pom.xml, Dockerfile, compose.prod.yml, src/main/java/com/example/demo,
src/main/resources and src/test remain unchanged. Domain packages:
admin, auth, cart, catalog, common, config, engagement, media, order, payment, promotion,
shipping, shop, storage, user. No backend/frontend nesting or additional application is added.

**Structure Decision**: Keep audit artifacts under this feature; raw disposable build outputs
stay in target. Preserve run evidence before another command overwrites Maven reports.

## Audit Execution Groups

Each group is split into individual HTTP operations, internal entrypoints and shared supporting
units per spec B. A group is manageable only when each unit has named source/symbol, caller
links, applicable checks, test/assertion links, and explicit status. Split a group into
domain/operation batches as needed; do not reduce scope or substitute sampling for review.

| Group/order | Scope and concrete anchors | Review/output and verification | Dependencies |
| --- | --- | --- | --- |
| G0 Baseline, authority, isolation | Whole repository inventory; constitution; spec F; pom.xml; test support; config/deployment | Record revision/dirty state and file hashes, endpoint/class/test manifests, available requirements and confirmed decisions, test-discovery/isolation preflight. No business conclusions yet. | First |
| G1 Security and account ownership | auth, config/SecurityConfig/CorsConfig/JwtConfig; user controllers/services/validators; media ownership; nested resource gates; admin role stubs | Trace filter ordering, public stale-cookie behavior, status/authority reload, CSRF, OIDC subject/link/verified email, invalidation; profile/address semantics; permissions versus ownership; errors/privacy. Run relevant safe unit/slice and account/controller ITs. | G0; follow media consumer links into G3 |
| G2 Money, inventory and checkout | cart, catalog inventory/variant services, promotion, order/CheckoutServiceImpl/OrderServiceImpl, payment | Trace quote -> selection -> voucher allocations/redemptions -> grouped checkout/snapshots -> stock reservation -> payment/stock reduction. Record formulas, precision/caps/remainders, failure/rollback and repeat requests; inspect lock order statically. Relevant real DB/service/API/E2E tests. | G0/G1 identity/ownership baseline |
| G3 Media and persistence effects | media/ImageUploadServiceImpl/ImageReferenceServiceImpl, storage/S3StorageServiceImpl, migrations and all consumer references | Trace creation/completion/expiry/reattachment/readiness/ownership, idempotent branches, noRollbackFor, copy-before-commit and deletion-after-commit; preserve gaps where storage cannot be isolated without changing tests. | G0; reconcile G1/G2 attachments |
| G4 Catalog/shop and engagement | shop/catalog reads/converters/statistics, engagement wishlist/follow/review, shipping order composition | Eligibility, projections/fetches, repeated add/remove, review ownership/images null versus empty, active-shop following, follower/rating meaning; shipment existing-data exposure. Existing domain unit/repository/service/controller tests. | G1/G2/G3 shared invariants |
| G5 Shared conventions, config and full reconciliation | common/config, all remaining entities/queries/utilities; V1–V5; pom/Dockerfile/compose; all test layers and admin placeholders | Cross-package/interface/naming/converter/validator conventions, duplicate rules, fetch/query/lifecycle and constraint consistency, deployment/static build checks, unused components, test discovery. Reconcile every remaining unit and cross-domain trace. | G0–G4 |
| G6 Final synthesis and validation | All records, test runs, conflicts and deferrals | Deduplicate findings/questions, assign practical severity/confidence, verify source links and five completion dimensions, compare protected hashes; publish full/partial/accepted-deferral report honestly. No recommendations executed. | All reviews accounted for |

Risk order does not remove lower-risk work. Review each shared component once and link all
consumers, then assess each consumer's distinct preconditions/effects. Admin routes are audited
for actual gates/stub responses, not implemented. Shipping has no assumed tracking controller;
payment internal services are traced through order/cart callers.

### Complete scope and requirement traceability

| Spec coverage | Owner groups | Required linked evidence |
| --- | --- | --- |
| FR-001/014, inventory and completion | G0/G5/G6 | Endpoint/class/test reconciliation, inventory IDs, coverage dimensions |
| FR-002/005, workflow/state | G1–G4 | Request-to-response traces, formulas/state/failures/repeats |
| FR-003/010/015, authority/findings/questions | G0 and each group, G6 validation | Exact decision/constitution provenance; classification/severity/confidence |
| FR-004, field semantics | G1 profile/address; G2 cart/voucher; G4 review; G3 media | Presence/null/empty/false/zero matrices and DTO expressiveness |
| FR-006, validation/security/errors | G1–G5 | Validation layers, permission/owner/parent checks, error and rejected effects |
| FR-007, persistence/external effects | G2/G3/G5; all DB consumers | Proxy/transaction/lock/query/fetch/lifecycle/constraint evidence |
| FR-008, conventions | Each group, G5 reconciliation | MUST violation versus SHOULD/optional improvement |
| FR-009/013, existing tests | Each group, G0 discovery/G6 results | Assertion mapping, selection manifests, run outputs or block reasons |
| FR-011/012, honest coverage and no fixes | G0 baseline, G6 final | Coverage status, deferral authority and protected change comparison |
| SC-001–008 | G6 | All five completion counts and report acceptance |

Spec A rows map completely: auth/users/addresses/admin to G1; cart/checkout/orders/payment/
promotions/inventory to G2; media/storage to G3; shops/catalog/engagement/shipping to G4;
shared/persistence/config/deployment/tests to G0/G5 plus their domain consumers. No row is excluded.

## Source Review and Evidence Method

For each unit capture baseline source path/symbol and exact rule. Follow HTTP field binding
and security before services, validation, repositories/constraints, external effects and DTO
conversion; trace internal operations from actual callers. Fill spec D/E matrices for relevant
cases, including rejected-operation effects. Distinguish DTO representability, direct converter
tests and end-to-end HTTP behavior. Link methods by source reference; current code is not intent.

Trace query predicates/fetch shapes and consumers with OSIV disabled; evaluate missing fetches,
N+1, unnecessary loading and pagination where relevant. Trace actual transactional proxy entry,
propagation/read-only writes, flush/dirty checking, bidirectional state, integrity/races and
pessimistic lock order. Reason about concurrency risks only; never run a contention test.
S3 writes and after-commit failures receive separate evidence from database transactions.

Use spec F confirmations for default addresses, ten-digit address phone, logout/pw invalidation,
verified Google email and explicit linking, stale cookies, and profile omission/null/avatar rules.
Recover missing specs only if actually available; preserve provenance and conflicts. Never
reinstate superseded email-only automatic linking or transfer address-phone rules to profile.

## Test Selection and Disposable Infrastructure

Use [quickstart.md](quickstart.md) for command forms and isolation gates. Before running each
class inspect annotations/support, profile, mocks, fixture DB connection and external calls.
Record safe/blocked status and reason. No tests are modified or added to obtain evidence.

1. Run existing relevant unit and controller slices per group after preflight. Include common
   handlers/converters/validators/utils. Keep production filters/authorization enabled.
2. Run existing repository/service/API classes for reviewed DB behavior using the existing
   Testcontainers connection and Flyway schema. Service runs must preserve real commits/
   rollbacks/cleanup; do not add test-level transactions or switch to H2/create-drop.
3. Run UserFlowIT and CheckoutPaymentFlowIT after their dependencies have been inspected.
   Their real local HTTP is not proof of remote Google/payment-provider behavior.
4. Reconcile all discovered test classes with actual effective Surefire/Failsafe rules.
   Supplement default selection explicitly where safe; zero tests or skipped tests are not passes.
5. Record every required case without an existing safe assertion as a verification gap.
   Do not build a test, new harness, mock override or storage workflow to fill it in this audit.
6. Failures are evidence; preserve initial output and investigate statically. Repeat only
   when an environmental cause or a changed selection justifies it. Do not edit application
   behavior/tests or disable security to make commands pass.

Use only test credentials/profile and disposable DB. localhost:4566 is not automatically
disposable S3; storage-touching classes must prove isolation or be blocked. No live Google/AWS
credentials or calls, no production compose startup, no global Docker cleanup and no unrelated
container destruction. Build/network prerequisite failures are recorded; approvals are requested
only if actually required by tool permissions. No application tests execute during this plan step.

## Reporting and Completion Checks

Produce the [reporting contract](contracts/reporting.md) artifacts during execution, updating
coverage after each batch. Findings retain stable IDs and separate authority, observation,
assertion, execution, severity and confidence. A bounded no-finding conclusion lists reviewed
branches; it never means exhaustive correctness.

Before final delivery reconcile inventory against actual files/routes/test classes; validate
every link/ID, consumer, field matrix and required cross-domain trace. Check spec C completeness
for every finding, deduplicate questions and preserve confirmations. Report independently:
inventory mapped/total; static reviewed/total plus accepted deferrals; cases with assertions/
reviewed important cases plus explicit gaps; runtime selected/discovered/executed/skipped/
failed/blocked counts; confirmed/unresolved business rules. No arbitrary percent gate.

Owner acceptance is required to call source-review deferrals accepted. Without it, deliver
a partial audit. Runtime blocks remain visible even when source review is complete; failed
tests do not require repair. Final protected-file hashes/diff must match baseline except
authorized audit documents and disposable build/report outputs. Preserve unrelated user edits.

## Complexity Tracking

No new architectural complexity or constitution exception is introduced. Record discovered
application violations in findings; do not reinterpret them as planned production changes.
