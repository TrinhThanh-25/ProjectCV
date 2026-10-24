# E-commerce Backend Constitution

This constitution defines project-wide rules. Feature requirements belong in `specs/`;
audit findings belong in feature gap records or audit documents. Existing code is evidence
of behavior, not automatic approval of that behavior.

## Core Principles

### I. Preserve Domain Architecture

- The repository root MUST contain `pom.xml`, `src`, and `Dockerfile`. Packages MUST remain
  organized by feature/domain under `com.example.demo`.
- The architecture MUST remain a domain-oriented modular monolith using layered architecture.
  Microservices, BFF, or additional frameworks MUST NOT be introduced without an explicit requirement.
- Controllers MUST handle HTTP concerns, activate applicable request validation, and delegate
  business operations to the appropriate service.
- Business services MUST have an interface and corresponding ServiceImpl. Services MUST use
  repositories belonging to their own domain and the owning domain's service interface for
  cross-domain operations. Repositories MUST handle persistence and queries, not orchestrate
  application workflows. Controllers and converters MUST NOT access repositories directly.
- Dependencies MUST avoid cycles. Abstractions MUST serve a concrete need.
- Changes MUST stay within the requested backend scope. Unrelated frontend or external
  directory changes require explicit authorization.

### II. Make Responsibilities and Names Explicit

- Service retrieval methods returning one entity MUST use `get...Entity`; entity collections
  MUST use `get...Entities`. DTO retrieval methods MUST use descriptive `get...` names.
  This convention does not rename repository queries, framework callbacks, converter methods,
  or creation/mutation methods returning entities. Private helpers SHOULD describe their purpose.
- Required entity getters MUST throw an appropriate custom exception when data is missing.
  Optional lookup contracts MUST be explicit. Callers MUST NOT repeat existence checks already
  guaranteed by a required getter; ownership and business eligibility remain separate checks.
- Methods with equivalent responsibilities SHOULD be consolidated within the changed scope.
- Converters MUST construct response DTOs and response collections. Nested responses MUST
  originate from their corresponding converters; preconverted nested DTOs MAY be passed in.
- Converters MUST NOT perform writes or business validation. Services MUST prepare required data;
  mapping MUST fit the use-case fetch plan without unintended lazy loading, hidden database
  queries, or N+1 behavior. Business calculations MUST have one authoritative implementation
  rather than copies across services, validators, and converters.
- Wildcard imports, including static wildcard imports, MUST NOT be used. Ordinary declarations
  MUST use imports instead of fully qualified class names. Explicit Java types SHOULD be used
  over var for clarity. Constructor injection SHOULD be used, with Lombok @RequiredArgsConstructor
  where appropriate. Methods MUST remain cohesive with clear responsibilities.
  Helpers SHOULD clarify responsibilities or remove meaningful duplication, not fragment code.
- Unexplained magic numbers and strings MUST be avoided. Stable domain concepts SHOULD use named
  constants or enums; environment/deployment-specific values MUST be externalized. Fixed demo
  policies SHOULD be documented. Obvious local literals need not become constants; speculative
  abstractions and mechanical externalization SHOULD be avoided to keep code understandable.

### III. Validate at the Correct Boundary

- Request DTOs MUST use Bean Validation for applicable format, nullability, blank, range, and
  structural constraints. Controllers MUST activate the appropriate validation mechanism.
- Domain validators MUST centralize business rules and persisted-state checks. Equivalent HTTP,
  entity, and database constraints are complementary defenses, not unnecessary duplication.
- Each feature specification MUST define meaningful omitted, explicit-null, empty, whitespace,
  false, zero, and collection semantics. Replacement, merging, removal, and clearing MUST be
  explicit where applicable; no universal null-clears or null-preserves policy applies.
  Ordinary DTO binding MUST NOT be assumed to distinguish omission from explicit null. Where
  confirmed semantics require that distinction, the spec MUST record the implementation
  requirement and any representation gap. Adoption MUST NOT silently alter PUT/PATCH behavior.
- Application-defined business failures MUST use descriptive custom exceptions and reuse the
  existing base exception groups where appropriate; no new single application base is required.
  GlobalExceptionHandler focuses on custom exceptions; it MUST NOT become a blanket replacement
  for framework exception handling.
- AuthenticationEntryPoint and AccessDeniedHandler handle applicable filter-chain failures.
  Framework/infrastructure exceptions MAY use their appropriate mechanisms and MUST NOT be
  wrapped solely to satisfy a naming convention.
