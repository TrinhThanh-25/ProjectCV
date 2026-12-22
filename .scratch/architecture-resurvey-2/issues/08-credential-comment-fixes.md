# 08: Credential lock-order comments

**What to build:** comments only. `GoogleAccountService.linkExisting` states one lock order, the one the code takes (Reset token and Pending email rows, then the User row), and `AccountService.changePassword`'s broken comment wrap is rejoined.

**Blocked by:** 02, 03 (same methods)

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), story 12.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S4b.

- [ ] Remove the contradicting "The User row first" comment in `linkExisting`.
- [ ] Rejoin the wrap in `changePassword`.
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 12: comments match concurrency.md | review |
