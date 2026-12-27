# 01 · Standards audit (Phase 1, read-only, findings only)

Scope: `CLAUDE.md`, `docs/standards/*` (12 files), `docs/adr/` (35 ADRs), `docs/agents/*`, `CONTEXT.md`. Cross-checked against `pom.xml`, `.github/workflows/*`, `lefthook.yml`, `commitlint.config.mjs`, `application.yml`, `src/test/.../architecture/*`. No file was edited. No decisions are proposed; recommendations are one-word dispositions for Phase 2.

Line refs `file:N` are the file's own line numbers. Observed repo state: 5 of 17 modules exist in `src/main` (`shared`, `platform`, `user`, `media`, `notification`); no `Dockerfile`; no deploy workflow.

## Summary table

| ID | Sev | Category | One-line finding | Rec. |
|---|---|---|---|---|
| S-01 | high | Contradiction / stale | CLAUDE.md says no automated check is configured; most are (pom, CI, lefthook, ArchUnit) | revise |
| S-02 | high | Tag accuracy | Many `(auto)` tags have no check at all (`.scratch` specs, error-code convention test, kebab-case, etc.) | revise |
| S-03 | high | Tag accuracy | `(config)` tags with no config found (virtual threads, null serialisation covered, Caddy, headers, request size) | enforce-by-tool / revise |
| S-04 | high | Blocking open decision | open-decisions 5/9 block rate limits and seller registration, while `security.md` already lists those | consolidate |
| S-05 | high | Contradiction | `open-decisions.md` is ADR/standards-inconsistent: numbering has gaps (1-3, 6, 11 deleted), ADR-0015/0022 cite "open decision 6" that no longer exists | revise |
| S-06 | high | Over-engineering / inflation | Standards describe an 17-module system, CI/CD, deploy, SonarQube, PIT, ECR that do not exist yet; treated as MUST | revise |
| S-07 | med | Contradiction | "never edit a merged migration" vs ADR-0035 edited CREATE migrations in place | revise |
| S-08 | med | Contradiction | Architecture rule 19 text vs ArchUnit rule name `onlyPlatformReadsTheSecurityContext`; `CurrentUser` impl in `platform` | revise |
| S-09 | med | Stale | `security.md:52` uses `identity.user_role`; ADR-0035 made tables plural | revise |
| S-10 | med | Redundancy | Layering rules/dependency rules repeated in architecture.md, ADR-0012, ADR-0001, testing.md ("the 20 rules"), code-quality (DI), transactions (rules 13,14) | consolidate |
| S-11 | med | Ambiguous | "SHOULD" has no defined enforcement beyond PR template section; "MAY", "heavy read endpoint", "hot spot", "designated" are undefined | revise |
| S-12 | med | Omission | No logging/observability standard beyond one line; no error handling for external calls (timeouts/retries); no migration-testing rule | add |
| S-13 | med | Omission | No dependency/version-pinning policy, no Java/Spring upgrade policy | add (or drop) |
| S-14 | med | Redundancy | ADR 0019/0020/0024/0034/0035 each change one word/row of a standard; ADR overhead exceeds value | consolidate |
| S-15 | med | Over-engineering | ADR required for every new module edge (7 ADRs, 0022/0025/0033 are one-line edges) | revise |
| S-16 | med | Over-engineering | Triple coverage gate (JaCoCo 80/70 + Sonar 80% + PIT nightly) for a solo project | revise |
| S-17 | med | Contradiction | `testing.md` module-integration "other modules' `*Api` mocked" vs ADR-0033/0025 platform deps and `@ApplicationModuleTest` | revise |
| S-18 | med | Ambiguous | Idempotency store ownership: `platform` (architecture) vs `review` (ADR-0022) vs endpoints list (concurrency) | revise |
| S-19 | med | Unmaintained | Error-log rule in CLAUDE.md is process, not standard; all reviews "must log" - heavy, partly overlaps ADR-0027 | revise |
| S-20 | low | Redundancy | `docs/agents/domain.md` generic template; refers to skills (`/grill-with-docs`) not in repo; `triage-labels.md` identity map | remove / consolidate |
| S-21 | low | Ambiguous | `api.md` pagination: both offset and keyset, hard to test "backstop `IllegalArgumentException`" | revise |
| S-22 | low | Contradiction | `api.md:43` says "14 in all" but table lists 14 incl. `NOT_FOUND`; sums right, but count is fragile | remove count |
| S-23 | low | Ambiguity | Specs required sections numbered 1-9 yet `ticket-review`/`.scratch` use `issues/` dir layout (agents doc) | consolidate |
| S-24 | low | Outdated | Delivery "eight checks required" while `pr.yml` carries "vacuous until skeleton PR 3" notes | revise |
| S-25 | low | Omission | No rule for docs (`docs/` legacy vs standard boundary lives only in CLAUDE.md) | retain / move |