- ApiError MUST remain the error contract unless explicitly changed; ProblemDetail is not mandated.
  Errors and logs MUST NOT expose stack traces, credentials, tokens, SQL details, or sensitive data.
  Exceptions SHOULD NOT replace ordinary branching when a clearer contract is available.

### IV. Protect Persistence and Transaction Semantics

- PostgreSQL and Flyway remain the persistence foundations unless explicitly changed.
  Applied shared-environment migrations MUST NOT be edited. New migrations MUST preserve
  existing data unless an explicitly approved requirement calls for a destructive change.
- SQL keywords and data types MUST be UPPERCASE in new or changed SQL.
- New schema work MUST use plural snake_case tables, snake_case columns, ordinary surrogate
  primary key column id, and `<entity>_id` foreign key columns with descriptive role prefixes where
  needed. Legitimate composite keys and established identifier contracts MUST be preserved.
- New named indexes/constraints MUST use `idx_<table>_<columns>`, `uq_<table>_<columns>`,
  `fk_<table>_<relationship>`, `ck_<table>_<rule>`, and, when explicitly named, `pk_<table>`.
  Names MUST be deterministic, descriptive, and fit PostgreSQL identifier limits. Existing
  objects MUST NOT be renamed or applied migrations edited merely to normalize names.
- Appropriate NOT NULL, UNIQUE, CHECK, and FOREIGN KEY constraints MUST protect final integrity.
  ddl-auto=update MUST NOT substitute for migrations.
- Associations SHOULD remain LAZY. Fetch plans MUST reflect use cases and be reviewed for
  missing paths, N+1 queries, pagination effects, and unnecessary fetching.
  Global EAGER fetching MUST NOT be used to conceal fetch problems.
- JPA entities MUST NOT use Lombok @Data. Equality, hashCode, and toString MUST avoid association
  traversal, unintended lazy loading, recursion, and unsafe dependence on mutable identity.
  Persisted enums SHOULD use EnumType.STRING for stable readable values unless an explicit
  existing mapping requires another representation.
- Prefer clear Spring Data derived queries. Use @Query only when there is a concrete reason;
  a separate justification document for each query is not required.
- Database-backed service reads MUST execute within appropriate read-only transactions;
  mutations MUST execute within read-write transactions. Participating helpers need not repeat
  annotations. Pure calculations and storage-only methods do not inherently require JPA transactions.
- Transaction boundaries MUST cover the business operation. Self-invocation MUST NOT be relied
  on to activate transactional proxy behavior. Do not explicitly set READ_COMMITTED when default.
- Transaction propagation MUST default to REQUIRED; alternatives and stronger isolation MUST
  have a concrete documented use-case reason.
- Locking MUST address actual conflicts. The current strategy is repository @Lock pessimistic
  locking; introducing optimistic locking requires an explicit requirement.
- Multi-resource locking MUST use clearly named orchestration helpers and consistent acquisition
  order. Locks MUST cover the relevant read/check/write sequence inside an active transaction.
  Multiple resources of the same type MUST be locked in stable identifier order.
  Locking a parent MUST NOT be assumed to lock its children automatically.
- Do not lock every read or increase isolation levels by default. Do not claim database
  transactions can roll back S3 operations or other external side effects.
- Production and Flyway-based integration tests MUST NOT use ddl-auto=create/create-drop.
  Cascade, orphanRemoval, and ON DELETE MUST reflect actual lifecycle ownership.
  Deletion MUST NOT cascade across independent aggregates without explicit justification.
- This amendment introduces no global retry or idempotency-key policy.

### V. Preserve Security and Configuration Boundaries

- Preserve local username/password authentication, JWT access tokens in HttpOnly cookies,
  Google OAuth2/OIDC login, roles, and permissions unless an approved requirement changes them.
  Permissions and resource ownership MUST both be checked where required; client-supplied user
  IDs MUST NOT be trusted as proof of identity. permitAll MUST NOT be assumed to bypass filters.
- HttpOnly-cookie JWT authentication MUST retain CSRF protection for state-changing requests.
  HttpOnly is not a substitute for CSRF protection.
- Google identities MUST NOT be automatically linked to local accounts solely by matching email.
  Confirmed Google login, stale-cookie, logout, password-change, and invalidation decisions
  MUST be preserved; conflicts MUST be identified rather than inventing behavior.
- Production CORS MUST use explicitly configured origins. Secrets and deployment-specific values
  MUST come from external configuration. Shared application files MUST NOT hardcode an active
  profile; test profile annotations and explicit deployment profile selection are permitted.
