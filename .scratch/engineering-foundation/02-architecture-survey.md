# 02 · Architecture survey (Phase 1, read-only)

Scope: `src/main` and `src/test` on branch `feat/accounts-and-auth` (clean at start), measured against `docs/standards/architecture.md` and the ADRs, and on its own merits (codebase-design vocabulary: module, interface, depth, seam, leverage, locality). Findings and candidate options only. Nothing was changed. `./mvnw` was not run; the `target/` reports are partial and were not trusted for timings.

## 1. What exists today

Only **5 of the 17 modules in the standard are implemented**: `shared`, `platform`, `user`, `media`, `notification`. 254 main classes (user 114, platform 48, media 42, notification 22, shared ~25) and 111 test files. Anything the standard says about `catalog`, `order`, `cart`, `payment`, `storefront` etc. is untested design, not evidence. Every conclusion below is about those 5 modules.

### Module dependency summary (actual imports, `src/main`)

| From | To (what is used) | Allowed by table? |
|---|---|---|
| `user` | `platform` (`AccessTokenApi`, `IssuedAccessToken`, `RateLimitApi`, `ApiSecurity`; 7 imports), `shared.*` | yes (ADR-0025). The table also lists `media` for `user`: **no code edge exists yet** (avatar not built) |
| `media` | `platform` (`RateLimitApi`, 1 import), `shared.*` | yes (ADR-0033) |
| `notification` | `user` root package: 3 events (`UserRegisteredEvent`, `EmailVerificationRequestedEvent`, `PasswordResetRequestedEvent`) | yes ("events only") |
| `platform` | `shared.*` only | yes |
| `shared` | nothing | yes |

Graph: `notification → user → platform → shared`, `media → platform`. Acyclic, no entity or repository crosses a module (verified: zero `internal` imports across modules in `src/main`; `ModularityTest` and ArchUnit rules 8–11 would catch it anyway). Cross-module synchronous APIs: `UserApi`, `AddressApi` (`user`), `MediaApi` (`media`), `RateLimitApi`, `AccessTokenApi` (`platform`). **`UserApi`, `AddressApi` and `MediaApi` have no consumer anywhere in `src/main`**; they are built ahead of `order`, `shop` etc. Events: 5 declared, 3 consumed (all in `notification`); `UserSuspendedEvent` and `UserReinstatedEvent` are published with no listener.

## 2. Summary table

| ID | Sev | Topic | Rec |
|---|---|---|---|
| A-01 | high | Rule enforcement is partly suffix/package heuristics; helper classes in `service` escape most rules | enforce-by-test |
| A-02 | high | Standard describes 17 modules; only 5 exist, so graph rules are unproven | keep (flag as unvalidated) |
| A-03 | med | Module-specific IDs (`AddressId`, `SessionId`) live in `shared`, against "no business logic" | decide: keep or move |
| A-04 | med | `user` is one module of 114 classes holding 6+ concerns; the 4 "orchestrator + transactional writer" service pairs are an undocumented pattern | keep module; document pattern; consider split later |
| A-05 | med | `internal.service` is a dumping ground for value types, views, helpers (no sub-structure, no rule) | deepen/organise |
| A-06 | med | Mapping approach inconsistent: MapStruct for Address only; others use static `of(...)` factories | decide one rule |
| A-07 | med | Event contract lacks enforcement (naming, immutability, records, root package); suspend/reinstate events have no consumer | enforce-by-test |
| A-08 | med | IT-heavy test pyramid (311 IT vs 162 unit tests); 35 test files hit the DB with raw SQL against internal schema | keep + tidy seams |
| A-09 | med | No module-level isolation tests (`@ApplicationModuleTest`) beyond one; no test that Modulith named-interface/`@NamedInterface` or API-surface stays minimal | enforce-by-test |
| A-10 | low | `UuidV7` is a package-private util in `user.service`; ID generation is not a shared seam | decide before 2nd module needs it |
| A-11 | low | Schema name `identity` ≠ module name `user` (ADR-0005 says one schema per module) | decide: rename or amend ADR |
| A-12 | low | Public `*Api` ahead of consumers; speculative surface | keep, review at first consumer |
| A-13 | low | Several `@Service` classes are `public` with only package-internal callers; Modulith already hides them but visibility is looser than needed | minor |
| A-14 | low | `@Transactional(REQUIRES_NEW)` in `LoginAttemptService`, `ConfirmImageService` with external IO under a permit: correct but the placement rules exist only as prose | keep + enforce |
| A-15 | low | `Thread.sleep` and context-variant sprawl in tests | keep, watch |

## 3. Findings

