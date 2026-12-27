# Engineering foundation · Phase 2 decision map

Inputs: [01-standards-audit.md](01-standards-audit.md) (S-01…S-25), [02-architecture-survey.md](02-architecture-survey.md) (A-01…A-15), [03-retrospective.md](03-retrospective.md) (79 error-log entries, clusters A–L).
Tickets: [issues/](issues/). The rules for this phase: facts were gathered by the agent; every decision below is the user's.

## Notes

- **Spot-checks done in Phase 2 (2026-12-04):** S-01 confirmed (`CLAUDE.md:16` vs `pom.xml`, `pr.yml` 8 jobs, lefthook, commitlint, ArchUnit). `./mvnw -o test` is green: 228 tests in 37 classes. A-09 confirmed (no `allowedDependencies` in any `package-info.java`). A-01 confirmed (suffix predicates at `ArchitectureRulesTest.java:48-59`, and no rule against `@Transactional` outside web). No Maven Enforcer. No `spring.threads.virtual.enabled`. The Sonar step is conditional on a secret (`pr.yml:70`). `persistence.md:27` audit columns vs ADR-0009 is wired in code (`AuditingConfiguration`).
- The `wayfinder` skill is user-invocation-only, so it could not be run by this session. This map follows the repo's own wayfinding file layout from `docs/agents/issue-tracker.md`.

## Order and blocking

Foundational first:

| # | Ticket | Blocked by | Findings |
|---|---|---|---|
| 01 | [Enforcement tags mean what's true](issues/01-enforcement-tags.md) | – | S-01 S-02 S-03 S-11 A-01 |
| 02 | [ADR weight and lifecycle](issues/02-adr-weight-and-lifecycle.md) | – | S-05 S-07 S-14 S-15, retro G/lesson 7 |
| 03 | [Planned vs in-force rules](issues/03-planned-vs-in-force.md) | – | S-06 S-24 S-03 A-02 |
| 04 | [Module dependency enforcement](issues/04-module-dependency-enforcement.md) | 02, 03 | A-09 A-02 S-15 S-17 |
| 05 | [ArchUnit scope](issues/05-archunit-scope.md) | 01 | A-01 A-07 A-14, retro C/D |
| 06 | [Coverage and analysis stack](issues/06-quality-gate-stack.md) | 01, 03 | S-16 |
| 07 | [Open-decisions list](issues/07-open-decisions-file.md) | 03 | S-04 S-05 |
| 08 | [Guarded writes](issues/08-guarded-writes.md) | – | retro A, lessons 1/9 |
| 09 | [Requirement → test traceability, generic 401 IT](issues/09-requirement-to-test-traceability.md) | – | retro B, lessons 2/3 |
| 10 | [Parallel-work collisions](issues/10-parallel-work-collisions.md) | – | retro L, lesson 10 |
| 11 | [Error-log scope](issues/11-error-log-scope.md) | – | S-19, retro §4 |
| 12 | [Mapping idiom](issues/12-mapping-idiom.md) | – | A-06 |
| 13 | [Module internals (13a–d)](issues/13-module-internals.md) | 05 | A-03 A-04 A-05 A-10 A-11 A-13 |
| 14 | [Standards gaps](issues/14-standards-gaps.md) | 03 | S-12 S-13 |
| 15 | [Obvious fixes batch](issues/15-obvious-fixes-batch.md) | (wording per 01, 02) | S-07…S-25 misc, retro hygiene |

## Anti-overengineering pass: findings that should NOT become rules

- **Library and environment quirks** (0002 Windows loopback, 0013 mail health, 0016 pool size, 0017 `@ConditionalOnProperty`, 0019 Flyway baseline): these stay in the error log.
- **Already caught by the build** (0008, 0034, 0049, 0056): the analyser is the rule.
- **Design choices that belong in specs**, not standards (0031, 0069–0071 key shape and timing parity; open-decision item 12 business rules).
- **No architecture changes without pain:** no `user` module split (A-04), no preemptive `UuidV7` extraction (A-10), no pruning of speculative `*Api`s or events with no consumer (A-12, A-07: revisit at their first consumer), no visibility tightening (A-13), no `@ApplicationModuleTest` slices or test-time guards (A-08, A-15, 0016).
- **No full ArchUnit suffix catalogue**, no `@SchedulerLock` rule, no setter or LAZY rules (ticket 05 option B rejected).
- **No markdown-parsing test** to sync the module table (ticket 04 option C).
- **No conditional-update library** (ticket 08 option B).
- **No new standards** for retries/circuit breakers, MDC, dependency pinning, event dead-letters, config-property naming, migration tests (ticket 14).
- **No doc-lint for CONTEXT.md "avoid" terms** and no deleted-test diff check yet (ADR-0027 review stays).
- **No mandated per-ticket review** (ticket 09 option D): a habit, not a rule.
- **No ADR rewrite of history:** existing one-line ADRs stay. Only new practice changes.
- **Migration filename and constraint-name lint** only if cluster F recurs after ADR-0035. Flyway already fails fast.

## Decisions so far

Round 1 (2026-12-04, user accepted all recommendations):
- [01](issues/01-enforcement-tags.md): tags state what is true today. `(auto: X)` names the check, and everything else is `(review)`. CLAUDE.md:16 is replaced.
- [02](issues/02-adr-weight-and-lifecycle.md): an ADR only with a real rejected alternative. Small amendments edit the standard in the decision commit. `Superseded by` status. Docs change in the same commit as the decision.
- [03](issues/03-planned-vs-in-force.md): unbuilt-thing rules go under a non-binding `## Planned` heading. Unbuilt modules are marked planned.
- [08](issues/08-guarded-writes.md): define "contended write path", require a losing-interleaving race test (more than the threshold), a shared barrier helper, and guarded writes listed in tickets.
- [09](issues/09-requirement-to-test-traceability.md): a requirement → test table per ticket, and a generic secured-endpoints 401 IT.
- [10](issues/10-parallel-work-collisions.md): timestamped error-log names, ADR numbered at merge, a worktree per parallel session. README index sub-question is open.
- [11](issues/11-error-log-scope.md): short entries for review findings, the full template for real failures, and a hygiene pass on open entries.
- [12](issues/12-mapping-idiom.md): static `from(...)` factories on response records. MapStruct and the `mapper` layer are removed.
- [15](issues/15-obvious-fixes-batch.md): all 15 obvious fixes approved. Keep `docs/agents/*`.

Round 2 (2026-12-04, user accepted all recommendations):
- [04](issues/04-module-dependency-enforcement.md): `allowedDependencies` per existing module is the source of truth (checked by `ModularityTest`). The table mirrors it with a rationale per edge. No ADR per edge.
- [05](issues/05-archunit-scope.md): package-based layer predicates plus 4 rules (`@Transactional` placement, `@Configuration` placement, module-root contents, events are records).
- [06](issues/06-quality-gate-stack.md): JaCoCo is the only coverage gate. Sonar is removed. PIT is nightly information only.
- [07](issues/07-open-decisions-file.md): engineering-only list with stable `OD-NN` IDs. Business rules move to specs. Dangling ADR refs are fixed.
- [10](issues/10-parallel-work-collisions.md) (sub-question): keep the error-log index, generated by a script.
- [13](issues/13-module-internals.md): optional service sub-packages. Document the writer-pair pattern with no renames. IDs stay in `shared.id`. Amend ADR-0005 for the `identity` schema name.
- [14](issues/14-standards-gaps.md): add outbound timeouts, Maven Enforcer Java 25 and a PII definition. Keep the audit columns with ADR-0009 reworded. No other new rules.

## Fog (known unknowns, not decided here)

- Resolved 2026-12-04: ADR-0021 made the repo public for the free SonarQube Cloud tier. Sonar is dropped (06), but **the repository stays public** (user decision). The new quality-gate ADR records that the public status stands on its own and that ADR-0021's Sonar rationale no longer applies.
- GitHub branch-protection settings (not in repo).
- Open-decision items 4, 5, 7–10 block only unbuilt features and are left open by design.

## Phase 3 summary

Every ticket (01–15) is resolved. Nothing is deferred except the open-decision items OD-04, 05, 07–10, which stay open by design (they block only unbuilt features).

### Approved decisions (one line each)

1. Tags state what is true today. `(auto: <check>)` names the check, and anything unchecked is `(review)`. (01)
2. ADR only with a real rejected alternative. Small amendments edit the standard in the decision commit. `Superseded by` status. One commit updates every doc the decision invalidates. (02)
3. Rules about unbuilt things go under non-binding `## Planned` headings, and unbuilt modules are marked planned. (03)
4. Module edges are declared with `allowedDependencies` in `package-info.java` and mirrored in the table. No ADR per edge. (04)
5. ArchUnit uses package-based layers plus 4 rules. (05)
6. JaCoCo is the only coverage gate. Sonar is removed. PIT is nightly and informational. (06)
7. `open-decisions.md`: engineering-only list with stable IDs. Business rules go to specs. (07)
8. Guarded writes: a defined "contended write path", a losing-interleaving race test (more than the threshold), a shared barrier helper, and guarded writes listed in each ticket. (08)
9. A requirement → test table in every ticket, and a generic secured-endpoints 401 IT. (09)
10. Timestamped error-log files, ADR numbered at merge, a worktree per parallel session, a generated error-log index. (10)
11. Short error-log entries for review findings, the full template for real failures, and a hygiene pass on open entries. (11)
12. DTO mapping by a static `from(...)` factory on the response record. MapStruct and the `mapper` layer are removed. (12)
13. Optional service sub-packages. The writer-pair pattern is documented. IDs stay in `shared.id`. The `identity` schema name is kept. (13)
14. Add outbound timeouts, Maven Enforcer Java 25 and a PII definition. Keep the audit columns. Nothing else is added. (14)
15. 15 obvious fixes. (15)

### ADRs to write or supersede

| ADR | Content | Supersedes / amends |
|---|---|---|
| New: documentation governance | Decisions 1, 2, 3, 7, 10, 11 | The CLAUDE.md:35 rule "every standard change needs an ADR". No earlier ADR. |
| New: module edges declared in code | Decision 4 | The per-edge-ADR rule in `architecture.md:38`. ADR-0022/0025/0033 stay as history. |
| New: quality-gate stack | Decision 6 | ADR-0021's premise that SonarQube Cloud is a required PR check. The repository stays public (user decision 2026-12-04). |
| New: DTO mapping by record factories | Decision 12 | The MapStruct rule in `code-quality.md:37` (no earlier ADR) |
| ADR-0005 | Amendment note: the schema name may differ from the module name (`user` → `identity`) | amend |
| ADR-0009 | Wording: `created_by`/`updated_by` is "last modifier", not an audit trail | amend |
| ADR-0006 | Terminology note: "token family" → Session | amend |
| ADR-0019, ADR-0022 | Fix the dangling "open decision 2/6" refs | amend |
| Status sweep | Add `Superseded by` where earlier ADRs are already superseded (check the 0034/0035 relationship) | – |

Decisions 5, 8, 9, 13a–c and 14 change standards only. Under decision 2 they need no ADR.

### Standards that change

- **CLAUDE.md:** line 16 (decision 1), line 35 (decision 2), the error-log rule (decisions 10, 11), "Done means" consolidated with `git.md` and the PR template (fix 10).
- **architecture.md:** planned modules, the module table synced with `allowedDependencies`, rule 19 wording, the `mapper` layer removed, optional service sub-packages, new ArchUnit tags, schema column.
- **transactions.md:** the orchestrator/writer pattern; the `@Transactional` placement tag.
- **testing.md:** the contended-write definition and race test, the 401 IT, `platform` not mocked, coverage gate (JaCoCo only), vague terms.
- **code-quality.md:** MapStruct removed, Sonar/duplication removed, Error Prone/SpotBugs tags.
- **concurrency.md:** idempotency users (`review`), the guarded-write link to testing.
- **persistence.md:** "merged" = merged into `main`, audit-column wording, the "heavy read endpoint" definition.
- **security.md:** `user_roles`, the PII masking definition, outbound timeouts, Planned section (Caddy, headers, TLS).
- **api.md:** drop the "14 in all" count and the `IllegalArgumentException` backstop.
- **delivery.md:** the actual CI state, Planned section (Dockerfile, ECR, deploy), Sonar removed.
- **git.md:** a worktree per parallel session, ADR numbering at merge.
- **specs.md / issue-tracker.md:** the requirement → test table and the guarded-writes line in tickets.
- **open-decisions.md:** `OD-NN` IDs, business rules moved out.
- **error-log:** new naming, the short template, a generated README index, hygiene pass, a note on 0057–0059.

### Automated checks to add (Phase 4)

| Check | Where |
|---|---|
| `allowedDependencies` on the 5 modules | `package-info.java`, verified by `ModularityTest` |
| Package-based layer predicates; `@Transactional` placement; `@Configuration` placement; module-root contents; events are records | `ArchitectureRulesTest` |
| Secured endpoints answer 401 without a token | new IT (for example `SecuredEndpointsIT`) |
| Shared start-barrier helper for race tests | `testsupport` |
| Java 25 guard | Maven Enforcer in `pom.xml` |
| Outbound clients have connect/read timeouts | config, plus review |
| Generated error-log index | a small script |
| Removals: MapStruct dependency/processor, `AddressMapper`, `ToolchainSample*`, ArchUnit rule 6, the Sonar step in `pr.yml` | `pom.xml`, `src/`, `.github/` |

### For /to-spec

Suggested spec slices: (a) docs and governance sweep (Phase 3, no code); (b) module and ArchUnit enforcement; (c) test infrastructure (401 IT, barrier helper); (d) build and tooling (Enforcer, Sonar removal, error-log index script, naming); (e) MapStruct removal; (f) error-log hygiene.
