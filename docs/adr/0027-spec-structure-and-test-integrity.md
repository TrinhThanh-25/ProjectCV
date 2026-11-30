# ADR-0027: Feature specs carry priorities, non-functional requirements and an out-of-scope list; tests are never removed to go green

- Status: Accepted
- Date: 2026-11-30

## Context
Specs in `.scratch/<feature>/spec.md` listed user stories in themes with no order of importance, and nothing said whether a story could be built and tested alone. Non-functional requirements (rate limits, timing, retention, security properties) were scattered across stories and "Behaviour that needs care". Out of Scope existed by habit only. Separately, no rule stopped an agent or a developer from making `verify` green by deleting a failing test, adding `@Disabled`, or loosening an assertion. testing.md only required a failing test before a bug fix.

## Decision
- **Specs** follow [specs.md](../standards/specs.md): every user story has a priority (P1, P2 or P3) and an independent test, a spec has a "Non-Functional Requirements" section and an "Out of Scope" section.
- **Test integrity** is a mandatory rule in [testing.md](../standards/testing.md#test-integrity): a failing test is never made green by deleting it, skipping or disabling it, or weakening its assertions. If the test is wrong, the change says why and the user decides.
- `CLAUDE.md` links to both, and its "Done means" list gains the matching items.

This adds standards. It supersedes no earlier ADR.

## Rejected alternatives
- **Priority only on the feature, not the story:** a feature mixes must-have stories (log in) with nice-to-have ones (session list), and the split decides what ships first.
- **A priority tag on every story line in existing specs:** accounts-and-auth has 53 stories and email-verification-and-reset 39. Existing specs use a table per range of stories. New specs tag each story.
- **An automated check for removed tests:** a diff check for deleted `@Test` methods or new `@Disabled` is possible but not set up. The rule is *(review)* until it is.

## Consequences
- Existing specs get a priority table and a Non-Functional Requirements section in the same change.
- Reviewers reject a PR whose diff deletes or disables a test without a stated reason.
- Some P3 stories may be deliberately left unbuilt, and the spec records that.
