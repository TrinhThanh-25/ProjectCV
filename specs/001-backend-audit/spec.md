# Feature Specification: Backend Behavior, Requirements, and Convention Audit

**Feature Branch**: No branch created
**Feature Directory**: specs/001-backend-audit
**Created**: 2026-10-23
**Status**: Audit scope specified; comprehensive audit not performed
**Input**: Comprehensive backend audit request supplied in Pasted text.txt.

## Clarifications

### Session 2026-10-23

- Q: Should the later audit execute existing tests, or only inspect source code and test assertions? → A: Inspect source and run relevant existing tests using disposable infrastructure; do not change tests or use dev/prod data.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Establish evidence-backed backend coverage (Priority: P1)

As the project owner, I need an inventory and traceable review of the existing backend so
that incomplete workflows and unreviewed areas cannot be mistaken for completed functionality.

**Why this priority**: All conclusions depend on a bounded, reproducible inventory.
**Independent Test**: A reviewer can select any mapped endpoint/domain and locate its review
status, source references, evidence limitations, and relevant workflow traces.

**Acceptance Scenarios**:

1. **Given** the current repository, **When** the audit establishes its baseline, **Then**
   every application domain, endpoint method/path, internal workflow, configuration area,
   and test layer has an inventory entry and recorded review status.
2. **Given** a cross-domain workflow, **When** reviewed, **Then** inputs, security, validation,
   orchestration, persisted/external effects, responses, failures, and assertions are traced.
3. **Given** only a stub controller or mock-based test, **When** assessed, **Then** neither
   is represented as completed business functionality or full integration verification.

### User Story 2 - Separate defects from missing decisions (Priority: P1)

As the owner, I need findings that distinguish confirmed-rule violations from unresolved
business policy, so follow-up changes address evidence rather than reviewer preference.

**Why this priority**: Misclassifying uncertainty can produce incorrect or unauthorized fixes.
**Independent Test**: Independently review one finding of each classification against its
requirement authority and triggering scenario.

**Acceptance Scenarios**:

1. **Given** behavior contradicting a confirmed rule, **When** reported, **Then** the finding
   cites the rule, observed behavior, reproducible trigger, and meaningful test evidence/gap.
2. **Given** behavior without established intent, **When** reported, **Then** it is marked
   unresolved and includes a focused question, not an invented expected result.
3. **Given** conflicting sources, **When** assessed, **Then** the conflict is explicit and
   previously confirmed decisions remain intact until a new decision supersedes them.
4. **Given** a convention deviation, **When** prioritized, **Then** severity reflects its
   practical impact and mandatory versus advisory authority, not style preference alone.

### User Story 3 - Make field and state semantics reviewable (Priority: P1)

As the owner, I need explicit input and transition matrices to identify gaps affecting
privacy, data loss, money, inventory, and consumption of vouchers.

**Why this priority**: Missing/null/false/empty values and repeated requests can alter outcomes.
**Independent Test**: Trace an omitted-field update and a failed/repeated checkout or payment
through the matrices, source, transaction boundaries, and existing assertions.

**Acceptance Scenarios**:

1. **Given** a relevant request field, **When** audited, **Then** applicable omission, null,
   empty, whitespace, collection, false/zero, valid, and invalid cases are explicit or unresolved.
2. **Given** checkout/payment/media completion, **When** traced, **Then** success, failure,
   repeated-request effects, calculations, and rollback limits are recorded.
3. **Given** an S3 effect or pessimistic lock, **When** assessed, **Then** database rollback
   is not assumed to undo storage, and locking is not presented as concurrency proof.

### User Story 4 - Receive a usable audit report without application changes (Priority: P2)

As the owner, I need a prioritized findings/clarification backlog and honest coverage record
that can inform separately authorized work.

**Why this priority**: The audit must produce reviewable decisions without silently fixing code.
**Independent Test**: Check report completeness, finding links, deferred areas, execution log,
and before/after repository scope evidence.

