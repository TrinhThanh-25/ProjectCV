# 01: Fix the two verified test breaks

**What to build:** remove the `@Disabled` integration test and the `Thread.sleep` wait that break testing.md.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q1.

- [ ] Record the 2026-12-19 decision (a late, replaced or used event still sends its email, so NTF-24..32 are not required) in the spec that owns those emails, following specs.md#lifecycle for a delivered spec.
- [ ] Delete `notification/internal/service/StaleEmailSuppressionIT.java`; the commit message cites the decision.
- [ ] `UserLockApiIT:95`: replace `Thread.sleep` with `MethodGate.awaitBlockedOnLock`.
- [ ] Update error-log entries `20261219-2131-…` and `20261219-2132-…` to resolved.

**Contended writes:** none (the lock test already exists; only its wait changes).

## Requirements → tests

| Requirement | Test |
|---|---|
| testing.md: no `Thread.sleep` | `UserLockApiIT` (waits on the lock) |
| testing.md: no `@Disabled` | none left: `grep -r @Disabled src/test` is empty |