## Top 10 most important

1. **S-01** CLAUDE.md "None of the automated checks are configured yet … treat as review" is false today. It tells agents to ignore ArchUnit, Spotless, Error Prone/NullAway, JaCoCo, commitlint, gitleaks, OpenAPI drift, which all exist.
2. **S-02** `(auto)` is used for rules whose check does not exist, so readers cannot tell enforced from aspirational.
3. **S-03** `(config)` rules with no matching config (virtual threads, Caddy limits, security headers, request size).
4. **S-06** The standards pre-date the code. They specify infrastructure (deploy, ECR, SSM, Caddy, Sonar, PIT) that is not built, and treat it as mandatory.
5. **S-04/S-05** `open-decisions.md` is stale and its blocking list is inconsistent with the standards it points to.
6. **S-07** Migration immutability rule has an undocumented exception (ADR-0035 edited migrations).
7. **S-10** The same rules are stated in 3-5 places, so drift is already visible (rule numbering, "20 rules").
8. **S-11** "SHOULD"/"MAY" and several MUSTs are untestable as written.
9. **S-12** Real gaps: logging/PII masking tooling, outbound-call resilience (timeouts), migration testing.
10. **S-14/S-15** ADR process is heavier than the decisions it records (word-level amendments, one-edge ADRs).

## Findings in detail

### Contradictions between documents

- **S-01 (high)** `CLAUDE.md` "Where conventions come from": *"None of the automated checks are configured yet … treat it as (review)."* Evidence of configuration: `pom.xml` (Error Prone + NullAway at ERROR, `-Xlint:all -Werror`, Spotless, SpotBugs, JaCoCo gates 0.80/0.70, PIT profile, Failsafe `*IT`), `.github/workflows/pr.yml` (8 jobs), `lefthook.yml`, `commitlint.config.mjs`, `ArchitectureRulesTest` (rules 01-20 + naming), `ModularityTest`, `TestNamingConventionTest`, `OpenApiDriftIT`. Rec: **revise**.
- **S-07 (med)** `persistence.md:16` "A migration is never edited after it is merged" vs `ADR-0035` ("renamed by editing their CREATE migrations in place … none merged or deployed"). Branches `feat/accounts-and-auth` were merged locally; "merged" is undefined (main? any branch?). Rec: **revise** (define "applied/released").
- **S-08 (med)** `architecture.md:93` rule 19 "Business components MUST NOT access `SecurityContextHolder`. Use `CurrentUser`" vs `architecture.md:62`/`security.md:62` which say "implemented in a security adapter" in `platform`; test is `rule19_onlyPlatformReadsTheSecurityContext` (stricter: any non-platform class). Rec: **revise** (state the real rule).
- **S-09 (med)** `security.md:52` `identity.user_role` is singular; ADR-0035 plural rule (`user_roles`). Also `security.md:51` `shop_members(...)` vs plural policy is fine, but `shops.owner_id` fine. Rec: **revise**.
- **S-17 (med)** `testing.md:8` module integration mocks other modules' `*Api`, but `user`/`media` depend on `platform` for rate limits/tokens (ADR-0025, ADR-0033) which are not an `*Api`. Platform is infrastructure, not mockable via `*Api`. Rec: **revise**.
- **S-18 (med)** Idempotency: `architecture.md:19` places the idempotency store in `platform`; `concurrency.md:41` limits it to checkout and payment initiation; `ADR-0022` makes `review` use it too (review creation idempotent). `concurrency.md` doesn't list review. Rec: **revise**.
- **S-05 (high)** `ADR-0019:7` cites "open decision 2" and `ADR-0022:21` cites "open decision 6"; `open-decisions.md` no longer contains items 1-3, 6 or 11 (list runs 4, 5, 7-10, 12). Those references dangle, and the file's own numbering gives no hint that items were resolved. Rec: **revise**.
- **S-22 (low)** `api.md:43` hard-codes "14 in all". Rec: **remove** the count.