**Acceptance Scenarios**:

1. **Given** the audit report, **When** inspected, **Then** all findings use the contract below,
   and each remaining unknown or limitation is visible with a next action.
2. **Given** tests were only read or prerequisites were unavailable, **When** reporting,
   **Then** no pass, exhaustive correctness, or full-flow verification is claimed.
3. **Given** audit completion, **When** changes are checked, **Then** production, tests,
   migrations, dependencies, deployment files, and operational data remain unchanged.

### Edge Cases

- No feature specs available, relocated documents, stale feature pointers, or missing decisions:
  record unavailable evidence; do not reconstruct approved requirements from code.
- A test named expired-token uses malformed text: distinguish real signed expiry from an
  invalid string. permitAll does not guarantee bypass of earlier authentication processing.
- A converter accepts null while HTTP validation rejects it: record both boundaries.
- Empty versus omitted collections, false selection, zero quantity, and absent vouchers
  require field-specific rules; do not impose one global update policy.
- Validating a nested ID without checking parent/owner relationships is a distinct concern
  from requiring a permission.
- Defaults, display quotes, persisted snapshots, payment success, and fulfillment status can
  differ legitimately; do not call differences defects without the relevant invariant.
- Mocked collaborators and fixtures may bypass validation, real transactions, or filters.
- An IT suffix may not match Maven includes. No findings is not a correctness certificate.
- Shared rules may be reviewed once but every affected endpoint must link that evidence.
- A technical failure demonstrated statically may be reported with a reasoned counterexample;
  label it unexecuted instead of fabricating reproduction results.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The audit MUST inventory all existing domains and endpoint groups in A, expand
  them to actual method/path operations, and discover additional existing components at baseline.
- **FR-002**: Every meaningful workflow MUST be traced using B, including internal operations
  lacking their own controller. No nonexistent controller or endpoint may be invented.
- **FR-003**: Evidence MUST distinguish confirmed intended, observed, tested, unresolved,
  implementation-defect, convention-issue, and verification-gap statements using C.
- **FR-004**: Applicable field semantics MUST be recorded using D; unsupported operations and
  impossible DTO representations MUST be identified without choosing a new business policy.
- **FR-005**: State transitions, formulas, repeated requests, and side effects MUST use E.
- **FR-006**: Validation/security/ownership/error analysis MUST include rejected-operation
  effects and differences across branches and layers.
- **FR-007**: Persistence analysis MUST inspect transactions/proxies, lifecycle ownership,
  queries/fetching, integrity constraints, lock ordering, and external-effect consistency.
- **FR-008**: Mandatory constitution rules MUST be distinguished from SHOULD guidance and
  optional improvements; exceptions require authority and rationale.
- **FR-009**: Important behaviors MUST map to meaningful existing assertions and actual Maven
  discovery rules; execution status and limitations MUST be explicit.
- **FR-010**: Unresolved decisions MUST enter F without overwriting prior confirmations.
- **FR-011**: Every area MUST have G coverage status, including partial/unreviewed areas;
  completeness claims require evidence, not absence of findings.
- **FR-012**: The audit MUST produce documentation only. Automatic fixes, feature construction,
  new tests, migration edits, destructive data operations, and broad refactoring are excluded.
- **FR-013**: The later audit MUST inspect source and run relevant existing tests using
  disposable infrastructure. Tests MUST NOT be changed; dev/prod data and concurrency tests
  remain excluded. Missing prerequisites or failed runs MUST be recorded as verification
  limitations, not bypassed or reported as passes.
- **FR-014**: Inventory units and shared-consumer links MUST follow B; coverage and completion
  MUST be evaluated independently across the five Definition of Done dimensions.
- **FR-015**: Findings MUST separate severity, confidence, classification, evidence, and execution
  status using C. Authority conflicts MUST retain all relevant sources and provenance.

### A. Scope Inventory

Paths below are relative to src/main/java/com/example/demo unless otherwise stated.
These are inspected scope anchors, not completed audit results. Each row must expand into
method/path entries with source references during the later audit.

