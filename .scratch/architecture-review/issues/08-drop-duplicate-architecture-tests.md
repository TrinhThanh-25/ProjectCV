# 08: Drop architecture tests that repeat modules.verify()

**What to build:** each module edge is stated once, in `allowedDependencies` (ADR-0037).

**Blocked by:** None (can start immediately).

**Status:** done

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q9.

- [x] Delete the rules in `IdentityBoundariesTest` that `modules.verify()` already checks; keep `shared.id holds only TypedId`.
- [x] Delete the extra notification rule in `ModularityTest` if `allowedDependencies` covers it.
- [x] Commit message lists each deleted rule and the `allowedDependencies` entry that covers it (test integrity).

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Edges still enforced | `ModularityTest` |
| `shared.id` holds only `TypedId` | `IdentityBoundariesTest` (kept rule) |

## Deleted rules and what covers them

| Deleted | Covered by (`allowedDependencies`) |
|---|---|
| `platformAndSharedKnowNoAccountType` | `platform` allows only `shared`; `shared` is OPEN with no edges |
| `identityKnowsNoUser` | `identity` allows `shared`, `platform::api` |
| `userUsesOnlyThePublicSideOfIdentity` | `user` allows only `identity::api`, `::id`, `::profile` |
| `onlyUserCallsProfileApi` | only `user` lists `identity::profile` |
| `ModularityTest.notificationDependsOnIdentityEventsOnly` | `notification` allows `identity::event`, `identity::id` |
| the `*RuleBites` tests of the four rules and `theGuardedPackagesAreNotEmpty` | they only guarded the deleted rules |
