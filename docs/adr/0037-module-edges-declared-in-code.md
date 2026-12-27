# ADR-0037: Module dependency edges are declared in code, not one ADR per edge

- Status: Accepted
- Amended by: draft ADR "A module's public types live in named-interface folders" (edges name named interfaces)
- Amended by: draft ADR "Identity owns accounts and the access token" (new edges)
- Date: 2026-12-04
- Supersedes: the architecture.md rule "adding a module or a dependency edge MUST be recorded in a new ADR". ADR-0022, ADR-0025 and ADR-0033 stay as the record of the edges they added.

## Context
architecture.md's module table says which modules each module may depend on, and every new edge needed its own ADR. ADR-0022, 0025 and 0033 exist only to add edges. Nothing checks the table: every `@ApplicationModule` in `package-info.java` is bare, so `ModularityTest` proves only that the graph is acyclic and that no module reaches another's `internal` package. A new `media → user` or `user → notification` import would pass the build.

## Decision
- Each built module declares its allowed edges with `@ApplicationModule(allowedDependencies = …)` in its `package-info.java`. That declaration is the source of truth, and the existing `ModularityTest` (`ApplicationModules.verify()`) fails the build on an undeclared edge.
- architecture.md's module table mirrors the declarations for readers, with a one-line rationale per edge. A new edge changes both in one commit.
- `shared` is `OPEN` and needs no declaration. A planned module gets its declaration in the commit that creates it. `user → media` is declared when the avatar code needs it.
- A new edge needs an ADR only when it is a real design choice ([ADR-0036](0036-documentation-governance.md)).

## Rejected alternatives
- **Keep one ADR per edge, add the declarations as well:** the same enforcement, plus ADR overhead for one-line decisions.
- **Generate the check from the markdown table:** a test that parses architecture.md is brittle and clever for five modules.
- **Keep the edges review-only:** leaves the strongest gap the audit found open.

## Consequences
- Until the declarations land (engineering-foundation Phase 4), the table is the source and edges are checked in review.
- The table and the declarations can disagree. Review catches it, because both change in the same diff.
