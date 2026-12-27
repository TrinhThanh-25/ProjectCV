# 03 — Historical retrospective (Phase 1, read-only)

Status: findings and candidate lessons only. Nothing here is a decision. No rule, code or error-log entry was changed.
Sources: `docs/error-log/` (79 entries: 0001–0056, 0060–0082; 0057–0059 were never committed and I did not find out why), `git log --all` (168 commits, 20 `fix`), `.scratch/*`, `docs/standards/`, `docs/adr/` (35), `ArchitectureRulesTest`.
Caveats: category and "how found" are my own classification (one primary category per entry). Entries 0024+ come mostly from the `code-review` skill, which the error-log rule (`f5f5244`) obliges to log. So "found by review" is inflated by the logging rule, not necessarily by a worse process. Only 2 of 79 entries (0001, 0004) are customer-visible data/logic bugs of high severity; the rest is mostly conformance and test gaps.

## 1. Tally

Status: 56 resolved, 21 open (0002, 0031, 0037–0043, 0045–0048, 0052–0055, 0069–0072; some since resolved by later commits, not re-verified), 2 workaround (0006, 0050).

| Category (primary) | n | IDs |
|---|---|---|
| Test gap: a required/specified test missing or too weak | 20 | 0023 0028 0032 0033 0035 0038 0040 0041 0045 0046 0047 0052 0054 0060 0063 0067 0068 0079 0080 0081 |
| Tooling / environment / CI | 10 | 0002 0003 0006 0007 0008 0013 0016 0017 0049 0056 |
| Architecture / layering | 9 | 0010 0015 0018 0021 0027 0039 0070 0076 0077 |
| Persistence / schema | 8 | 0001 0014 0019 0037 0066 0069 0078 0082 |
| Concurrency (guarded writes, races) | 7 | 0004 0022 0024 0025 0026 0044 0051 |
| Security / privacy / abuse | 6 | 0031 0053 0055 0061 0062 0071 |
| API / OpenAPI | 5 | 0009 0030 0073 0074 0075 |
| Docs / spec drift | 5 | 0029 0034 0042 0043 0048 |
| Process / merge / workflow | 5 | 0005 0011 0012 0050 0072 |
| Transactions | 4 | 0020 0036 0064 0065 |

By module (entries touching it, approx., overlaps): user ~45, media ~19, platform ~9, notification ~6, repository/CI/shared ~6.
By how found (approx.): code review (Standards/Spec axes) ~55; build/test/runtime ~24 (0002 0003 0005 0006 0007 0008 0012–0021 0023 0049 0050 0056 0082 and a few of 0060–0068); read-only reasoning, no failing test ~8 (0022, 0024–0026, 0051, 0055, 0044 …).
Severity: high 2 (0001, 0051), medium ~14, low rest. Both high ones are concurrency/logic in `user`.

## 2. Top-10 lessons (candidates)

1. **Guarded writes: every condition of a rule belongs in the UPDATE's WHERE, not on a loaded entity** (0004, 0024, 0025, 0026, 0051; fixes `e6e6833`, `4a1e42c`, `fc89c35`). Same bug, five times, even after the rule existed (ADR-0029, `87729a2`). The only high-severity class.
2. **Specs/tickets must carry every row of the standard and every spec NFR into a named test; most "test gap" errors are tickets that dropped a clause** (0045 0046 0047 0061 0063 0068 0079 0080 0081). Largest cluster (≈ a quarter of all entries).
3. **Per-endpoint 401 test** recurred identically (0046, 0081). Mechanical; machine-checkable.
4. **`@Transactional` on a repository method / self-invocation** recurred (0020, 0036, 0064, 0065). 0064 already said "an ArchUnit rule would catch both".
5. **A rule that several authors independently violate is probably wrong or unclear.** Singular tables: violated by media (0037), addresses (0078) and the specs; ended in ADR-0035 plus a 37-file rename (`50ce3aa`) with its own fallout (0082, merge conflicts).
6. **Legacy code copied as a pattern** (0036, 0039, 0027): CLAUDE.md warns, but the warning is only prose.
7. **Standard/ADR/spec updated in a different commit than the decision that changed it** (0029, 0042, 0043, 0053, 0073, 0078). Docs drift is always found later by review.
8. **Run the full gate (`verify`, incl. OpenAPI regeneration) before each commit, not at session end** (0003, 0030, 0049, 0074, 0056).
9. **A write on a check made outside the transaction (slow hash, S3 call) must re-assert the check** (0044, 0051, 0004). Generalisation of lesson 1 for external effects.
10. **Parallel sessions/branches need isolation and a collision convention** (0011, 0012, 0050, ADR-0034 vs 0035, README rows of `error-log`): shared checkout, shared counters (migration version, ADR number, error number), shared index files.

## 3. Root-cause clusters

Legend for "rule status": **followed-not** (rule existed, was not followed), **ambiguous**, **conflicting**, **none** (no rule at the time). "Machine check" = could a test/ArchUnit/analysis/CI gate/template have caught it.

