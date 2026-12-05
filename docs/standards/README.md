# Standards

The rules for this repository. How to read them (SHOULD and MAY, enforcement tags, `## Planned`): [CLAUDE.md](../../CLAUDE.md#where-conventions-come-from). Decision: [ADR-0036](../adr/0036-documentation-governance.md).

## Writing a standard

- One rule per bullet, with at most one clause of reason. The rationale lives in the linked ADR. *(review)*
- An example only where the rule is ambiguous without one. *(review)*
- A rule is mandatory without the word MUST. Only a recommendation (**SHOULD**) or a permission (**MAY**) is marked. *(review)*
- A new or changed rule gets the tag that is true at that commit: `(auto: <check>)` names a check that exists, `(config: <where>)` a setting that exists, otherwise `(review)`. *(review)*
- A rule about something not built yet goes under the standard's `## Planned` heading, the last section. The commit that builds the thing moves the rule up and gives it its real tag. *(review)*
- A feature's values (lifetimes, limits, counts) live in the standard that owns the topic, not only in the feature spec, which freezes once delivered ([specs.md](specs.md#lifecycle)). *(review)*

## Changing a standard

- **ADR test.** Write an ADR only when all three hold: the decision is hard to reverse, it would surprise a reader without context, and it came from a real trade-off. Otherwise edit the standard directly, and the commit message gives the reason ([ADR-0036](../adr/0036-documentation-governance.md)). *(review)*
- **One commit per decision.** The commit that makes a decision updates every document it invalidates: the standard, the ADR it changes, `CONTEXT.md`, the spec and the ticket. *(review)*

## ADRs

- **Format:** `docs/adr/NNNN-<slug>.md` with a title line `# ADR-NNNN: <decision>`, then `Status`, `Date`, and the sections Context, Decision, Rejected alternatives, and Consequences when there are any. *(review)*
- **Status:** `Accepted`, or `Superseded by ADR-NNNN` when a later ADR replaces it. An ADR that a later one changes in part stays `Accepted` and gets an `Amended by: ADR-NNNN (<what>)` line. The new ADR names what it supersedes or amends. *(review)*
- **History:** an accepted ADR's text is not rewritten. A small amendment or a correction is a dated `## Note` at the end, announced by an `Amended: <date>` line under the status. *(review)*
- **Numbering:** see [git.md](git.md#parallel-work).
