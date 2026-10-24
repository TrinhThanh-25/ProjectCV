# Audit Planning Research

**Date**: 2026-10-23. Repository inspection only; no application tests or audit executed.

## Decision 1 — Inventory units and risk groups

**Decision**: Use spec B units and G0–G6 in plan.md, with stable IDs, caller/consumer links,
and complete scope reconciliation. Risk affects sequence, not review exclusions.
**Rationale**: One domain can hide shared utilities and cross-domain effects.
**Alternatives considered**: Controller-only sampling misses internal payment/shipping;
one enormous report pass obscures unfinished units; splitting by unit preserves completeness.

## Decision 2 — Authority is separate from code and assertions

**Decision**: Preserve constitution 1.1.0 and confirmed decisions in spec F with provenance.
Missing earlier domain specs remain unavailable, not silently reconstructed as files.
**Rationale**: Earlier email-only linking intent was superseded; current rejection/null
behavior cannot override confirmed rules. Record conflicts rather than automatically fixing.
**Alternatives considered**: Treating all existing tests as intended requirements; inventing
industry-default semantics. Both rejected by user scope.

## Decision 3 — No application design or new verification code

**Decision**: Data model and contracts describe audit records/report delivery only. Execute
existing safe tests later; report missing tests rather than implementing them.
**Rationale**: This audit must not implement its recommendations.
**Alternatives considered**: New entities/APIs/migrations, fixing null handling or security,
writing missing integration tests, or creating storage harnesses: outside authorization.

## Decision 4 — Existing Maven and disposable infrastructure

**Decision**: Use Java 25 and the wrapper, actual pom discovery and explicit selections where
needed. PostgreSQL ITs use PostgresTestConfiguration with postgres:18-alpine and ServiceConnection;
test profile keeps Flyway enabled and ddl-auto=validate. Do not add infrastructure dependencies.
**Rationale**: ServiceIntegrationSupport uses real transactions and guarded disposable cleanup;
a dev DB, in-memory replacement or test-level transaction would change the evidence.
**Alternatives considered**: Running production compose, shared DB, H2, create-drop: excluded.
**Evidence**: pom.xml; src/test/java/com/example/demo/config/{PostgresTestConfiguration,
RepositoryIntegrationSupport,ServiceIntegrationSupport,ApiIntegrationSupport}.java;
src/test/resources/application-test.properties.
**Limitations**: Availability of JDK/Maven/Docker/images/dependencies is an execution preflight,
not an unresolved business requirement. Record unavailable prerequisites as runtime blocks.

## Decision 5 — External boundaries require class-specific inspection

**Decision**: Do not equate the test-profile S3 endpoint localhost:4566 with disposable isolation.
Existing tests that only construct S3 beans or presign URLs may be safe after source review;
network operations require an already isolated existing test setup or are blocked.
**Rationale**: ImageUploadServiceImpl reads/copies objects before DB commit and deletes staging
after commit, including expiration paths. S3 rollback cannot be inferred from DB rollback.
**Alternatives considered**: Use live AWS/Google or arbitrary existing localhost service,
new mocks/harnesses, or call completion manually: excluded.
**Evidence**: media/service/ImageUploadServiceImpl.java; storage/service/S3StorageServiceImpl.java;
test profile. OIDC supplied-claims/handler tests do not prove remote protocol round trips.

## Decision 6 — Separate five completion dimensions

**Decision**: Report inventory, static review, assertion coverage, runtime results and requirement
authority independently as spec G requires. Read statuses cannot imply passed tests or no defects.
**Rationale**: An audit can find failed tests or unresolved rules without repairing them.
**Alternatives considered**: “All green” completion, code-coverage percentages or empty-finding
certification: rejected. Source deferrals require owner acceptance; runtime blocks remain visible.

## Planning resolution

All planning choices above are resolved. Tool availability and business gaps discovered later
are evidence/clarification records, not permission to change production/tests. Runtime evidence
is still pending execution; no setup, dependency installation or container launch is claimed.
