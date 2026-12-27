# Catalog-and-stock audit: session prompts

Use one new session per phase, on branch `docs/idempotency-rules`. Paste the **Shared rules** block first, then the block for the phase. Only phase 1 needs the original brief pasted in. Later phases work from `inventory.md`, which phase 1 writes.

---

## Shared rules (paste at the top of every phase)

```
This is the catalog-and-stock test-only audit. Read `.scratch/catalog-stock-audit/plan.md` first: it records the decisions agreed with me (Q1–Q18). They are settled, so don't re-ask them. Where anything else disagrees with plan.md, plan.md wins.

Rules:
- Test-only. Change no production Java, configuration, migration, or API contract. Don't fix any defect you find.
- No commits, no branch switch, no push. Stay on `docs/idempotency-rules`.
- No error-log entries. No new Maven dependencies (ask me if one seems needed).
- Never delete, disable, or weaken an existing test. A valid failing test is a deliverable: keep it.
- Write each scenario's expected behaviour from the spec, standard, or plan.md row, never from what the code does today.
- Races are deterministic: Mockito spies on real beans call the real method and then wait on a bounded latch (see `LoginCredentialRaceIT`). Faults come from spies that throw at a chosen point. Concurrent operations run in separate real transactions. No `Thread.sleep` races.
- Reuse the existing support code: `@IntegrationTest`, `RaceSupport`, `AuthSupport`, `SellerSupport`, `ConfirmedImages`, `IdentityDb`, `TestClock`, MinIO, and the event capture.
- Assert the HTTP status and error code, the final DB state and row counts, and the events, sessions, and S3 state that apply. Never assert only a 2xx.
- Idempotency-Key target tests go in `<Feature>IdempotencyTargetIT`, tagged `@Tag("idempotency-target")`. Race and invariant tests go in separate untagged classes.
- JDK 25: export JAVA_HOME to JDK 25 before `./mvnw` (the default java is 21). Run `./mvnw spotless:apply` before each test run.
- If a Testcontainers or JDBC failure looks like an environment problem, re-run the class before calling it a defect.
```

---

## Phase 1: inventory (no tests)

```
Phase 1: build the scenario inventory. Write no tests.

Read: CLAUDE.md, docs/standards/concurrency.md and testing.md, docs/adr/draft-credential-endpoints-never-replay.md, and the specs in .scratch/ for admin-user-management, google-sign-in, media-upload, addresses, profile-and-avatar, email-verification-and-reset, seller-shop, and catalog-and-stock. Also read the earlier audits .scratch/auth-concurrency-audit/report.md and verification-reset-report.md, and the whole test suite under src/test/java.

Task:
- Write .scratch/catalog-stock-audit/inventory.md: one row per scenario, rebuilt from §6–§21 of the brief below and numbered in bullet order within each group. Groups: ADM, GSI, MED, ADR, PRO, AVT, EMC, SLR, SHP, CAT, PRD, OPT, VAR, STK, PUB, NEV (the brief's NTF group, renamed), and STK-D01–08 as deferred.
- Columns: Scenario ID | Feature | Category | Scenario or interleaving | Preconditions | Expected behaviour (with its source) | Existing coverage (class#method) | Proposed test (class#method) | Priority P0/P1/P2 | Classification (the brief's §24 set).
- Mark the §22 P0 targets. Mark each Idempotency-Key row with its target class, and with whether it conflicts with concurrency.md or the credential ADR.
- Where the brief contradicts a spec or standard, say so in the row and follow plan.md. Where plan.md doesn't settle it, mark the row POLICY_DECISION_REQUIRED and list it at the end.
- End with a summary: counts per group and per classification, rows already covered by earlier audits, and the open policy questions.

Stop once inventory.md is written and give me the summary.

--- ORIGINAL AUDIT BRIEF ---
<paste the full original audit brief here>
```

---

## Phase 2: P0 tests

