---
name: ticket-review
description: Review a feature's implementation tickets against its specification before any code is written. The review checks requirement coverage, contradictions, ambiguities, scope creep, ADR and out-of-scope compliance, dependency order and cycles, vertical slicing, acceptance criteria, P1/P2/P3 priority order and missing test scenarios. It ends with a READY / READY WITH WARNINGS / NOT READY verdict. Use this skill whenever the user asks to review, audit, check, validate, sanity-check or "grill" tickets, issues or a breakdown against a spec, asks whether a feature is "ready for implementation" or "ready-for-agent", or has just split a spec into tickets and wants them checked. Use it even if the user doesn't say "review", for example "are these issues good to go?" or "did I miss anything in the tickets for X?". The review is read-only.
---

# Ticket review

A read-only review of a feature's implementation tickets against its specification, done before implementation starts. The goal is to catch, while it is still cheap to fix, a requirement no ticket builds, a ticket that contradicts an agreed decision, or a dependency order that cannot work.

The reader is the person who wrote the spec and tickets. They know the feature well and want problems they can act on, not a list of everything that could in theory be better. One false positive costs them more trust than a missed nit, so every finding must be backed by evidence and must matter.

## Ground rules

These rules hold for the whole review. Each comes with the reason for it.

- **Read-only by default.** Do not edit the spec, tickets, standards or source code, and do not commit. The user may disagree with a finding, and a silent edit removes their chance to decide. If they ask for fixes after the review, list the exact edits you would make and wait for an explicit yes.
- **Don't invent requirements.** A requirement exists only if a source document states it: the spec, an ADR, a project standard, or a business rule in the glossary or domain docs. If you think something *should* be required but nothing says so, it is at most an optional improvement, labelled as such. Never report it as a gap.
- **Don't resolve ambiguity on the user's behalf.** If two sources disagree or a decision is left open, report it as an ambiguity and name the options. Don't pick one and judge the tickets against your pick. If the project keeps a list of open decisions, an item on it is the user's to decide. Flag it and don't answer it.
- **Evidence for every claim.** Cite the exact file path, plus a heading, line, requirement ID or ticket ID, for every finding and every coverage cell. A reader should be able to check each claim in under a minute.
- **Separate certainty levels.** Each finding is one of the following:
  - **Confirmed issue:** the sources show the problem directly.
  - **Potential risk:** likely a problem, but it depends on something the documents don't settle.
  - **Optional improvement:** not wrong, could be better.

  Severity and certainty are separate. A Critical finding can still be a potential risk.
- **Never weaken tests.** Never recommend deleting, skipping, disabling or loosening a test, a test scenario or an acceptance criterion so that something passes or gets smaller. If a test seems wrong, say why and recommend correcting what it checks.

## Step 1: Find the sources

Don't assume paths. Learn where this project keeps things before reading feature files:

1. Read the project instructions: `CLAUDE.md`, `AGENTS.md` or an equivalent at the repository root. They usually say where specs, tickets, ADRs, the glossary and the standards live, and which documents are authoritative and which are legacy. Follow any pointer they give to an issue-tracker or domain-docs convention file.
2. Identify the feature. If the user named a spec, a ticket or a feature, use that. If it is unclear which feature to review, ask before reading further. Don't guess between candidates.
3. Collect the following:
   - **The spec** for the feature.
   - **All of its tickets.** Include every ticket file, not only the ones the spec links to. A ticket the spec doesn't list is itself a finding.
   - **Spec standards**, if the project has them: the required sections, how priorities work, and what an independent test is. The review checks the spec and tickets against these.
   - **ADRs** that touch the modules, data or flows in the feature. Skim the ADR titles and read the relevant ones in full.
   - **The glossary or domain doc** (for example `CONTEXT.md`) for business rules and the agreed terms.
   - **Project standards** relevant to the feature's topics: API, persistence, security, concurrency, transactions and testing. Use the project's own "read before you…" table if there is one.
   - **The open-decisions list**, if one exists.
   - **Upstream specs or roadmaps** the spec says it depends on. Read only what is needed to check the dependencies and the boundaries.

If a usual source doesn't exist (no ADRs, no glossary), carry on without it. Don't report its absence unless the spec itself refers to it.

**Read the code that the tickets change.** A ticket that changes an existing flow (login, checkout, a job, a shared repository method) can only be judged against how that flow works today. Open the classes the tickets name or clearly touch. Look at where the transactions start and end, what is read before it is written, which locks or conditional updates exist, and what gets logged. A concurrency, security or transaction requirement that looks covered on paper often isn't, once the current code is known. One example: a status check that reads an entity loaded before a slow step. Keep this to the paths the tickets change, not a general audit. Code the project marks as legacy shows how the system behaves today, but it is not a source of conventions.

## Step 2: Build the requirement inventory

List every requirement the spec states, each with a stable ID:

- **Use the spec's own IDs** when it has them (story numbers, NFR codes).
- **Assign IDs when it doesn't.** Number the items in document order with a clear prefix: `US-n` for user stories, `NFR-n` for non-functional rows, `ID-n` for implementation decisions that the tickets must carry out, and `TD-n` for required test scenarios from the testing section. State the mapping once, for example "NFR-3 = the third row of the Non-Functional Requirements table", so that every ID can be traced back.
- **Record each requirement's priority** (P1/P2/P3) where the spec gives one, including priorities given per group or per table row.
- **Include binding constraints from outside the spec** only when they clearly apply to this feature: a standard's MUST rule or an ADR decision. Tag them with their source, for example `ADR-0008`.
- **List the Out of Scope items separately.** These are not requirements. They are boundaries that the tickets must not cross.

Don't split a requirement more finely than the spec does, and don't merge distinct ones. The inventory should match the spec's own granularity.

## Step 3: Run the checks

Go through each check below. Each needs evidence from the documents. Skip a check that doesn't apply, and say so in one line rather than padding it.

### Coverage

- Every functional and non-functional requirement is covered by at least one ticket. "Covered" means that a ticket builds it *and* its acceptance criteria or tests would show that it works. A requirement that a ticket mentions but no ticket verifies counts as **partial**.
- Every implementation decision the spec commits to (schema, error codes, API contract, module boundaries) appears in some ticket.
- An NFR area that the spec marks "none" needs no ticket. Don't flag it.

### Consistency

- **Contradictions:** a ticket against the spec, a ticket against another ticket, or the spec against an ADR or standard. Cite both sides.
- **Ambiguities:** a ticket or requirement that two competent engineers would implement differently in ways that matter.
- **Terminology:** domain terms differ from the glossary in a way that could cause confusion.

### Binding rules: the spec as well as the tickets

The spec's own decisions are reviewed too, not taken as given. A spec saying something was "agreed" doesn't exempt it from the project's standards. A standard changes only through the process the project defines for it, such as a new ADR. A decision that breaks a mandatory rule without that process is a finding, even if every ticket follows the spec faithfully.

Do this as an explicit walk rather than from memory, because it is the step that is easiest to skip:

1. For each standard relevant to the feature, list its mandatory rules that apply. For example, from an API standard take the HTTP method for each kind of operation, URL shape, error format, pagination and idempotency. From a persistence standard take naming, keys, migrations and locking.
2. Check each rule against every concrete decision in the spec and tickets: each endpoint's method and path, each table and column name, each error code, each transaction and lock.
3. Report each conflict with both citations: the rule, with its file and line, and the decision in the spec or ticket. A conflict is a confirmed issue unless the spec or an ADR explicitly records the deviation. If it does, there is nothing to report.

ADRs work the same way. A spec decision that contradicts an accepted ADR, and doesn't supersede it, is a finding.

### Scope

- **Scope creep:** a ticket builds something no requirement asks for, or something listed as Out of Scope. A small supporting task the spec's decisions imply (a migration, regenerating a committed API spec) is not scope creep.
- **Redundant work:** two tickets build the same thing, or one ticket redoes what an upstream feature already delivers.
- **Design decisions:** the tickets follow the spec's Implementation Decisions and the relevant ADRs. This covers module boundaries, data ownership, error contracts, transaction and concurrency strategy, and rejected alternatives that a ticket quietly brings back.

### Dependencies and order

- Every dependency a ticket really has is declared. One example: it needs a table, endpoint or component that another ticket creates.
- Every declared dependency is real and points the right way. A dependency on a later or unrelated ticket is wrong.
- **No cycles.** Build the dependency graph explicitly, as a list of `ticket → blocked-by` edges, and walk it. Don't eyeball it. Report any cycle with its full path.
- The order works: the numbering, or the order the tickets would naturally be picked up in, never leaves a ticket waiting on one that comes after it.
- Dependencies on other features or upstream specs are stated, and the upstream work exists or is planned.

### Slicing and priorities

- **Vertical slices:** each ticket delivers behaviour that can be shown end to end through the feature's real entry point, such as an HTTP endpoint, a public module API or a job. A horizontal ticket is one whose only result is a layer ("create all entities", "write all repositories", "add all DTOs"). Flag those. One shared foundation ticket is acceptable when there is no other way to build the plumbing that the slices need. Flag it only when it is larger than it needs to be.
- **Priority order:** tickets covering P1 stories come before any ticket that only serves P2 or P3. A P1 ticket must not depend on a P2 or P3 ticket. If the spec defines a rule such as "each P1 story is covered before any P2 story", check it literally.
- Each P1 story, built alone, is a viable slice. It must not secretly need a lower-priority ticket to pass its independent test.

### Acceptance criteria and testability

- Each ticket has acceptance criteria that are specific and measurable: status codes, error codes, field values, state changes, limits. "Works correctly" or "handles errors" is not measurable.
- Each ticket can be tested on its own once its declared dependencies are done.
- The ticket's tests use the seams the spec's Testing Decisions chose.

### Missing test scenarios