| Area | Actual endpoint/component anchors | Required review focus |
| --- | --- | --- |
| Authentication | auth/controller/AuthenticationController.java; CsrfController.java; config/SecurityConfig.java; auth/oauth2 | Registration/login/logout/password; Google start/callback; provider/sub links; JWT/cookies; CSRF/CORS; account/authority checks |
| Users/profile/roles | user/controller/MeController.java, UserController.java; user/service/UserServiceImpl.java, RoleServiceImpl.java | Private/exposed response; updates; uniqueness; avatar; statistics; role reads |
| Addresses | user/controller/AddressController.java; AddressServiceImpl | Ownership, first/default selection, switching/deletion, nullable flag, recipient constraints |
| Shops | shop/controller/ShopController.java; shop/service/ShopServiceImpl.java | Shop eligibility, exposed data, products, owned-shop statistics |
| Catalog | catalog/controller/ProductController.java; catalog services/entities/repositories | Product/variant eligibility, prices, available stock, images, statistics, fetch plans |
| Media/storage | media/controller/ImageUploadController.java, ImageReferenceController.java; ImageUploadServiceImpl, ImageReferenceServiceImpl; storage/service/S3StorageServiceImpl.java | Creation/completion/expiry, ownership/readiness, attachment, S3 effects and after-commit cleanup |
| Wishlist/following | engagement/controller/WishlistController.java, FollowedShopController.java | Eligibility, add/remove/repeat behavior, active-shop filtering and statistics |
| Reviews | engagement/controller/ProductReviewController.java, OrderItemReviewController.java | Order/item/owner eligibility, rating, edits, image null/empty semantics, calculations |
| Promotions | promotion/controller/VoucherController.java, ShopVoucherController.java, UserPlatformVoucherController.java; promotion services/util | Availability, limits, user allocations, selection, redemption, minimum spend/caps/rounding |
| Cart | cart/controller/CartController.java; cart services/converters | Quantity, variant switching/merge, selection including unavailable items, voucher replacement/removal, quotes |
| Checkout | CartController checkout; order/service/CheckoutServiceImpl.java | Selected items, address ownership, grouping, snapshots, discounts, shipping, reservation, rollback |
| Orders | order/controller/OrderController.java; OrderServiceImpl, OrderItemServiceImpl | Owned reads, initialization, state and snapshots, payable totals, repeated payment orchestration |
| Payments | payment/service/PaymentServiceImpl.java and its validator/repository/converter | Pending initialization, amount consistency, simulated success, repeats; no standalone payment controller inferred |
| Shipment information | shipping/service/ShippingServiceImpl.java and domain entities/repositories/converters | Existing data exposed through orders; no tracking endpoint/workflow inferred |
| Admin placeholders | admin/controller/AdminUserController.java, AdminShopController.java, AdminProductController.java, AdminPlatformVoucherController.java | Role/CSRF gates and incomplete/501 scope; not delivered administration |
| Shared infrastructure | common, config, storage/config; DemoApplication.java | Error hierarchy/handlers, security, utility/calculation ownership and framework configuration |
| Persistence/config/deployment | src/main/resources/db/migration; application*.properties; Dockerfile; compose.prod.yml; pom.xml | Integrity/lifecycle, profiles/env/credentials, startup/build artifact and dependency/test configuration |
| Tests | src/test/java/com/example/demo and src/test/resources | Unit/slice/repository/service/API/E2E, fixtures/testdata, filters, real boundaries and discovery |

Actual endpoint families include /api/auth, /api/csrf, /api/me, /api/me/addresses,
/api/users/{userId}, /api/shops/{shopId}, /api/products, nested product reviews,
/api/image-uploads, /api/images, /api/me/wishlist, /api/me/followed-shops,
/api/platform-vouchers, /api/shops/{shopId}/vouchers, /api/me/platform-vouchers,
/api/me/cart, /api/me/orders, nested order-item reviews, and /api/admin groups.
Framework OAuth initiation/callback paths must also be reviewed.