- Do not commit real .env files, credentials, private keys, build output, or local datasets.
  Sanitized example configuration MAY be committed when clearly named and explicitly unignored.
- AWS production SHOULD use IAM roles and the default credential provider chain. Alternatives
  require an operational rationale and MUST NOT hardcode credentials.
- Do not duplicate Spring Boot auto-configuration or add dependencies without a concrete need.
- Authentication, authorization, filters, and CSRF MUST NOT be disabled merely to make tests pass.
  Refresh tokens or another authentication transport MUST NOT be introduced without explicit scope.

### VI. Test Observable Behavior at the Appropriate Level

- Tests MUST reside under src/test/java, organized by feature/domain. Shared fixture, testdata,
  config, and E2E support packages MAY exist when they have a clear responsibility.
- Unit and slice classes MUST end in Test; integration classes MUST end in IT. Test methods MUST
  use methodName_shouldExpectedBehavior_whenCondition or methodName_shouldExpectedBehavior.
- One test method represents one behavior/business rule. Prefer @ParameterizedTest for the same
  rule and Arrange/Act/Assert structure with differing data. Keep different rules, exception types,
  and side effects separate when combining would obscure failures or require conditional logic.
- Use JUnit 5, AssertJ, and Mockito according to project configuration. Unit tests MUST NOT load
  Spring Context. Use real entities/DTOs; do not mock static methods or the component under test.
- Assert meaningful outputs, mappings, calculations, and side effects. Converter tests MUST cover
  public conversion methods and meaningful branches. Use verify only for important interactions.
- Controller slices MUST use MockMvc, injected ObjectMapper, and @MockitoBean where mocks are
  needed. Serialize normal request DTOs; use raw JSON for parsing/binding-specific scenarios.
- RepositoryIT MUST use @DataJpaTest, real repositories, and PostgreSQL Testcontainers.
  ServiceIT MUST use @SpringBootTest, PostgreSQL Testcontainers, and real internal dependencies.
  External services MAY be replaced with appropriate mocks or controlled test infrastructure.
- Integration schemas MUST be created through Flyway. Repository tests SHOULD use rollback;
  ServiceIT MUST NOT apply test-level @Transactional by default. Commit/rollback requirements
  MUST be checked through real transaction boundaries, with safe cleanup of committed data.
- API integration tests MUST exercise HTTP -> Controller -> Service -> Database. E2E tests SHOULD
  express complete user workflows without relying on shared mutable test state.
- Organize unit test data by domain. Integration fixtures SHOULD use EntityManager/TestEntityManager;
  JDBC is permitted for deliberate database-specific setup. Do not depend on fixed generated IDs.
- Tests MUST be independent and deterministic. Do not reduce coverage, remove boundary scenarios,
  disable checks, or change production behavior merely to make tests pass.
- Do not impose arbitrary coverage percentages or retest framework CRUD without meaningful value.
- Concurrency tests are currently deferred. Identify affected verification gaps and do not implement
  them unless requested. Passing sequential tests MUST NOT be presented as concurrency proof.

### VII. Keep DTO and HTTP Contracts Explicit

- HTTP responses MUST NOT expose JPA entities directly. Endpoints MUST use request/response DTOs
  suited to their contracts. Existing DTO organization MUST be preserved unless change is
  authorized; records remain permitted. Public business-facing services SHOULD return DTOs
  where appropriate to the consumer; internal domain operations MAY return entities.
  Success DTOs MAY be returned directly; no generic success wrapper is required.
- New API paths MUST use plural resource nouns and kebab-case multiword segments, with
  /api/me/... for authenticated-user resources where appropriate. Methods MUST follow HTTP
  semantics. Explicit business operations MAY use action segments when clearer than a
  resource-only representation. Established endpoint contracts MUST remain until change is approved.
- Successful GET MUST use 200; resource-creating POST MUST use 201; PUT/PATCH MUST use 200 with a
  response or 204; DELETE MUST use 204. Completed business-action POST MUST use 200, or 202 only
  for genuinely accepted asynchronous processing. Another status MAY be used when actual HTTP
  semantics require it and the contract documents it. Unsuccessful operations MUST use meaningful
  error statuses, never 200. Existing differences MUST be recorded as review gaps, not silently fixed.
- When pagination is required, Spring Data Pageable SHOULD be used where suitable to the query.
  Results MUST be converted to stable application-defined pagination response DTOs; Spring Data
  implementation serialization MUST NOT be required as the public contract. Specs MUST define
  filtering, sorting, ordering, and pagination behavior. Collections do not automatically require pagination.

### VIII. Represent Time According to Its Meaning