### A-01 · Enforcement relies on name suffixes and misses classes in layer packages (high)
**Evidence.** `src/test/.../architecture/ArchitectureRulesTest.java` defines SERVICES/CONTROLLERS/MAPPERS/DTOS/REPOSITORIES by `simpleNameEndingWith(...)`. Rules 3, 6, 7, 16 therefore apply only to classes with those suffixes. `user/internal/service/` contains `AuthRateLimit`, `IssuedTokens`, `RefreshTokens`, `ResetTokens`, `VerificationCodes`, `GoogleIdTokenRules`, `AdminUserView`, `SessionView`, `AddressDetails`, `UuidV7`, … none matches a suffix, so e.g. rule 16 (`ResponseEntity`) or rule 3 (no controller dependency) would not see them. The package-based `layeredArchitecture` rule does cover them, which is why this is not worse. Rule 7 "DTOs must not depend on entities" only checks `*Request`/`*Response`; `AdminUserView` (a service-layer DTO) is unchecked. No rule enforces: event naming/record/immutability, `*Api` only in root package, `*Api` not exposing `internal` types, `@Scheduled` only in certain places, `@Transactional` only in `service` (rule 13/14 only forbid it in web), listeners using `@ApplicationModuleListener`, no new `public` class in a module root other than Api/Event/ErrorCode.
**Impact.** The documented "(auto: ArchUnit)" tags overstate coverage; as `catalog`/`order` arrive, drift is invisible. Mid severity per rule, high as a pattern because the standard says rules are auto-enforced.
**Recommendation: enforce-by-test.** Prefer package-based predicates for layer identity (they already work) and add four cheap rules: (1) classes in module root are only `*Api`, `*Event`, `*ErrorCode`, records used by them, `package-info`; (2) `*Event` are records; (3) `@Transactional` only in `..internal.service..` / `..internal.repository..` (and `platform`); (4) `@ApplicationModuleListener` only in `..internal.service..`. No new abstraction.

### A-02 · The standard's graph is mostly hypothetical (high)
**Evidence.** `architecture.md` Modules table lists 17 modules and a specific edge set (e.g. `order` → 8 modules, `storefront` events from 6 modules). In `src/main` only `shared/platform/user/media/notification` exist. Note the table claims `user → media` (avatar) and `notification` events "from `user`, `shop`, `order`, `payment`"; only the `user` edges are real.
**Impact.** The edge list, "demo uses any `*Api`", `storefront` "events only" and the choice to put checkout orchestration in `order` calling `payment` synchronously have never met code. ADR-0022 re-checked the table once on paper. Risk of the table encoding decisions that later need a superseding ADR each time.
**Recommendation: keep**, but in the Phase 2 decisions treat the unbuilt-module rows as provisional; do not add enforcement for edges that don't exist yet. Modulith already fails on undeclared edges only when `allowedDependencies` is declared — it is **not** declared in any `package-info.java`: all five modules use bare `@ApplicationModule(id, displayName)`. So the dependency table is enforced by *nothing* except human review plus acyclicity. This is the strongest concrete gap (see A-09).

### A-03 · Business IDs in the kernel (med)
**Evidence.** `shared/id/AddressId.java` ("Checkout holds it to copy the Address onto Orders"), `SessionId.java`, `UserId.java`. `CurrentUser.sessionId()` returns `SessionId`; `user/AddressApi` takes `AddressId`.
**Impact.** `shared` says "No business logic", and ids have none, so this is defensible: other modules need the type without depending on `user`. But every new entity id referenced across modules (ProductId, ShopId, OrderId…) will land in `shared`, and `shared` becomes a registry. Alternative: the owning module's root package exports its own id type (legal under Modulith).
**Recommendation: decide.** Candidate options: (a) keep all typed IDs in `shared.id` (simple, one place, current practice); (b) only IDs that appear in `CurrentUser` or in two or more modules' public APIs go to `shared`, the rest in the owner's root package. Not a defect today.

