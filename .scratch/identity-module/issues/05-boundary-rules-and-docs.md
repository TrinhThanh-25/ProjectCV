# 05: Boundary rules and documentation

**What to build:** tests that keep the new structure from eroding, and the documentation that the earlier tickets did not already update. Covers stories 6 and 7 (P2).

**Blocked by:** 04

**Status:** needs-triage

Spec: [Identity module](../spec.md)

- [ ] `IdentityBoundariesTest` (unit test, ArchUnit) fails on: any class in `platform..` or `shared..` depending on `identity..` or `user..`; any class in `identity..` depending on `user..`; a domain-specific typed ID in `shared.id` (only `TypedId` may stay); `user..` using `identity..` outside its root package.
- [ ] `TableOwnershipTest` reads every `@Table` and `@CollectionTable` and checks the table name against the ownership map in `persistence.md`, failing for a table that is missing from the map or owned by another module.
- [ ] Each new rule is shown to fail on a deliberate violation (on a scratch branch or a bad fixture, as `ErrorCodeConventionTest` does), and the result is noted in this ticket.
- [ ] `architecture.md`: the module table and edges (including `review → identity` for the reviewer name, `order → user` for Address lookup), the ownership rule for typed IDs, and the list of named interfaces.
- [ ] `persistence.md`, `security.md`, `api.md`, `git.md` and `CONTEXT.md` checked against the new structure. A search for `identity` schema, `shared.id.UserId`, `shared.security`, `user::events` and the old module table rows finds nothing in `docs/standards/`, `CONTEXT.md`, the living specs and the new ADRs. History records are left out of the search and not edited: `docs/error-log/`, the frozen specs and the text of older ADRs.
- [ ] The draft ADRs from tickets 01–03 are final, number-ready and cross-linked. Each ADR they replace has its "Superseded by" line, and each they change in part (ADR-0005, ADR-0013, ADR-0019, ADR-0035 at least) stays `Accepted` with an `Amended by:` line (standards README, ADRs).
- [ ] The living specs that name moved classes or packages (`addresses`, `accounts-and-auth`) have their tests tables updated. The frozen specs (`email-verification-and-reset`, `google-sign-in`, `admin-user-management`) are records and stay as they are. The identity-module ADR maps their old package and class names to the new ones.
- [ ] `./mvnw spotless:apply`, then `./mvnw verify` green. `OpenApiDriftIT` green with no diff from this ticket. Coverage is not below the baseline.
- [ ] The spec's status is set to frozen, and what was left unrun, if anything, is stated.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 6 | `IdentityBoundariesTest`, `TableOwnershipTest` (both new) |
| Story 7 | the document search above, recorded in this ticket |
| NFR Security: `platform` and `shared` import no account type | `IdentityBoundariesTest` |
| NFR Behaviour: no test weakened | the baseline count in ticket 01 |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (unchanged) |

**Contended writes:** none.