### Ambiguous or untestable rules

- **S-11 (med)** Undefined terms: "heavy read endpoint" (`persistence.md:69`, `testing.md:40`), "hot path" (`concurrency.md:65`), "hot spot" (`concurrency.md:7`, `architecture.md:115`), "designated repository components" (`architecture.md:88`), "contended write path" (`testing.md:38`), "merged" (S-07), "mobile" client. `CLAUDE.md` defines SHOULD as "deviation stated in PR", but no rule tags which items are SHOULD besides `testing.md:28,43`. Rec: **revise**.
- **S-21 (low)** `api.md:80` mixes behaviour (400 codes) and implementation detail (`IllegalArgumentException` backstop). Rec: **revise** (keep externally visible behaviour only).
- **S-02b** `security.md:131` "PII … masked" has no definition of masking or which fields (email? phone? address?). Rec: **revise**.
- **S-25 (low)** CLAUDE.md "legacy" scope (`docs/` outside standards/adr/agents) is stated only there. Rec: **retain**, link from standards index.

### Redundant or duplicated rules

- **S-10 (med)** Same rule in multiple places: constructor injection (`architecture.md:86` rule 15, `code-quality.md:41`); no `@Transactional` on controllers (`architecture.md` rules 13-14, `transactions.md:7`); layer structure (`architecture.md` Module structure table, ADR-0012, ADR-0001); Lombok entity policy (`persistence.md:55`, `code-quality.md:26`); OpenAPI drift (`api.md`, `testing.md:72`, `delivery.md:23`, ADR-0020); PR checklist (`git.md:31`, `.github/pull_request_template.md`, CLAUDE.md "Done means"); error-code rules (`api.md`, ADR-0019, ADR-0024). Rec: **consolidate** (single owner, links elsewhere).
- **S-14 (med)** ADR-0019/0024/0034/0035 mostly amend one rule; the standard already says everything. Rec: **consolidate** (ADR only for rejected alternatives).
- **S-20 (low)** `docs/agents/domain.md` is a generic skill template (references `CONTEXT-MAP.md`, `/grill-with-docs`, `/improve-codebase-architecture`); `triage-labels.md` maps names to the same names. Rec: **remove** / merge into one short file.
- **S-23 (low)** `issue-tracker.md` ("one file per ticket, never combined") and `specs.md` (section 8 "Issues") both describe tickets. Rec: **consolidate**.

### Omissions