### A-04 · `user` module breadth and the orchestrator/writer service pairs (med)
**Evidence.** `user` = 114 classes: accounts, sessions/refresh tokens, Google sign-in, email verification, password reset, addresses, admin user management, bootstrap admin, lockout. Pairs: `AuthService`(no tx, hashing) + `AccountService`/`SessionService`(tx); `PasswordResetService` + `PasswordResetTokenService`; `GoogleSignInService` + `GoogleAccountService`; `EmailVerificationService` + `VerificationCodeService`; `PasswordService`. Javadoc on each explains why ("hashing must not hold a connection", "failed attempt must be kept"). Naming is inconsistent (`PasswordResetTokenService`, `VerificationCodeService`, `AccountService`, `GoogleAccountService` vs `*Service` orchestrators).
**Impact.** Good locality inside each pair and correct transaction placement (slow work outside, DB writes in short transactions; complies with `transactions.md` intent). But the split is forced by Spring proxy self-invocation, and the rule "orchestrator is not `@Transactional`, writer is" lives only in Javadoc. Module breadth is the Modulith question: auth+accounts+addresses+admin could be 2 modules, but no cross-cutting pain exists yet (no cycles, addresses already behind `AddressApi`). Splitting now has high cost, little evidence.
**Recommendation: keep**; document the pairing pattern once in `transactions.md` (it is a seam: orchestrator = interface with external work, writer = transactional unit) and give writers a consistent name. Revisit a split only if `admin user management` or `addresses` grow another module's dependencies.

### A-05 · `internal.service` as dumping ground (med)
**Evidence.** 40+ files in `user/internal/service`: value records (`IssuedTokens`, `SessionView`, `AdminUserView`, `AdminUserDetailView`, `AddressDetails`), helpers (`RefreshTokens`, `ResetTokens`, `VerificationCodes`, `GoogleClientIds`, `GoogleIdTokenRules`, `UuidV7`, `AdminEmails`), settings (`media` has `PendingImageSettings`, `UploadSlotSettings`). `AddressView` sits in `internal/mapper`, `AddressDetails` in `service`: views are in two different packages. The layer table has no home for "views/results" so they default to `service`.
**Impact.** Low depth-per-file, poor locality: you cannot see the 10 use cases among 40 files. Not a coupling problem.
**Recommendation: deepen/organise.** Either allow feature sub-packages inside `service` (e.g. `service.session`, `service.google`) which the package-based layered rule already tolerates (`..internal.service..`), or accept flat. Do not add a new layer.

### A-06 · Inconsistent view-to-DTO mapping (med)
**Evidence.** MapStruct used only in `user/internal/mapper/AddressMapper.java` (plus toolchain sample tests `ToolchainSampleMapper`, `MapStructToolchainTest`). Admin and session responses use static factories (`AdminUserResponse::of` in `AdminUserController.java`). `MarketplaceMapperConfig` fails on unmapped fields, but only for MapStruct.
**Impact.** Two idioms; `mapper` layer (a first-class layer in the table with its own rules 6) has one real member. Static `of(...)` factories are shallow but trivially testable.
**Recommendation: decide one default** (e.g. MapStruct for entity→DTO in the same module, or factories where the mapping is 1:1 and trivial). Remove `ToolchainSample*` test scaffolding once a real mapper is covered (check `testing.md` before touching).

### A-07 · Event contract is review-only; events with no listeners (med)
**Evidence.** Declared in `user` root: `UserRegisteredEvent`, `EmailVerificationRequestedEvent`, `PasswordResetRequestedEvent`, `UserSuspendedEvent`, `UserReinstatedEvent`. Listeners: three in `notification/internal/service` using `@ApplicationModuleListener` (`VerificationEmailService`, `PasswordResetEmailService`, `RecipientDirectoryService`). `notification` holds its own `Recipient` projection, filled from `UserRegisteredEvent`. Suspend/reinstate events (published in `AdminUserService`) have no consumer, nor does the `Recipient` projection react to them. Secrets (verification code, reset link token) travel in event payloads (ADR-0026, accepted).
**Impact.** The pub/sub seam is sound, small and well-tested (`*EmailServiceIT`, `RecipientDirectoryModuleIT`). Events without consumers are cheap now but are speculative surface. Idempotency "(review)" is not testable by rule; the ITs for duplicates exist for password reset (`PasswordResetEmailServiceIT`).
**Recommendation: enforce-by-test** for structural points (A-01 item 2), keep events; confirm at the first consumer that suspend/reinstate payloads are enough.