### B. Audit Procedure

A reviewable unit is one HTTP method/path operation, one internally triggered business
operation, or one shared supporting responsibility (query, validator, converter, configuration,
entity mapping, migration constraint, or test support component). Each unit MUST have a stable
inventory ID and domain, type, source path/symbol, entrypoint or caller links, and review status.
Methods may be grouped only when their branches and consumers remain individually traceable.
Inventory MUST reconcile production packages/classes and mapped controller operations against
the scope register, and test files against their layer and actual discovery configuration.
Framework routes, callbacks, scheduled/event operations, and internal service operations MUST
be included when present; absent operation types are recorded as not present, not invented.
Shared components MAY be reviewed once, but all consumers MUST link the review and assess
consumer-specific preconditions and effects. Unused components remain inventory entries.

Later planning SHOULD prioritize security/ownership, money/stock/vouchers, integrity/concurrency,
cross-domain transitions, field semantics, test reliability, then configuration/conventions.
Risk ordering changes execution order, not scope; lower-risk units cannot silently disappear.

1. Record baseline date/revision when available, dirty/untracked state without reverting it,
   source inventory, constitution version, available specs, configuration sources, and limitations.
   Do not read or reproduce secret values; inspect configuration references and safe examples.
2. Build an authority register: exact rule/source/decision, confirmation state, affected flows,
   superseded decisions and unresolved conflicts. Code/test defaults are not requirement authority.
3. Enumerate each HTTP operation and internal orchestration. Trace request deserialization and
   field presence -> security/CSRF/permission -> DTO/domain/ownership validation -> service calls
   -> repository/query/locks/constraints and external effects -> converter/response/error.
4. Inspect request/response DTOs, services/interfaces, validators, converters, shared utilities,
   entities/repositories/migrations and relevant configuration for each trace.
5. For each workflow record calculations, defaults, transitions and repeats. Evaluate price
   sources/snapshots; on-hand/reserved/available quantities; discount ordering/caps/minimum spend;
   shipping, allocation/remainders and precision; cart/checkout/order/payment consistency;
   voucher usage/allocation counters; statistics. Include formulas and small counterexamples
   where useful, labeling policy uncertainty instead of inventing equations as requirements.
6. Trace actual transaction entry/proxy participation, read-only versus mutation, fetch paths,
   N+1/unnecessary loading, cascades/orphans/ON DELETE, bidirectional updates, integrity and lock
   acquisition order. Distinguish DB commit/rollback from external/after-commit effects.
7. Map success/failure/boundary/presence/state cases to exact test assertions. Inspect fixtures,
   mocks, filters, transaction wrappers, cleanup, independence, naming and Maven discovery.
   Run relevant existing tests against disposable infrastructure, recording exact commands,
   discovered/selected tests, results, and prerequisite limitations separately from source analysis.
8. Produce matrices and findings with practical prioritization. Deduplicate shared rules by
   reference while preserving endpoint/branch coverage. Route unclear intent into F.
9. Reconcile report against inventory, authority, limitations, unresolved decisions and scope
   evidence. Later audit test execution is authorized only with disposable infrastructure; concurrency execution
   is neither required nor in scope. This specify step executes no application tests.

### C. Findings Contract

Every actionable finding MUST have:

| Field | Required content |
| --- | --- |
| Identifier | Stable unique audit ID, retained across revisions |
| Domain/workflow | Inventory/operation and related trace |
| Classification | Confirmed defect, demonstrable technical failure, mandatory convention issue, unresolved requirement/conflict, verification gap, or optional improvement |
| Severity/impact | Critical/high/medium/low with concrete affected users/data/resources; unresolved or advisory items may be unassessed/informational with explanation |
| Source references | Actual repository file and method; line/revision when useful |
| Observed behavior | What source or executed reproduction establishes; inference labeled |
| Requirement authority | Exact confirmed rule/decision, constitution clause, or explicit unresolved intent |
| Trigger | Inputs, caller/ownership/state, preconditions and sequence sufficient to reproduce or reason about it |
| Test evidence/gap | Test class/method and actual assertions, limitations, discovery and execution status |
| Evidence status and confidence | Static observation, static inference/counterexample, inspected test only, executed test, reproduced failure, or external interaction observed; confidence high/medium/low with rationale |
| Execution reference | Exact command/environment/baseline, selected and discovered tests, result counts and relevant output when executed; otherwise not run/blocked/not applicable and reason |
| Recommended next action | Clarify, verify, document, or separately scope a fix; no automatic fix |
| Clarification required | Yes/no plus precise decision and related backlog ID |

Confirmed intended/observed/tested/unresolved labels MUST remain distinct inside findings.
A defect requires a confirmed-rule contradiction or demonstrable technical failure; an
unspecified policy is not a defect because another design is preferred. Severity tracks
practical impact, not convention deviation count. Preserve contradictory evidence explicitly.

Classification MUST distinguish confirmed requirement violations from demonstrable technical
failures, convention violations, unresolved requirements, verification gaps, and optional
improvements. A technical failure may be established by a sufficient static proof without a
business rule, but MUST be labeled statically demonstrated, not runtime reproduced.

Severity criteria (independent of classification, evidence status, and confidence):
- **Critical**: evidenced systemic compromise, broad unauthorized control/data exposure, or
  widespread irreversible loss/corruption under stated conditions.
- **High**: material unauthorized access, financial/stock corruption, data loss, or failure of
  a core workflow with a credible trigger and meaningful affected scope.
- **Medium**: bounded incorrect behavior, recoverable integrity/reliability problems, or a
  concrete maintainability risk with demonstrated operational consequences.
- **Low**: limited impact with a practical workaround or localized maintenance consequence.
- **Informational**: observation or optional improvement without demonstrated harm.
- **Unassessed**: impact cannot yet be established; record the missing evidence/decision.

Each assessed severity MUST explain exposure, scope, and consequence. A naming/style deviation
alone does not establish security or financial impact. Avoid standalone cosmetic findings
unless needed to establish a mandatory convention violation or a recurring practical problem.

Authority records MUST identify exact constitution clauses, specification requirement IDs,
or confirmed decision text/provenance/date; source, tests, and execution records remain separate
evidence links. Missing historical authority MUST remain marked unavailable; preserve recorded
decisions without falsely claiming independently recovered confirmation. Conflicts require
linked competing sources and a clarification entry, not an arbitrary precedence assumption.

Static review includes source/test inspection, proxy/transaction and SQL/JPA analysis, and
reasoned counterexamples. Runtime verification requires actual execution. Mock-based tests
prove only their exercised boundary; locks do not prove concurrency safety, and database
rollback does not prove storage rollback. This refinement requires no application execution.

### D. Field Semantics Matrix

The later audit MUST populate this schema per relevant endpoint/field:

| Endpoint/method | Field | Omitted | Explicit null | Empty/whitespace/empty collection/false/zero (applicable cases separately) | Valid/invalid values and current outcome | Confirmed intent/source | Unresolved decision |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Inventory operation reference | Actual request field | Preserve/clear/reject/default or unknown | Separate outcome | Separate applicable outcomes | Validation, persisted/response effect, evidence | Decision reference or unconfirmed | Focused question or none |

This is a reporting schema, not completed audit data. Do not mechanically apply irrelevant
cases. Distinguish deserialization representation from DTO validation and direct service/
converter calls. Identify whether presence/null distinction can express intended operations.
For collections distinguish replacement, merge, add/remove and clear. Include review imageIds,
profile fields/avatar, address isDefault, actual cart selection fields, quantities, and selected
vouchers after checking their real DTO names. Do not invent PATCH or universal PUT semantics.

### E. Behavior and State Matrix

