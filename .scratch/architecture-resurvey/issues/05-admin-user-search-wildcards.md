# 05: Admin User search matches % and _ literally

**What to build:** `GET /api/v1/admin/users?q=` treats `%` and `_` as plain characters, checked by a test like the Shop and Product list tests already have.

**Blocked by:** None (can start immediately)

**Status:** done

Spec: [Architecture re-survey fixes](../spec.md), story 12.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R7 (no shared list helper until a fourth admin list).

- [x] Add the test (passed first time: escaping was already correct, so no bug fix and no error-log entry). If it fails, this ticket becomes a bug fix: watch it fail, fix the escaping, write an error-log entry.
- [x] `./mvnw verify` green.

**Contended writes:** none (read only).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 12: `_` is literal | new `AdminUserListIT.underscoreInQueryIsLiteral` |
| Story 12: `%` is literal | new `AdminUserListIT.percentInQueryIsLiteral` |
