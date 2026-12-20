# 08: Drop architecture tests that repeat modules.verify()

**What to build:** each module edge is stated once, in `allowedDependencies` (ADR-0037).

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q9.

- [ ] Delete the rules in `IdentityBoundariesTest` that `modules.verify()` already checks; keep `shared.id holds only TypedId`.
- [ ] Delete the extra notification rule in `ModularityTest` if `allowedDependencies` covers it.
- [ ] Commit message lists each deleted rule and the `allowedDependencies` entry that covers it (test integrity).

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Edges still enforced | `ModularityTest` |
| `shared.id` holds only `TypedId` | `IdentityBoundariesTest` (kept rule) |