| # | Cluster | Evidence | Generalised lesson | Rule status | Machine check? |
|---|---|---|---|---|---|
| A | Check-then-write across a transaction gap | 0004 0022 0024 0025 0026 0044 0051; `e6e6833` `7166071` `4a1e42c` `fc89c35` `2a5e467` | Guard travels with the write; a threshold's race test sends more than the threshold; force the losing interleaving with latches | none at 0004 → ADR-0029/concurrency.md after; then **followed-not** 0024–0026, 0051 (rule existed, each new feature repeated it) | Partly. A test per guarded write (races) catches it, ArchUnit cannot. Cheap aid: a ticket/PR checklist line. Review-only today |
| B | Spec/ticket drops requirements, so tests are missing | 0035 0045 0046 0047 0054 0060 0061 0063 0067 0068 0079 0080 0081 | Ticket acceptance criteria are generated from the spec's NFR table and the standard's tables, row by row | rules existed (testing.md/specs.md); **followed-not** because the ticket step lost them | Template: the ticket template could force "NFR row → test name". `ticket-review` skill now exists (`f5f5244`). 401 and ≥-threshold-race checks are scriptable (reflection over controllers vs `*IT`) but only if cheap |
| C | Layering / placement mistakes | 0010 0015 0018 0021 0027 0039 0070 0076 0077 | Read the layer table before adding a class; split a class by job when two rules clash | 0010 **conflicting** (rule 17 vs layer table, resolved `67d72ae`); 0015/0018 **followed-not**; 0076 platform naming another module's index: standard existed (concurrency.md) | Yes for most: `ArchitectureRulesTest` has 20 numbered rules + layered rule but missed `@Configuration`-only-in-config (0010), `*Repository` suffix of fragments (0027), config-dependence (found by 0015/0018 via the layered rule, so that one worked) |
| D | `@Transactional` placement | 0020 0036 0064 0065 | Proxy semantics: annotate the entry point; batches get their own bean | rule existed (transactions.md); **followed-not** twice (0036 copied legacy) | **Yes**: ArchUnit "no `@Transactional` in `..repository..`"; "`@EventListener` writes need own annotation" is harder (IT does catch it, 0020 did) |
| E | OpenAPI/API drift | 0009 0030 0073 0074 0075 | Regenerate the spec in the same commit; non-200 success needs `@ApiResponse`; one request record per operation | rules existed; 0074 shows **the drift test cannot see un-annotated statuses** (springdoc infers 200) | Partly: drift test already exists. Gap: assert declared statuses match `ResponseEntity` status (hard) or a convention rule. 0073 (PUT vs POST action) is spec-vs-api.md: reviewable at ticket stage |
| F | Naming/schema convention flip | 0037 0078 0082 ADR-0035, `50ce3aa` | Decide a convention from evidence once; when renaming, grep bare strings, not only qualified names | 0037/0078 **conflicting** (standard singular, specs plural, ADR flipped it) | A Flyway/SQL naming check is cheap, but only after the convention is final. 0082 would be caught by running the suite (it was) |
| G | Docs/standard/spec drift | 0029 0042 0043 0053 0048 0034 | A decision commit updates standards, ADR, spec and ticket in the same commit | rule existed (CLAUDE.md "update the standard in the same change") but **ambiguous** about specs/tickets | Weak. Grep-style doc lint is possible (stale term list from CONTEXT.md "avoid" terms). Mostly review |
| H | Security/logging proof | 0062 0063 0068 0031 0071 0055 | Redaction tests check the full stack trace; log-capture test for secrets | security.md existed; test requirement came only from the spec | One shared log-capture test helper and a rule "secrets tests print the chain" is feasible; timing-parity statements are decisions, not checks |
| I | Build/analyser blind spots | 0003 0008 0049 0056 | Incremental compile hides analyser errors; use `clean verify` before reporting done | rule existed (CLAUDE.md "verify before done"); **followed-not** at step level | CI already catches it. Local discipline only |
| J | Test infrastructure scale/config | 0016 0017 0019 0023 0002 | New cached context/rate limit/migration order affects the whole suite | **none** at the time | 0016: a context-count guard or pool-size default; 0023: "new rate limit ships with test override" is review. Otherwise one-offs |
| K | Environment/CI settings | 0006 0007 0013 | External systems and toggles live outside the repo | none | 0006: Maven Enforcer `requireJavaVersion` is a one-line, high value; 0007: record GitHub settings in delivery.md; 0013: one-off |
| L | Process: parallel work and history | 0005 0011 0012 0050 0072; `143460b`, `f5f5244`, merge `630b8a4`/`4f31ce5`/`dbc71d7` | See §4 | git.md existed for commit types/scopes (**followed-not**); no rule for counters/indexes | Partly: migration-version uniqueness (Flyway fails fast, a pre-commit/CI check is trivial), commitlint scope check |

## 4. Recurring process problems