### A-08 · Test architecture: IT-heavy but coherent; raw-SQL seams (med)
**Evidence.** 162 `@Test`/`@ParameterizedTest` methods in `*Test`, 311 in `*IT` (54 IT classes, 53 with `@IntegrationTest`). Single shared Postgres/Minio test containers via `testsupport/TestInfrastructure`, `PostgresTestcontainer`, `MinioTestcontainer`. Good seams: `TestClock`, `RecordingMailSender`, `GoogleKeysTestServer`, `QueryCounter`, `TestJwt`. `TestNamingConventionTest` enforces suffix ↔ Surefire/Failsafe and "no Spring context in `*Test`". 35 test files use `JdbcTemplate`/`JdbcClient` and raw SQL against `identity.*` / `media.*` (`testsupport/IdentityDb.java`, many ITs) to age rows or assert state. Several ITs import `internal` classes of main (`media.internal.integration.ImageStorage`, `ProcessingPermits`, `platform.internal.security.JwtKeyRing`, etc.) — acceptable for a single-module Maven project but it ties tests to internals. Mockito appears in one test (`PendingImageCleanupServiceTest`). 41 `await` calls and 1 `Thread.sleep` (`Bucket4jRateLimiterTest.java:67`). Distinct Spring contexts: default plus 7 `@TestPropertySource` variants plus a `ProbeController` import: each adds an application-context start, i.e. IT wall time.
**Impact.** For a DB- and concurrency-centric domain (races, row locks, conditional updates, ADR-0008/0029) real-DB ITs are the right default; the clock/mail/Google seams are good and cheap. Cost: ITs dominate runtime and any schema rename (ADR-0035 pluralisation already broke test SQL — see error log) hits many files. Unit coverage of services is thin by design (services are tested through HTTP).
**Recommendation: keep**; reduce SQL duplication by routing test setup through `IdentityDb`-style helpers (extend, don't add a framework); keep context variants few. Ask the retrospective note whether context count affects `verify` time (not measured here).

### A-09 · Modulith verification exists but is weak (med→high)
**Evidence.** `ModularityTest` calls `ApplicationModules.of(MarketplaceApplication.class).verify()` (unit test, no Spring context, fast). No `package-info.java` declares `allowedDependencies` (all five are bare `@ApplicationModule(id, displayName)`); `shared` is `Type.OPEN`. Result: verify() proves acyclicity, no internal-package access across modules, and nothing else; **it does not check the "MUST depend only on" column of the module table**. The only `@ApplicationModuleTest`-style slice test is `RecipientDirectoryModuleIT`. No `Documenter` / generated module canvas.
**Impact.** A new import such as `user → notification` or `media → user` would pass the build if not cyclic, contradicting `architecture.md` ("Adding a dependency edge MUST be recorded in a new ADR… (review)"). Combined with A-02 this is where the standard's headline rule has no automation.
**Recommendation: enforce-by-test / config.** Candidate: declare `allowedDependencies = {"shared", "platform"}` etc. on each `@ApplicationModule` (Modulith verifies it); one line per module, no new abstraction, and it turns ADR-0022/0025/0033 into compile-time checks. Consider `@ApplicationModuleTest` slices for `user` and `media` only if full-context ITs prove too slow.

### A-10 · UUIDv7 generation not a shared seam (low)
**Evidence.** `user/internal/service/UuidV7.java` is package-private and used by `PasswordResetTokenService`. IDs elsewhere are set by the entity/DB; no `ID`-generation helper in `shared.id`. ADR-0005 mandates UUIDv7.
**Impact.** The first `media`/`notification` need will copy it (duplication) or force a `shared` addition.
**Recommendation: decide** at the second use; do not extract preemptively.

### A-11 · Schema `identity` vs module `user` (low)
**Evidence.** `@Table(schema = "identity", …)` in all `user` entities and `db/migration/user/` migration folder; ADR-0005: "One schema per module". `media`, `notification`, `platform` match their module names.
**Impact.** Small cognitive cost; the `user` module's schema is the only name mismatch. Easy to miss in cross-module review and in CONTEXT language.
**Recommendation: decide** — amend ADR-0005 text (schema = module's data name) or rename; renaming is costly (migrations, 35 test files), so amending is the cheaper candidate.

### A-12 · Speculative public APIs (low)
**Evidence.** `UserApi.isEmailVerified`, `AddressApi.find`, `MediaApi` (see `ImageUsabilityService`) have implementations and ITs but no production caller. `AddressCopy` exists for checkout.
**Impact.** Small, tested, aligned with ADR direction; will be validated by `order`/`shop`. Risk is only shape drift.
**Recommendation: keep.**

### A-13 · Visibility looser than needed (low)
**Evidence.** Most services are `public class` in `internal.service` (e.g. `SessionService`, `AccountService`); package-private is used for helpers (`UuidV7`). Modulith plus ArchUnit already protect cross-module access; within a module `web` calls `service`, so `public` is needed across packages.
**Impact.** None in practice. **Recommendation: keep.**

### A-14 · Transaction and external-call placement (low, positive finding)
**Evidence.** `AuthService`/`PasswordService`/`GoogleSignInService`/`PasswordResetService` are deliberately non-transactional (hashing, token verification, rate limits outside tx), writers are short `@Transactional`. `LoginAttemptService` uses `REQUIRES_NEW` (the failure must survive the caller's rollback). `ConfirmImageService` holds no DB transaction around S3/libvips work (permit-limited; error 0044 fixed); DB work is in `ImageRecords`, S3 only in `integration` (`S3ImageStorage`, `VipsImageProcessor`). Mail is sent only from event listeners (after commit) through `MailSender`. ArchUnit rules 17/18 confirm repositories-only DB APIs and integration-only SDKs.
**Impact.** Good. Risk is that the pattern lives in Javadoc. **Recommendation: keep; enforce-by-test** per A-01 item 3 (where `@Transactional` may appear) and add a rule that classes in `..internal.integration..` carry no `@Transactional`.

### A-15 · Test timing/flakiness hot-spots (low)
**Evidence.** `await` is used in 41 places (events are async after commit) and `Thread.sleep(50)` once. Concurrency ITs (`SuspensionRaceIT`, `ConfirmRaceIT`, `GoogleTakeoverRaceIT`) exist. The partial reports in `target/` suggest some ITs take 17–19 s (`PasswordResetIT`, `PasswordResetSuspendedIT`), but those files are stale and not authoritative.
**Recommendation: keep**; measure with a full `verify` in Phase 2 if run time matters. Not a structural problem.

## 4. Package organisation across modules

Consistent: every module uses `internal/{config,entity,integration,repository,service,web.*}` and a root package of `*Api`, `*Event`, `*ErrorCode`, `package-info`. Minor inconsistencies: `AddressView` in `mapper` vs `AddressDetails` in `service` (A-05); `notification` has no `web`, `mapper` — fine (empty layers are optional); `platform` has non-standard sub-packages (`ratelimit`, `json`, `paging`, `error`, `openapi`, `security`) beside the standard ones; `platform.internal.error.ProblemResponseWriter` and `security.ProblemSecurityHandlers` form a small, deliberate duplication of error rendering for filters vs advice. `web.buyer` hosts auth, sessions and addresses of the signed-in user, while admin lives in `web.admin` — matches "one package per audience".

## 5. Duplicated patterns across modules

- Orchestrator + writer service pairs (A-04): the same shape four times in `user`; `media` uses `ConfirmImageService` + `ImageRecords`. Same idea, different naming. Worth one doc line, not an abstraction.
- Rate-limit calls: `AuthRateLimit` (enum of config names) in `user`, plain strings in `UploadSlotService`; `RateLimitApi.check(String, String)` takes stringly-typed limit names (an `IllegalArgumentException` at runtime for typos). Low.
- Cleanup jobs: `SessionCleanupService` and `PendingImageCleanupService` are the only `@Scheduled`; both batch + ShedLock; similar but only two instances, do not abstract.
- `RecordingMailSender` etc. in testsupport are shared; no duplicates found.

## 6. Top 10 (by value for the Phase 2 discussion)

1. **A-09** Modulith verification does not check the dependency table: add `allowedDependencies` per module (small, high leverage).
2. **A-01** ArchUnit identifies layers by suffix; add package-based and API/event/transaction-placement rules.
3. **A-02** Only 5 of 17 modules exist; treat the rest of the module table as provisional.
4. **A-07** Event contract enforcement (record, naming, public root only, listener placement); unused suspend/reinstate events.
5. **A-04** Document the orchestrator/writer service-pair pattern as the transaction seam; unify naming; no `user` split yet.
6. **A-05** `internal.service` is flat and mixed (values, helpers, use cases); decide on feature sub-packages.
7. **A-06** One mapping idiom (MapStruct vs static factories).
8. **A-03** Where typed IDs live (`shared` registry vs owner's root package).
9. **A-08** Keep IT-first strategy; reduce raw-SQL coupling to schema names (helpers), keep context variants few.
10. **A-11** `identity` schema vs `user` module name (amend ADR-0005 or rename).

## 7. Genuine structural issues vs one-off slips

- **Structural:** A-01, A-02, A-09 (enforcement does not match what the standard claims), A-05/A-06 (conventions with no rule yet), A-03 (will scale badly).
- **One-off / cosmetic:** A-10, A-11, A-12, A-13, A-15, naming of `PasswordResetTokenService`/`VerificationCodeService`, `AddressView` location.
- **No defects found** in module boundaries: no cycles, no entity/repository leaks, no cross-module `internal` access, no `SecurityContextHolder` outside `platform`, no `@Transactional` in controllers.

## 8. Open questions for Phase 2

- Is `allowedDependencies` acceptable alongside the table in `architecture.md`, or should the table remain the single source with the test generated from it?
- Should unbuilt modules stay in the standard now, or move to a "planned" section?
- Does the retrospective show recurring errors in the `user` service pairs or test SQL that justify A-04/A-08 changes?