| Operation/trace | Preconditions | Inputs/defaults/calculations | Persisted state changes | External effects/response | Repeated request | Failure/rollback/commit effects | Unresolved decisions |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Inventory workflow reference | Caller/ownership/eligibility/state | Evidence or unresolved | Before -> after, entities/counters | DB versus storage/provider effects and response | Reject/no-op/reapply/unknown with evidence | Which writes/effects remain; exact error evidence | Backlog references |

Required trace set: local/social auth and password/logout; profile/avatar and default-address
lifecycle; shop/product eligibility into wishlist/follows/cart; cart quantity/variant merge and
selection; platform/shop voucher selection/allocation/redemption; selected-item checkout grouped
by shop with address/order/item snapshots and reservation; order payment with stock reduction;
review creation/update/images; media creation/completion/expiry/attachment and storage cleanup;
order response composition with payment and shipment data. Include failures at meaningful
branch boundaries and repeated requests, without assuming idempotency.

### F. Clarification Backlog and Authority Register

Questions uncovered during the audit MUST be grouped by shared rule and prioritized:
security/ownership and sensitive disclosure; data loss; money/inventory/voucher consumption;
state/repeat behavior; field semantics; conventions with lesser impact. Each entry records ID,
affected traces, current evidence, available authority, precise question/options/impact, status,
answer source/date and superseded entries. Link duplicates rather than asking per endpoint.

Current repository limitation: the audit spec exists, but the earlier domain specifications
are unavailable on disk at refinement time; no broken links or silent restoration are added. The following
user-confirmed session decisions MUST be retained as authority candidates with this provenance
and checked against any recovered specs, not discarded because code differs:

- Addresses: exactly one default for nonempty address books; first address becomes default;
  deleting the default selects newest remaining; direct unsetting prohibited; null/omitted
  update flag preserves; recipient phone ten digits starting 0; existing name/address rules retained.
- Auth: logout invalidates only the presented token; password change invalidates all prior
  account tokens including caller and requires login again. Google requires verified email;
  existing links use provider/sub; matching email alone cannot link; local authentication and
  explicit action required for linking; stale app cookies must not block Google login.
- Profile: the owner's clarification on 2026-10-24 supersedes the earlier null-handling
  decision: omitted or explicit-null update fields preserve existing values, including
  username, email, optional details, and the avatar reference. Null does not remove an avatar.
  Non-null values still undergo applicable format, uniqueness, and ownership checks.
  Exposed profiles remain authenticated-only.
- HTTP contracts approved on 2026-10-24: address creation returns 201 with its Location;
  deleting a cart item returns 204 without a cart response. Address isDefault omitted/null
  on update preserves the existing flag; other default-address policies are unchanged by
  this clarification.

Initial backlog seeds are review questions, not newly confirmed defects: locate/reconcile
missing spec evidence; determine representation of omitted versus explicit-null requests;
verify Google filter ordering with stale cookies and token invalidation against recorded
intent; inspect review image null/empty and cart false-selection behavior; establish voucher/
stock/rounding/repeated-request policies where no authority exists. Existing confirmed answers
must not be asked again merely because source inspection has not caught up.

The audit scope itself has no blocking clarification. Later business questions may remain
unanswered if visibly recorded; completing review does not require inventing their answers.

### G. Coverage Record

Each domain, method/path group, shared component and required cross-domain trace MUST record
status, reviewed files/methods, related requirements/findings/tests, uncovered cases,
execution status, exclusions/limitations, and next action.

Statuses: unreviewed; partially reviewed (specific missing evidence listed); reviewed (defined
review procedure completed, possibly with findings/unresolved intent). “Reviewed” does not
mean defect-free, tested at runtime, or implemented correctly.

Initial specify-stage status: all inventory rows and workflow traces are **unreviewed for the
comprehensive audit**. Limited inventory/source sampling is noted below and does not promote
rows to reviewed. At audit completion every entry must have an assessed status; any remaining
partial/unreviewed work must be explicitly accepted as deferred with rationale and impact,
otherwise comprehensive review is incomplete. Missing runtime prerequisites may leave a
verification limitation; they MUST NOT silently remove required source review.