- **Shared counters collided** every time two lines of work existed: Flyway version (0012), ADR-0034 (two branches; merge renumbered to 0035, but commit `50ce3aa` still cites "ADR-0034"), error-log numbers (0050 advice; 0057–0059 never appear), README index rows (merges `630b8a4`, `4f31ce5` hit interleaved append conflicts, resolved by hand). Pattern: append-only index files plus sequential numbers inside parallel branches.
- **Shared checkout, two sessions** broke each other's compile (0050) and migration numbering (0012). Worktree-per-session was recommended in both entries.
- **History rewritten after the error log pointed at SHAs** (0011, `143460b`; the same commits exist twice on 11-30, e.g. `b5322e5`/`0053c55`). Entries cite SHAs that were later replaced.
- **Commit type/scope chosen by bulk, not by risk** (0005, 0011, 0072). `docs` commit changed runtime config.
- **Rename/convention-change fallout**: table pluralisation (`50ce3aa`, 37 files) collided with unmerged branches (singular names in test SQL, 0082, a missed singular name in test infra on the second merge, observation in claude-mem session) and required a local DB reset.
- **Review at end instead of per ticket**: the media and addresses reviews each produced 9–20 entries after 5–8 tickets were already committed; the same defect type recurs across tickets (0046/0081, 0036/0064) because the finding of ticket N was not applied to ticket N+1 until the review. Cheaper: carry review findings into the next ticket's checklist.
- **Entry content drift**: error-log entries cite "found by review" with no failing test, so "reproduce first" (CLAUDE.md feedback loop) is not met for ~10 concurrency findings (0052 admits it).
- **Cost of the log itself**: 79 entries, ~40 are `low` and ~half are open. The log is valuable for lessons but is now also a backlog; open entries (21) include items whose lesson is already a rule.

## 5. Rule/automation worth vs one-offs

Candidates deserving a rule or automated check (cheap, recurrent, evidence ≥2 instances):
1. ArchUnit: no `@Transactional` in `..repository..` (0036, 0064). Also `@Configuration` only in `internal.config` (0010).
2. ArchUnit/reflection check: every `@RestController` mapping has a 401 test, or at minimum a generic parameterised "all secured endpoints answer 401" IT driven from the OpenAPI spec (0046, 0081).
3. Maven Enforcer `requireJavaVersion` (0006).
4. Migration-version uniqueness/ordering check in CI or `verify` (0012; Flyway already fails fast at startup, so it may be redundant).
5. Ticket template: column "spec NFR / standard row → test name"; and "ticket states thresholds as more-than-threshold parallel requests" (cluster B, 0079, 0004). Process template, not code.
6. Guarded-write checklist line in review prompt, plus a reusable race-test helper (cluster A). Not ArchUnit.
7. Worktree-per-session and "number allocation" convention for ADR/error-log/migration (one paragraph in git.md or a script that allocates the next number from `origin/main` plus local), instead of freehand picking.
8. Lesson 8: CI is the gate; make local `verify` before commit a PR checklist item (already in CLAUDE.md "Feedback loop"). Do not add more.
9. `@Transactional` self-invocation: Spring cannot detect; IT already catches. Review only.

Should NOT become rules (one-offs or already covered):
- 0002 Windows loopback, 0016 pool exhaustion size, 0017 `@ConditionalOnProperty` with `DynamicPropertyRegistrar`, 0019 Flyway baseline row, 0013 mail health indicator: environment- or library-specific; keep in the log. A rule per library quirk is overengineering.
- 0008 NullAway in tests, 0034 misplaced Javadoc, 0049 SpotBugs exclusion on moved method, 0056 missing import: analyser/compiler already catches; the build is the rule.
- 0007 dependency graph setting: document once in delivery.md at most.
- 0044/0055 specific S3/JWKS race and mapping: lesson is cluster A, not a new rule.
- 0066 `randomUUID` (native insert): maybe an ArchUnit "no `UUID.randomUUID()` in main code" if ADR-0005 stands; single instance, low priority.
- 0069/0070/0071/0031 (key shape, timing parity): design decisions, should be settled in spec, not in standards.
- Naming rules like repository suffix (0027) are already `repositoriesAreSuffixedRepository`; the gap was the class not being a fragment. One instance.

Anti-overengineering notes:
- Most of the 21 open entries are `low` and test/doc housekeeping. Closing them is cheaper than new standards.
- Rules that were never machine-enforced (`(review)` tags) account for the repeated misses: A, B, G. Before adding rules, check whether existing `(review)` rules can be turned into the template/checklists in 5–7.
- Before writing any rule for cluster F, confirm ADR-0035 (plural) is final; the flip itself was the costliest single event in the log (`50ce3aa`).
- Standard's ambiguities (0073 spec vs api.md, 0053 security.md silent on Google limit) suggest the standard lacks a place for "per-feature decisions that narrow it"; that is a standards-review question for the sibling sessions, not a rule from this retrospective.

## 6. Open questions for the consolidation step

- Are 0057–0059 reserved numbers lost in a parallel branch? Check the other worktrees/branches (`ticket-4-default-address`).
- Which of the 21 open entries are in fact fixed by `4a1e42c`/`fc89c35`/`7003373` but not updated (status staleness)? Not verified here.
- Is high-recurrence cluster A better addressed by a library (conditional-update helper) than by prose? Needs the architecture survey's view.