- Absolute timestamps MUST use Java Instant, PostgreSQL TIMESTAMPTZ, and UTC-based semantics
  independent of server-local timezone. External representations MUST be unambiguous, using UTC
  or an explicit offset according to the documented API contract. TIMESTAMPTZ MUST NOT be claimed
  to preserve an original timezone identifier.
- Calendar dates such as birthdays, local wall-clock times, and future schedules requiring a
  named timezone MUST use domain-appropriate types. They MUST NOT be converted to Instant
  indiscriminately.
- createdAt MUST represent creation and MUST NOT change on ordinary updates. updatedAt, where
  present, MUST represent the defined update event. Neither both fields on every entity nor
  introducing JPA Auditing is required.

### IX. Preserve Storage Identity and Publication Contracts

- Deployed environments MUST use AWS S3 and local development MUST use LocalStack S3 according
  to current configuration. The presigned upload -> staging -> completion validation -> final
  publication architecture MUST be preserved unless explicitly changed.
- Storage feature contracts MUST define upload states and allowed transitions, ownership,
  metadata/content verification, expiration, completion behavior, database/S3 failure consistency,
  and after-commit failure handling. Unimplemented expiration/abandoned-upload handling MUST be
  recorded as gaps or explicit exclusions, never claimed complete.
- Presigned URLs MUST be treated as temporary access, not durable identifiers. ImageUpload ID
  references and internal storage keys MUST be preserved; persisted references MUST NOT be
  replaced by temporary download URLs. Cleanup workers, resizing, size limits, and deletion
  workflows MUST NOT be invented without explicit feature scope.

## Current Project Decisions

These decisions describe current scope, not verified completeness. Recheck versions and technical
facts in the repository instead of treating this document as an implementation inventory.

- This e-commerce demo retains Java 25, Spring Boot parent 4.1.1, and AWS SDK BOM 2.57.2 as
  configured in pom.xml; Maven Wrapper selects 3.9.16. Spring Data JPA/Hibernate, PostgreSQL,
  Flyway, Spring Security, and Google OIDC remain configured foundations. Boot-managed dependency
  versions MUST be resolved from the existing build, not guessed or copied from another project.
  This amendment authorizes no upgrades. These are configured versions, not an execution claim.
- Confirmed profile/address/authentication decisions are recorded with provenance in
  specs/001-backend-audit/spec.md, section F; earlier domain specs are unavailable there.
  They MUST remain authoritative pending reconciliation with any recovered specs:
  - Profile omission preserves fields; explicit null preserves optional details, rejects
    username/email, and removes the avatar reference. Exposed profiles remain authenticated-only.
  - Nonempty address books have exactly one default; the first address becomes default; deleting
    it selects the newest remaining address. Direct unsetting is prohibited; null/omitted update
    flags preserve the default. Recipient phone is ten digits starting with 0; existing name and
    address rules remain.
  - Logout invalidates only the presented token. Password change invalidates all prior account
    tokens, including the caller's, and requires login again. Google requires verified email;
    existing links use provider/sub; linking requires local authentication and explicit action.
    Stale application cookies MUST NOT block Google login.
- Shipping displays existing shipment data; real-time tracking is outside default scope.
- Payment status and fulfillment status are independent. SUCCESS payment MUST NOT imply delivery.
  Current simulated payment behavior MUST NOT be represented as a completed payment gateway.
- Media references use ImageUpload IDs, not directly persisted external image URLs.
- Refresh tokens, payment gateways, admin features, and new storage workflows require explicit scope.
  Existing placeholders MUST be identified as incomplete, not documented as delivered functionality.
- Concurrency verification is deferred. Lock helpers do not themselves prove protection against
  deadlocks, overselling, quota exhaustion, or duplicate payment processing.
- Implementation-specific gaps MUST be maintained in relevant specs or audit records rather than
  accumulating transient method names and line-level findings in this constitution.

## Adoption and Transition Obligations

- New rules govern future or separately authorized work. Adoption MUST NOT authorize mass
  refactoring, API changes, schema normalization, or feature implementation. Reviews MUST
  distinguish confirmed intended rules, implementation evidence, and verification gaps.
- The development schema defines absolute timestamps as TIMESTAMPTZ from initialization;
  conversion-only migrations and historical-timezone acknowledgment settings are not retained.
  Imported timestamps MUST have verified timezone semantics before interpretation. Existing
  databases MUST NOT be reset without verifying disposability. Calendar-date and other time
  concepts retain their domain-specific contracts unless separately authorized.