- **S-12 (med)** No rule for: outbound HTTP timeouts/retries/circuit breaking (MoMo, S3, mail; `transactions.md:14` only says no I/O in transactions); structured logging fields and MDC; log masking implementation; testing of Flyway migrations (CI job 6 exists, standard doesn't require migration tests); N+1 guard tool (`QueryCounter` exists in tests but is not named); time zones/`Clock` usage in production code (only test mention); exception hierarchy naming/base classes; DTO validation of path variables; file/package naming for tests besides suffix.
- **S-13 (med)** No dependency-update/pinning policy (only Dependabot exists; image digest pinning only for MinIO, ADR-0032), no Java/Spring Boot upgrade rule.
- No rule on configuration properties naming/validation (`@ConfigurationProperties`), feature flags, or profiles for tests beyond one line.
- No rule on async/event ordering, retry of failed publications, or dead-letter handling for the Event Publication Registry (`architecture.md:63` only says completed ones are deleted).

### Outdated or superseded decisions still in force

- **S-05** `open-decisions.md` references deleted items; ADR text in 0019/0022 cites them.
- **S-24 (low)** `delivery.md:15` "All eight checks are required for merge" and ADR-0021 step 6 branch protection; `pr.yml` comments say checks 5/6 are vacuous until later skeleton PR. Branch protection (`git.md:7`) cannot be verified from repo. Rec: **revise** (state current actual state).
- ADR-0035 supersedes a rule but ADR-0034/0019 "supersedes nothing" while changing standards; there is no `Status: Superseded` anywhere (all 35 are `Accepted`), so the superseded-by chain is only in prose. Rec: **revise** (add a status convention).
- ADR-0006 says "revokes the token family"; `CONTEXT.md` and `security.md` now use **Session** and avoid "token family". Rec: **revise** terminology.
- ADR-0011 "Changes:" header lists an interview decision that no longer exists in repo. Rec: **retain** (historic).

### Unnecessary or over-engineered constraints

- **S-06 (high)** Standards written ahead of implementation (Caddy, SSM, ECR, OIDC deploy, CloudWatch, Prometheus, release-please, PIT, ShedLock). Rules about unbuilt components are unverifiable. Rec: **revise** (mark status per rule: in force / planned).
- **S-15 (med)** `architecture.md:38` ADR before any module edge; ADR-0022/0025/0033 are one-liners. Rec: **revise** (record edges in the module table with a one-line rationale).
- **S-16 (med)** `testing.md:70-71`, `code-quality.md:18`: JaCoCo 80/70, Sonar 80%, duplication <3%, PIT. Rec: **revise** (choose one coverage gate).
- Both Error Prone/NullAway and SpotBugs + FindSecBugs + Sonar overlap. Rec: **revise**.
- `persistence.md:27` `created_by`/`updated_by` on all aggregate roots despite ADR-0009 "no audit trail". Rec: **revise** (explain or drop).
- `persistence.md:15` plus `V<yyyy_MM_dd_HHmm>` timestamp versions: merge-conflict-free but unusual; fine, **retain**.
- **S-19 (med)** CLAUDE.md error-log rule: every review must log every error. Cost vs value is unquantified; 81 entries already. Rec: **revise**.

### Tags that claim automation that is not configured

Verified present: Spotless, Error Prone/NullAway, SpotBugs, JaCoCo gate, PIT (nightly), ArchUnit rules 01-20, Modulith verify (`ModularityTest`), `*Test`/`*IT` naming (`TestNamingConventionTest`), OpenAPI drift, commitlint, gitleaks (CI+lefthook), `open-in-view`, `ddl-auto`, `batch_size`, `default-property-inclusion: always`, `remoteip`, management section.

Claimed but not found or not verifiable:

| Rule (file:line) | Tag | Observation |
|---|---|---|
| `api.md:40` error-code naming convention test | auto | only `PlatformErrorCodeTest` seen (platform codes), no all-module prefix test |
| `api.md:5` audience prefixes | auto | no test asserting path-prefix per controller package found |
| `persistence.md:69` N+1 guard "auto" | auto | a test per endpoint by convention, nothing enforces existence |
| `security.md:92` gitleaks | auto | CI + lefthook OK; no `.gitleaks.toml` needed |
| `code-quality.md:5-6` pre-commit `spotless:apply`; `.editorconfig` formatted | auto/config | `.editorconfig` is a hint, not a checker for YAML/SQL/MD (Spotless config for them not verified) |
| `security.md:126` actuator separate port | config | `management:` exists; port publish rule depends on a Compose/Docker file that does not exist yet |
| `concurrency.md:64` virtual threads | config | `spring.threads.virtual.enabled` not found in `application.yml` |
| `git.md:7-12` branch protection | config | not visible in repo |
| `git.md:23` squash only; `git.md:24` release-please | config/auto | `release-please.yml` present; settings not verifiable |
| `delivery.md` Dockerfile/Trivy image/ECR/deploy health gate | – | no Dockerfile or deploy workflow |
| `security.md:123,125` TLS, security headers | config | Caddy/headers not in repo |
| `security.md:86` request size | config | not verified |
| `testing.md:17` suffix ArchUnit rule | auto | OK (`TestNamingConventionTest`) |
| `architecture.md:64` naming of events `*Event` | auto/review | ArchUnit names listed for Controller/Repository/Mapper only; Service/Api/Event/Request/Response/Exception suffixes not all asserted |

Rec: **revise** tags to match reality (S-02, S-03), then **enforce-by-tool** where cheap.

### Open decisions that block work

- `open-decisions.md:6` item 4 Seller registration endpoint: blocks `user` seller registration, which several rules already assume (`security.md:50`, ADR-0011).
- Item 5 rate-limit values for review/checkout: blocks `review`/`order` work; security.md lists auth values only.
- Item 7 CORS allowlist: blocks frontend integration/hosting config.
- Item 8 production mail provider: blocks `notification` going live (Mailpit only).
- Item 9 role change vs live tokens: blocks seller registration design (ADR-0006 access token 15 min).
- Item 10 demo seeder profile: blocks `demo` module (ADR-0015).
- Item 12 business rules (voucher scopes, order state machine, review window, recommendation algorithm, shop status): block `promotion`, `order`, `review`, `recommendation`, `shop`; `CONTEXT.md` lines 51, 55 repeat "not yet specified".
- Not an engineering standard decision: item 12 belongs in `.scratch` specs (the file says so), so it should not live in a standards file. Rec: **consolidate** (S-04).

## Which rules could be automated

Already automated: formatting, compiler/Error Prone/NullAway, SpotBugs, ArchUnit layering (rules 1-20), Modulith verify, suffix naming for most layers, test suffix split, JaCoCo gate, OpenAPI drift, commitlint (PR title + commit-msg), gitleaks, Flyway validate (job 6), `open-in-view`/`ddl-auto`/`batch_size`.

Realistic additions (cheap):
- ArchUnit: remaining class suffix rules (`*Service`/`*QueryService`/`*Api`/`*Event`/`*Request`/`*Response`/`*Exception`), `*QueryService` must be `@Transactional(readOnly = true)`, no `@Data`/`@SneakyThrows` (also Error Prone/forbidden-apis), entities have no public setters, associations `LAZY`, `@Scheduled` methods also carry `@SchedulerLock`, DTOs/events are records, events end `Event` and live in module root, error-code enum naming + prefix per module.
- Test/CI: Flyway filename pattern and constraint-name prefixes (small script or ArchUnit-style test on SQL), `ddl-auto`/`open-in-view` assertions, a property-existence test for `spring.threads.virtual.enabled`, a diff check for deleted/disabled tests (ADR-0027 admits it is possible).
- Lint: `@SuppressWarnings` comment rule (regex), Spotless for SQL/YAML if wanted.

Must stay review-only: ownership/404 semantics, "no business logic in `shared`", ADR-needed decisions, idempotent listeners (a test exists per listener but quality is judged), transaction placement rationale, "no I/O in a transaction" (partial: ArchUnit could ban HTTP client types in `service` already via rule 18), spec structure/quality, naming of past-tense events, security accepted-risk statements, domain vocabulary vs `CONTEXT.md`, SHOULD-level items, and anything about deployment topology.

## Notes and caveats

- Only a subset of ADR bodies were read in full (0001, 0002, 0005, 0006, 0009, 0011, 0012, 0019, 0022, 0027, 0029, 0034, 0035); others were checked by title/status/grep. Findings S-14/S-15 on ADR overhead are based on that sample plus ADR titles.
- Status of GitHub branch protection and SonarQube could not be verified from the repository.
