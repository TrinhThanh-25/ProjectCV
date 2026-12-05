# Feature spec standards

Decision: [ADR-0027](../adr/0027-spec-structure-and-test-integrity.md). A feature's spec is `.scratch/<feature>/spec.md` (see [issue-tracker.md](../agents/issue-tracker.md)).

## Lifecycle

- A spec is living until its last ticket closes. Until then, a change to the feature updates the spec and the ticket in the same commit. *(review)*
- After the last ticket closes, the spec is frozen as a record. A later behaviour change updates the standards and `CONTEXT.md`, and gets a new spec if it is a feature of its own. *(review)*

## Required sections

A spec has these sections, in this order. *(review)*

1. Problem Statement
2. Solution
3. User Stories
4. Non-Functional Requirements
5. Implementation Decisions
6. Testing Decisions
7. Out of Scope
8. Issues
9. Further Notes

## User stories

- Every story has a priority and an independent test. *(review)*
  - **P1:** the feature is not usable without it. A P1 story alone is a viable slice.
  - **P2:** needed for a complete feature, but the feature works without it for a while.
  - **P3:** nice to have. It may ship later or never.
- **Independent test:** one sentence saying how this story is checked alone, without any story of lower priority built. *(review)*
- A story that can't be tested alone is split, or merged with the one it depends on. *(review)*
- Format for a new spec:

```markdown
12. [P1] As a User, I want …, so that ….
    - Independent test: <the request sent and the response or state checked>
```

- A spec that groups stories under a heading MAY give priority and independent test once per group in a table, if all stories in the group share them. The table lists the story numbers it covers.

## Non-functional requirements

Each item in "Non-Functional Requirements" is measurable or checkable and says how it is tested. *(review)* The section covers, where relevant:

- security (what a token or response must not reveal, what is hashed)
- limits (rate limits, sizes, attempts) and timing (expiry, lockout durations)
- performance, concurrency and retention
- observability (what is logged, and what must never be)

An area with no requirement is stated as "none", not left out. *(review)*

## Out of scope

- "Out of Scope" lists what the feature does not do, with the step or feature that owns it, or "rejected" with the reason. *(review)*
- A thing considered and rejected is listed, so it isn't reopened by accident. *(review)*

## Tickets

A spec's "Issues" section lists its tickets. Where ticket files live: [issue-tracker.md](../agents/issue-tracker.md).

- Tickets are cut so that each P1 story is covered before any P2 story. *(review)*
- Every ticket has a **Requirements → tests** table. One row per spec story, spec non-functional requirement and [required-test](testing.md#required-tests) row the ticket touches, with the name of the test that checks it. *(review; checked by the `ticket-review` skill and in code review)*

  ```markdown
  | Requirement | Test |
  |---|---|
  | Story 12 | `<TestClass>.<method>` |
  | NFR 3: <the limit> | `<TestClass>` |
  | Required test: secured endpoint, 401 | `<TestClass>.<method>` |
  ```
- Every ticket has a **Contended writes** line listing its contended write paths ([testing.md](testing.md#required-tests)), or "none". Each one has a row in the table. *(review)*