- Existing HTTP status/path differences and field-presence limitations MUST be recorded for
  contract review. Confirmed omission/null distinctions require an adequate representation;
  current DTO binding MUST NOT redefine intent. Existing contracts remain until change is approved.
- Storage expiry checks on completion do not establish abandoned-upload cleanup. Missing lifecycle
  handling and database/external-effect failure recovery MUST remain visible as gaps or exclusions.
- Dependent Spec Kit templates/commands MUST be interpreted through this constitution. Generic
  language/path examples do not redefine the Java root layout. Optional test-generation wording
  does not waive required verification for authorized Java changes; documentation-only adoption
  requires no implementation artifacts. Dependent inconsistencies MUST be reported without edits.

## Retrospective Specifications and Clarification

- Existing features MAY be documented retrospectively without reimplementation. Reuse matching
  specs instead of creating overlapping feature directories.
- Clearly distinguish observed behavior, behavior demonstrated by tests, and intended requirements
  confirmed by the user. Source code and tests are evidence, not unquestionable requirements.
- Ask focused questions about meaningful ambiguity. Preserve confirmed decisions; leave unresolved
  requirements visibly unresolved instead of inventing answers.
- Confirmed behavior differing from code MUST be recorded as an implementation gap. Clarification
  alone MUST NOT authorize changing production code or tests.
- Specs MUST define business outcomes, acceptance scenarios, relevant errors, and exclusions.
  Shared rules SHOULD be referenced rather than copied. Feature numbering is an identifier, not
  proof of dependency order or completion.
- Use specs as living contracts after delivery. Subsequent requirement changes MUST identify affected
  specs and reconcile their confirmed rules; superseded decisions MUST not remain contradictory.
- Documentation-only adoption does not require plan/tasks/implement artifacts. Do not fabricate
  historical execution, test results, completion dates, or implementation tasks.

## Change Management and Verification

- Read relevant code, tests, configuration, and conventions before editing. Refactoring MUST preserve
  observable behavior; out-of-scope defects MUST be explained separately.
- Run checks appropriate to the change and report what actually ran, results, and limitations.
  Documentation-only work requires consistency, scope, and structure checks, not application tests.
- Java changes require relevant unit/slice checks and integration checks where persistence,
  transactions, security, or HTTP integration is affected. Use actual pom.xml test discovery rules;
  an IT suffix alone does not prove Maven executes that class.
- Integration runs MUST use disposable test infrastructure, not dev/prod databases. Missing Docker
  or other prerequisites MUST be reported rather than bypassed with weaker assertions.
- Do not overwrite unrelated user work. Pushes, deployments, and remote-history rewrites require
  explicit authorization.
- New tooling, stricter dependency approval rules, formatter plugins, CI requirements, or Docker
  requirements MUST NOT be introduced merely because another project's constitution uses them.
- Commits MUST follow Conventional Commits: `<type>(<scope>): <description>`. Scope is optional.
  Use English, lowercase type/scope, concise imperative descriptions, and no trailing period.
  Types: feat, fix, refactor, test, docs, style, chore, build, ci, perf, revert.
  Each commit MUST represent one cohesive change. Breaking changes MUST use ! or a BREAKING CHANGE footer.

## Governance

- MUST denotes a requirement; SHOULD denotes a preferred default allowing a documented reason for
  departure; MAY denotes permission. Current decisions may evolve through explicitly approved specs.
- Applicable principles MUST be checked during specification, planning, implementation, and review.
  Plans check compliance before research and after design. Checks MUST distinguish new violations
  from existing gaps; adoption MUST NOT trigger unrelated cleanup automatically.
- Exceptions MUST state rationale, bounded scope, impact, and the relevant approved decision.
  A feature spec MUST NOT silently override an enduring constitutional principle.
- Amendments MUST explain changes, check dependent Spec Kit templates/commands for consistency,
  preserve the original ratification date, and update version and last-amended date.
  This constitution-only task changes only this file; dependent inconsistencies must be reported
  for follow-up rather than silently changing other artifacts.
- Semantic versioning applies: MAJOR for incompatible removals/redefinitions, MINOR for new
  principles or material guidance, PATCH for non-semantic wording. Version 1.2.0 adds DTO/HTTP,
  absolute-time, and storage principles and materially expands naming, persistence, and transition
  guidance while preserving existing ProjectCV decisions. Review findings belong outside enduring
  principles; temporary amendment review comments MUST be removed before commit.
- Constitution maintenance MUST NOT implement features or refactor production code or tests.

**Version**: 1.2.0 | **Ratified**: 2026-10-23 | **Last Amended**: 2026-10-23
