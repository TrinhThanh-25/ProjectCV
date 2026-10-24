# Audit Record Model

These are Markdown/CSV records, not production entities or database migrations.
Use UTF-8, repository-relative paths and stable IDs; never include credentials or token values.

| Record | Required fields | Relationships |
| --- | --- | --- |
| Baseline | baseline ID, local date, revision/dirty state, tool versions, inventory manifests, protected hashes, constitution/spec availability | Parent of all evidence and executions |
| InventoryUnit | unit ID, group/domain/type, actual method/path or symbol, file, callers/consumers, applicable checks, status, limitations | Links authority, traces, findings, tests and coverage |
| Authority | rule ID, exact text/source/clause or decision, date/provenance, confirmed/unresolved/superseded/conflicting state | Multiple units/traces; supersedes another rule explicitly |
| FieldCase | operation/unit, field, applicable presence/value case, representation, validation/result/effects, source, intent, open decision | One unit; authority/test/finding IDs |
| WorkflowTrace | trace ID, entrypoint and ordered participants, preconditions/inputs/defaults/formulas, transitions/counters/snapshots, external effects, response/errors, repeats, rollback limits | Multiple units/field cases and tests |
| TestEvidence | test ID/class/method, layer, assertions/limitations, fixture/mocks/security/transaction scope, discovered/selection/safety status | Units/traces/cases; zero or more run IDs |
| Execution | run ID/baseline, exact command, tool/profile/infrastructure, selected/discovered classes, start/end/result/counts, sanitized output references, blocked/skipped reasons | Test records and findings |
| Finding | spec C ID/domain/classification/severity-impact/source/observation/authority/trigger/test gap/confidence/execution/action/clarification-needed | At least one unit; authority or explicit unresolved; related finding IDs |
| Clarification | question ID, priority/risk, grouped affected rules/units, precise question/options/impact, current evidence, answer/provenance/supersession | Authority and finding links |
| Coverage | unit ID, previous/current status, checks done/missing, evidence, findings or bounded no-finding, execution status, next action/deferral acceptance | Exactly one record per inventory unit |
| FinalReport | baseline and scope, five dimension counts, prioritized findings/questions, limitations/accepted deferrals, protected-file comparison | References all registers, not duplicate authority |

## Validation and state rules

- IDs are unique within type; every foreign reference resolves; multiple domains may consume one
  shared unit. Required absent evidence is explicit unavailable/not-run/unresolved, not blank success.
- Units begin unreviewed. Partial means some applicable checks absent; reviewed requires source,
  authority, matrix/trace and test-evidence review with a bounded conclusion. Runtime state remains
  independent. New evidence may return reviewed to partial with a recorded reason.
- Deferred retains previous status, missing work, reason, risk/impact, next action and owner
  acceptance source/date. Pending acceptance is not an accepted deferral.
- Executions are planned/not-run, running, passed, failed, blocked or interrupted, with actual
  counts. Zero discovered tests is not passed. Preserve retries as distinct run IDs.
- Findings can be open, clarification-needed, or assessed; resolving a question can reclassify
  a finding with history. No “fixed” or implementation-complete claim is produced by this audit.
- Confidence high/medium/low is justified independently of severity and execution. A static
  counterexample is not labeled reproduced. A mock verifies only its exercised boundary.
- Matrices enumerate relevant cases rather than mechanical all-type combinations. Omission
  and null are separate even when DTO deserialization currently conflates them.
