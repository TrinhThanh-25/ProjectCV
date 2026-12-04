# Standards

The rules for this repository. How to read them (MUST, SHOULD, enforcement tags, `## Planned`) and which code and docs are legacy: [CLAUDE.md](../../CLAUDE.md#where-conventions-come-from). Decision: [ADR-0036](../adr/0036-documentation-governance.md).

## Changing a standard

- **ADR or amendment.** Write an ADR in `docs/adr/` when the decision has a real rejected alternative or a lasting trade-off. A small amendment (a renamed code, a value, a module edge with its one-line rationale) edits the standard directly, and the commit message gives the reason. *(review)*
- **One commit per decision.** The commit that makes a decision updates every document it invalidates: the standard, the ADR it changes, `CONTEXT.md`, the spec and the ticket. *(review)*
- **Tags.** A new or changed rule gets the tag that is true at that commit: `(auto: <check>)` names a check that exists, `(config)` a setting that exists, otherwise `(review)`. *(review)*
- **Planned rules.** A rule about something not built yet goes under the standard's `## Planned` heading. The commit that builds the thing moves the rule up and gives it its real tag. *(review)*
- **Open decisions.** Before deciding anything listed in [open-decisions.md](open-decisions.md), ask the user. *(review)*

## ADRs

- **Format:** `docs/adr/NNNN-<slug>.md` with a title line `# ADR-NNNN: <decision>`, then `Status`, `Date`, and the sections Context, Decision, Rejected alternatives, and Consequences when there are any. *(review)*
- **Status:** `Accepted`, or `Superseded by ADR-NNNN` when a later ADR replaces it. An ADR that a later one changes in part stays `Accepted` and gets an `Amended by: ADR-NNNN (<what>)` line. The new ADR names what it supersedes or amends. *(review)*
- **History:** an accepted ADR's text is not rewritten. A small amendment or a correction (a broken link, a renamed term) is a dated `## Note` at the end, announced by an `Amended: <date>` line under the status. *(review)*
- **Numbering:** see [git.md](git.md#parallel-work).
