# Refactor log

A permanent record of each refactoring session: what changed, what was decided and why, what it bought, and what it touched. It is history, like the [error log](../error-log/README.md): it sets no convention. The rules a refactor follows stay in `docs/standards/` and `docs/adr/`.

When a report is required: [CLAUDE.md](../../CLAUDE.md#refactor-log-rule).

## Conventions

- **One report per session.** Name it `docs/refactor-log/YYYYMMDD-HHMM-<slug>.md`, from the time the session started, so parallel branches never collide. Get the time from the system clock (`date '+%Y%m%d-%H%M'`).
- **Reference, don't copy.** Link the spec, tickets, decision record, ADRs, error-log entries and commits by path or short SHA. The report states what they add up to.
- **Real numbers only.** Line counts from `git show --shortstat`, test results from a run in this session. Write "not run" or "not measured" rather than a guess.
- **Commit the report with the session's last commit**, or as `docs: log refactor <slug>`.
- Reports are history: do not rewrite an old one. When a later session finishes or reverts its work, that session's own report says so and links back.
- Never include secrets or personal data.

## Template

```markdown
# <Short title of the refactor>

- **Date:** <YYYY-MM-DD> (+07:00)
- **Branch:** `<branch>`
- **Type:** decision | implementation | both
- **Scope:** <modules or areas touched>
- **Source:** <the review, spec or ticket that started it, by path>
- **Commits:** <short SHAs with subjects, or "none (docs only)">

## Summary
<Two or three sentences: what changed and why, for a reader who reads nothing else.>

## Changes made
<What moved, merged, was deleted or added, grouped by area. Link tickets and commits.>

## Decisions and rationale
| Decision | Outcome | Reason | Recorded in |
|---|---|---|---|
| <the question> | change the code / change the standard / keep | <one line> | <standard, ADR or decision record> |

## Rejected alternatives
<What was considered and not done, with the reason, so it is not reopened by accident.>

## Benefits
<What is easier, safer or smaller now. Measurable where possible.>

## Impact
- **Behaviour and API:** <unchanged, or what changed>
- **Schema:** <none, or the migration>
- **Tests:** <added, moved, merged or deleted, each with the test that now covers it>
- **Standards and docs:** <files changed>
- **Risk:** <what could break and what guards it>

## Verification
<Commands run in this session and their result. What was not run.>

## Follow-ups
<Open work, each with its ticket or owner, or "none".>
```