Check the following where the feature touches them. Flag a gap only where the spec, a standard or an ADR makes the scenario relevant.

- **Edge cases and boundaries:** limits at N−1, N and N+1, empty, maximum length, invalid formats.
- **Security:** authentication required; another user's resource (and the status code the project uses for it); role checks; what must never appear in a response or log.
- **Concurrency:** racing writes on anything with a cap, a uniqueness rule, a counter or a state machine; idempotent retries.
- **Failure handling:** an external service is down or slow, a partial failure, a rollback, a retry after a timeout.

## Step 4: Calibrate before writing

Before writing the report, re-read every finding and remove or downgrade any that fail one of these questions:

- Is the claim correct? Open the cited file again and confirm that the text says what the finding claims.
- Does a different ticket, an ADR, or a later section of the spec already cover it? Coverage often sits somewhere other than where you first looked.
- Would fixing it change what gets built or how it gets verified? If not, it is at most Low, or optional.
- Is it a requirement, or only a preference? Preferences are optional improvements at most.

Calibration removes false findings. It doesn't remove real ones because they are awkward. Keep a finding that breaks a mandatory rule, even when the spec presents the decision as agreed. Also keep one that shows a gap in the current code which the tickets don't close. Severity can change on reflection, but a finding is dropped only if it is wrong.

Severity is judged by its effect on implementation:

| Severity | Meaning |
|---|---|
| **Critical** | Implementation would go wrong or stall: a P1 requirement with no ticket, a dependency cycle, a ticket that contradicts an ADR or the spec, a security or data-integrity requirement left unverified. |
| **High** | Likely to cause rework or a defect: a P2 requirement missing, a wrong dependency, acceptance criteria too vague to verify a key behaviour, a missing concurrency or security test where the spec requires one. |
| **Medium** | Causes friction or a risk that is contained: a partial coverage gap, a horizontal ticket, an ambiguity with a likely reading, a priority order violated without breaking anything. |
| **Low** | Minor clarity or consistency issue: a terminology drift, an undeclared dependency that the numbering already respects. |

## Step 5: Write the report

Write the report in the chat. Use the structure below, in this order. Keep each section only as long as its content needs.

````markdown
# Ticket review: <feature name>

Sources read: <the spec path; the tickets directory and count; the ADRs, standards and glossary consulted; the code paths read>

## 1. Executive summary

<Two to five sentences: overall readiness, the number of findings by severity, and the one or two things that most need fixing before implementation.>

## 2. Requirement coverage matrix

<One line explaining any IDs you assigned, e.g. "NFR-n = nth row of the NFR table".>

| Req ID | Requirement (short) | Priority | Ticket(s) | Status |
|---|---|---|---|---|
| US-1 | <story in a few words> | P1 | 01 | Covered |
| NFR-3 | <limit or guarantee> | — | 03 | Covered |
| US-7 | <story in a few words> | P2 | 05 | Partial: <what is not verified> |
| ID-4 | <committed design decision> | — | — | Missing |

Status is one of: Covered, Partial (with the reason), Missing, Out of scope.

Out of Scope boundaries: <"none crossed", or the finding IDs that cross one>

## 3. Findings

<If there are none: "No findings.">

### F-01 [Critical] <short title>

- **Type:** Confirmed issue | Potential risk | Optional improvement
- **References:** `<path>` (§ heading or line), US-n, ticket NN
- **Explanation:** <what is wrong and why it matters, citing the evidence>
- **Recommended fix:** <a concrete change, e.g. "add an acceptance criterion to ticket 03: …". If the fix needs a decision from the user, name the options instead of choosing one.>

<Order findings by severity, then by certainty. Optional improvements go last.>

## 4. Dependency review

<The dependency graph as edges, e.g. `02 → 01`, `03 → 01`, `05 → 02, 04`.>

- Cycles: <"none", or the full path>
- Missing dependencies: <ticket, what it needs, and which ticket provides it>
- Incorrect dependencies: <ticket, the declared dependency, and why it is wrong>
- Order and priority: <whether the order works and whether P1 comes before P2 and P3>
- Cross-feature dependencies: <upstream features relied on, and whether they exist>

## 5. Final verdict

**READY** | **READY WITH WARNINGS** | **NOT READY**

<One or two sentences that justify it, citing the finding IDs that decided it.>
````

### Choosing the verdict

- **NOT READY:** at least one confirmed Critical finding, or a High finding that would block a P1 ticket.
- **READY WITH WARNINGS:** no confirmed Critical findings, but High or Medium findings, or potential risks, that the user should know about before starting.
- **READY:** only Low findings or optional improvements, or none.

A Critical finding that is only a potential risk usually means READY WITH WARNINGS. Explain which way it would tip once the open point is settled.

## After the review

Stop after the report. The user decides what to change. If they ask you to apply fixes, first list the exact edits for each file and wait for an explicit yes. Then make only those edits. After that, follow the project's own rules for spec and ticket changes, commits and any required logs.