### Audit Definition of Done

The later audit MUST report these dimensions independently, with numerator/denominator or
explicit unavailable counts. No test coverage percentage substitutes for scope reconciliation.

1. **Inventory completeness**: all discovered production components, HTTP operations, internal
   workflow entrypoints, configuration groups, and test classes are mapped or explicitly
   excluded with a reason. New discoveries update the denominator and baseline scope.
2. **Static review completeness**: every included unit is reviewed or explicitly accepted as
   deferred by the owner. Reviewed requires linked source inspection, applicable B–E checks,
   authority/conflict assessment, test-evidence mapping, and findings or a bounded no-finding
   conclusion. Applicable checks not performed mean partially reviewed, not reviewed.
3. **Test evidence coverage**: important success, rejection, boundary, and state branches map
   to exact assertions or explicit gaps. Record inspected assertions separately from execution.
4. **Runtime verification**: FR-013 test selections and their scope rationale, execution results,
   skipped/blocked checks, infrastructure, and limitations are recorded. Failed tests may yield
   findings; audit completion does not require fixing them. Blocked checks remain limitations,
   never passes. Concurrency execution is excluded.
5. **Business requirement completeness**: relevant rules have confirmed authority or linked
   unresolved decisions. Report both counts; audit delivery does not require inventing answers
   or imply all business decisions have been resolved.

Coverage statuses are unreviewed, partially reviewed, reviewed, and deferred. Deferred entries
MUST retain their previous status, missing work, rationale, impact, next action, and acceptance
source/date. Without owner acceptance, outstanding source review prevents a comprehensive
completion claim. Runtime deferrals remain separate from static review status.

Delivery requires reconciled inventory and matrices, findings conforming to C, deduplicated
clarifications with provenance, and a final limitations statement. Report full completion only
when all required work is satisfied; otherwise describe the report as partial or completed
with explicitly accepted deferrals. Record baseline-to-final file changes to demonstrate that
only authorized audit documentation and disposable test outputs changed.

### Explicit Cross-Cutting Review Obligations

- Security traces MUST include filter ordering, JWT validation/expiration and actual revocation
  behavior, cookie attributes, CSRF/CORS, OIDC/account linking, controller versus service
  enforcement, ownership across nested IDs, failure branches, and protected-information leakage.
  Review existing behavior against authority without introducing new security policies.
- Persistence traces MUST inspect propagation, proxies/self-invocation, dirty checking/entity
  lifecycle, read-only writes, constraints, isolation anomalies, existing optimistic/pessimistic
  mechanisms, lock order/deadlocks, lost updates, write skew, and check-then-write races where
  applicable. Assess invariant preservation, not merely annotation presence. Recommendations
  must respect the constitution's current pessimistic strategy; no redesign is mandated.
- Repeated requests and inventory/voucher/payment transitions MUST distinguish database
  idempotency from external effects, including S3 and after-commit failures. Unsupported
  guarantees are gaps or unresolved intent, not assumed requirements.

### Key Entities (Audit Records)

- **Audit baseline/inventory**: Repository snapshot, scope and review units.
- **Authority record**: Rule/confirmation provenance and supersession/conflict state.
- **Trace and matrices**: Field semantics, workflow/state/effect and test evidence.
- **Finding**: Reproducible classification/impact/authority/action record.
- **Clarification entry**: Prioritized unresolved decision with provenance.
- **Coverage/execution record**: Reviewed scope, evidence, deferred work and actual checks.

These are documentation concepts, not new production entities or database tables.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-008**: Final reporting includes all five completion dimensions, explicit denominators,
  accepted deferral records, and no conflation of reviewed, tested, or requirement-complete.

- **SC-001**: Every discovered domain, endpoint operation/group and required workflow has a
  coverage entry; each entry exposes status and limitations.
