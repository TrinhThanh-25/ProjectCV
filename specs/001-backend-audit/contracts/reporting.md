# Audit Reporting Contract

This contract defines documentation delivered to the owner, not HTTP endpoints or new APIs.
Spec sections C–G are authoritative; plan group IDs organize execution.

## Required deliverables during the later audit

All paths below are under specs/001-backend-audit/audit/. These files are planned, not
completed audit evidence at planning time.

| Artifact | Format and minimum content |
| --- | --- |
| inventory.csv | unit_id,group,domain,type,path,symbol_or_route,caller_ids,consumer_ids,status; all classes/routes/config groups and test classes reconciled |
| authority.md | Exact constitution/requirement/session decisions with source/date/status and supersession/conflicts; no invented recovered specs |
| field-semantics.md | Spec D schema; relevant omitted/null/empty/whitespace/collection/false/zero/valid/invalid cases and IDs |
| workflows.md | Spec E schema; ordered cross-domain traces, formulas, states, effects, repeats and rollback boundaries |
| test-evidence.csv | test_id,class,method,layer,asserted_behavior,limits,unit_ids,case_ids,discovery,safety,run_ids |
| executions.csv | run_id,baseline_id,command,environment,infrastructure,selection,discovered,passed,failed,errors,skipped,status,output_path,limitations |
| findings.md | Every spec C field; stable finding IDs; separate classification, severity, confidence and evidence status |
| clarifications.md | Grouped risk-prioritized questions, current evidence/authority, user decisions/date and supersession |
| coverage.csv | One row per unit, status/checks/evidence/gaps/findings/next action and deferral acceptance |
| report.md | Review scope and baseline, independent five dimension counts, ordered findings/questions, limitations, accepted deferrals, scope-change proof |
| evidence/ | Sanitized per-run manifests/log excerpts/reports and baseline/protected-file manifests; run IDs in filenames |

CSV uses a header row, quoted fields when commas/newlines occur, no formula execution.
Markdown references use actual paths/symbols and IDs. Use arrays/semicolon-separated IDs
consistently in CSV. Never copy bearer tokens, cookies, credentials, real personal data or
SQL containing sensitive values into report excerpts. Retain safe local report paths if raw
outputs are sensitive; do not falsely claim all raw logs are safe to commit.

## Findings and severity

Use all fields from spec C. A finding requires an actual trigger and evidence; defects require
a confirmed contradiction or demonstrable failure. Unclear requirements remain questions.
Critical/high/medium/low/informational/unassessed follow spec impact criteria; do not increase
severity for style alone. Classify convention MUST violations separately from optional advice.
Reference failed tests without rewriting them into desired requirements.

## Delivery validation

1. Inventory IDs and links resolve; all spec A units/classes/routes are reconciled and new
   discoveries increase denominators. Every consumer links shared reviews.
2. Each required cross-domain workflow and applicable field case resolves to evidence or
   explicit missing work/question. Do not omit failure/repeat/external-effect cases.
3. Each finding has all C fields and an authority or explicit unresolved statement.
4. Test claims match methods/assertions, effective discovery, commands/results; selected,
   discovered, failed/errors, skipped and blocked remain distinct. No aggregate pass hides a gap.
5. Coverage and five dimensions match underlying registers; deferred source review has owner
   acceptance or the report is partial. Runtime limitations are never converted to passes.
6. Confirmed decisions remain consistent; prior automatic email-only linking is superseded.
7. Protected-file comparison explains every difference. Only audit documents/build evidence
   may be changed; unrelated existing changes are preserved. No future fix is executed.

Acceptance is reviewability/completeness of the audit evidence, not application correctness
or a requirement that all tests pass. A partial report explicitly states incomplete units.