```
Phase 2: write and run the P0 tests.

Read .scratch/catalog-stock-audit/inventory.md. Implement every row marked P0 whose Classification isn't EXISTING_COVERAGE, DEFERRED, or POLICY_CONFLICT_WITH_ADR without a test. These include the §22 P0 races: the Google stale email lookup, Email change against a password change, reset, or takeover, stale code attempts and cleanup, Seller registration reissue against refresh and against revocation, a stale email event in the Recipient directory, publish against Shop deactivation, the last Variant, and the last Image, Variant and Stock atomicity, Stock against Reserved, and the media staging contents changing during confirm.

For each P0 race: arrange the state, start A, pause A after its read or check, run B and let it commit, resume A, then assert both results and the final DB, session, event, and S3 state.

Run each new class as you write it (`./mvnw -Dit.test=<ClassIT> verify`), then the whole set. Update inventory.md: set each row's Classification to PASS, REPRODUCED_BUG, MISSING_CAPABILITY, BLOCKED_TESTABILITY, or BLOCKED_ENVIRONMENT, and set its test to class#method.

Write .scratch/catalog-stock-audit/report.md with these sections:
- Summary counts.
- Reproduced defects: ID, test, severity, the exact interleaving, expected vs actual, the final inconsistent state, and the production source location. Group defects by probable root cause, and say how strong the evidence is.
- Missing capability: Idempotency-Key, as one root cause, with the tests listed.
- Blocked scenarios, with the reason.
- Policy decisions still open.

Then run `git status` and `git diff --stat`, and confirm that only src/test and .scratch changed.

Stop and give me the report summary. Phase 3 waits for my review.
```

---

## Phase 3: P1 tests

```
Phase 3: write and run the P1 tests.

Read .scratch/catalog-stock-audit/inventory.md and report.md. Implement every P1 row still open, in the same way as phase 2. These include address default and cap races, Shop update optimistic-lock failures, Option and Variant combination races, the Variant cap, shop-wide SKU races, archive against child mutations, partial S3 writes against the confirm state, cleanup against confirm, and failed event consumption. Also cover the P1 Idempotency-Key target rows.

Don't repeat phase 2 tests. Extend the existing audit classes where a scenario fits one.

Run the new classes, then the whole audit set. Update the classifications in inventory.md. Append the phase 3 results to report.md: new defects (merge them into an existing root-cause group where the evidence supports it), new blocked rows, and new policy questions.

Run `git status` and `git diff --stat`, and confirm that only src/test and .scratch changed.

Stop and give me the summary. Phase 4 waits for my review.
```

---

## Phase 4: P2 tests and final verification

```
Phase 4: write and run the remaining P2 tests, then do the final verification.

Read .scratch/catalog-stock-audit/inventory.md and report.md. Implement every P2 row still open. Use unit tests (`*Test`) for pure logic such as slug normalisation, image rules, and combination canonicalisation, and integration tests (`*IT`) for everything else. If a row isn't worth a test, or is already covered under another ID, set its Classification with the reason instead of writing a duplicate test.

When the tests are written:
1. Run `./mvnw spotless:apply`, then `./mvnw verify`, and record which tests pass, fail on a defect, fail on missing capability, are blocked, or didn't run. Also run `./mvnw verify -Dgroups=idempotency-target` and `-DexcludedGroups=idempotency-target` if the failsafe setup honours them. If it doesn't, say so and don't change the build.
2. Make sure every inventory row has a final Classification and none is left NOT_IMPLEMENTED without a reason.
3. Finish report.md:
   - a coverage and duplication section: existing tests reused, new tests written, earlier-audit scenarios referenced, duplicates avoided, and what's still missing;
   - the deferred scenarios (STK-D01–08);
   - every open policy decision;
   - a change verification section: from the full `git diff` and `git status`, confirm that no production Java, configuration, or migration changed, no existing assertion was weakened, no bug was fixed, and nothing was committed or pushed.

Stop and give me the final summary: defects by root cause, the missing-capability count, blocked items, and policy questions.
```
