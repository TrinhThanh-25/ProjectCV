## What and why

<!-- Link the spec or issue under .scratch/<feature>/ -->

## Checklist

<!-- Copied from CLAUDE.md "Done means". Change both together. -->

- [ ] `./mvnw verify` is green.
- [ ] New behaviour has the tests [testing.md](../docs/standards/testing.md#required-tests) requires, each named in the ticket's requirements → tests table ([specs.md](../docs/standards/specs.md#tickets)).
- [ ] No test was deleted, disabled or weakened to get green ([testing.md](../docs/standards/testing.md#test-integrity)).
- [ ] A feature spec and its tickets follow [specs.md](../docs/standards/specs.md).
- [ ] Schema changes ship as a new Flyway migration, and no migration on a shared branch was edited ([persistence.md](../docs/standards/persistence.md#migrations)).
- [ ] API changes include the regenerated committed OpenAPI spec ([api.md](../docs/standards/api.md#openapi-contract)).
- [ ] Domain terms match [CONTEXT.md](../CONTEXT.md).
- [ ] Every document the change invalidates is updated in the same commit, and a decision that passes the ADR test has an ADR ([standards README](../docs/standards/README.md)).
- [ ] Commit and PR titles follow [git.md](../docs/standards/git.md#commits-and-pr-titles).
- [ ] A refactoring session added its report to `docs/refactor-log/` ([the refactor-log README](../docs/refactor-log/README.md)).

## Deviations from SHOULD rules

<!-- State any SHOULD the change does not follow, and why. Delete if none. -->