- **SC-002**: Every required cross-domain workflow has an end-to-end trace or explicit,
  justified deferred portion; unaccepted unreviewed work prevents comprehensive completion.
- **SC-003**: Every relevant field case is evidence-backed or explicitly unresolved;
  no universal null/PUT policy fills missing decisions.
- **SC-004**: Every actionable finding includes all C fields and reproducible source/trigger
  evidence; classifications and practical severity can be independently checked.
- **SC-005**: Every confirmed decision affecting scope is linked to authority or visibly
  marked unavailable/conflicting; no confirmed rule is silently overwritten.
- **SC-006**: Every test claim identifies actual assertions and execution state; no unexecuted
  test is reported passed and no coverage percentage substitutes for behavior evidence.
- **SC-007**: Final documentation identifies all limitations/deferred areas and scope checks
  confirm no protected application/configuration/test/operational-data changes by the audit.

## Assumptions

- The requested deliverables now are this specification and normal requirements checklist,
  not a completed audit, report, implementation plan or task list.
- Constitution v1.1.0 is current authority; file/spec availability must be rechecked at audit baseline.
- Existing demo limitations are respected: simulated payment is not a gateway, payment SUCCESS
  is not delivery, shipment data is not real-time tracking, admin stubs are incomplete.
- Actual deployed values and operational correctness cannot be inferred from env placeholders.
- No new business policy, framework, abstract component, or production API is introduced.

## Exclusions and Constitution Compliance

No production/test/migration/dependency/deployment edits; no operational-data mutation or storage deletion,
dev/prod execution, external provider calls, push/deployment, concurrency tests or automatic
fixes. Existing tests may create/clean fixture data only in disposable test infrastructure.
No frontend, data-collector or external-directory expansion. No refresh tokens,
payment gateway, additional providers, real-time tracking, BFF or admin implementation.

This specification applies constitution architecture, validation, security, persistence,
testing and retrospective governance without treating existing violations as authorization
to refactor. Optional improvements remain optional. Later findings may recommend a separately
scoped follow-up; this step generates no plan/tasks and rewrites no existing feature specs.

## Specify-Stage Evidence and Limitations

Limited inspection established current package names and controller method/path inventory,
not workflow correctness. Representative anchors:

- [Constitution](../../.specify/memory/constitution.md), [pom.xml](../../pom.xml):
  constitution v1.1.0; Surefire and Failsafe includes for RepositoryIT/ServiceIT/ControllerIT/FlowIT.
- [SecurityConfig](../../src/main/java/com/example/demo/config/SecurityConfig.java) and
  [application.properties](../../src/main/resources/application.properties): audit auth/profile/config boundaries.
- [ReviewRequest](../../src/main/java/com/example/demo/engagement/dto/request/ReviewRequest.java):
  nullable imageIds is a field-semantics review candidate, not a newly decided policy.
- [PaymentServiceImpl.processPaymentForOrder](../../src/main/java/com/example/demo/payment/service/PaymentServiceImpl.java):
  observed simulated-success branch, not evidence of a live gateway.
- [ImageUploadServiceImpl](../../src/main/java/com/example/demo/media/service/ImageUploadServiceImpl.java),
  [S3StorageServiceImpl](../../src/main/java/com/example/demo/storage/service/S3StorageServiceImpl.java):
  DB/storage boundary and expiration/after-commit analysis are required, not completed here.
- [Dockerfile](../../Dockerfile), [compose.prod.yml](../../compose.prod.yml): deployment/build
  artifacts included in later audit. No image was built or deployment validated.
- [UserServiceIT](../../src/test/java/com/example/demo/user/service/UserServiceIT.java),
  [UserFlowIT](../../src/test/java/com/example/demo/e2e/UserFlowIT.java): existing test-layer
  inventory anchors, not claims their assertions or full workflows were audited this step.

The active spec template was resolved successfully. No extension hooks exist because
.specify/extensions.yml is absent. No application tests ran. This document defines audit
completion conditions; it does not assert that the comprehensive audit is complete.
