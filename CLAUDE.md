# Multi-vendor marketplace backend

This repository is a Spring Boot 4.x / Java 25 / Maven modular monolith (Spring Modulith) for a multi-vendor e-commerce marketplace. It runs on PostgreSQL and S3, and is built to deploy with Docker Compose on one AWS VM (not deployed yet).

## Where conventions come from

- The rules are in `docs/standards/` and `docs/adr/`. Domain terms are in [CONTEXT.md](CONTEXT.md).
- Code is not a source of conventions. Where code and a standard disagree, the standard wins and that code is legacy. Change legacy code only as far as the task needs. Migrating it waits until the user asks.
- `docs/api/openapi.yaml` is generated, `docs/error-log/` and `docs/refactor-log/` are history records, and `docs/runbooks/` holds operator procedures. None of them sets conventions.

How to read the standards:
- Every rule is mandatory unless it says **SHOULD** (a recommendation: state a deviation in the PR description) or **MAY** (allowed, not required).
- Enforcement tags state what is true today:
  - *(auto: <check>)*: the named test, rule or plugin fails the build
  - *(config: <where>)*: set in the named configuration
  - *(review)*: no check exists, so a human checks it. These are the rules most often missed: check them yourself.
- A `## Planned` section is design intent for something not built yet. It binds nothing until the commit that builds it moves the rule up.

## Read before you act

| Read | Before you… |
|---|---|
| [CONTEXT.md](CONTEXT.md) | name a class, endpoint, table, event or error code, or write a spec |
| [open-decisions.md](docs/standards/open-decisions.md) | implement anything touching an open `OD-NN` item. Stop and ask instead of choosing. |
| [architecture.md](docs/standards/architecture.md) | create or move a class or package, add a module or a dependency between modules, publish or handle an event, add a cache |
| [api.md](docs/standards/api.md) | add or change an endpoint, DTO, status code, error response, or pagination |
| [persistence.md](docs/standards/persistence.md) | write a migration, entity, repository, or query |
| [security.md](docs/standards/security.md) | touch authentication, passwords, roles or ownership checks, rate limits, uploads, the MoMo webhook, secrets, or logging of user data |
| [transactions.md](docs/standards/transactions.md) | place `@Transactional`, call an external service, write an event listener, or change checkout |
| [concurrency.md](docs/standards/concurrency.md) | write to stock, vouchers, order status, payments or a User's credentials; add a scheduled job or an idempotent endpoint |
| [testing.md](docs/standards/testing.md) | write any test. Every change needs one. Never make a test pass by deleting, skipping or weakening it. |
| [specs.md](docs/standards/specs.md) | write or change a feature spec or ticket in `.scratch/` |
| [code-quality.md](docs/standards/code-quality.md) | use Lombok, map to a DTO, use `Optional` or nullness annotations, log, write Javadoc, or fix a formatting or analyser failure |
| [git.md](docs/standards/git.md) | branch, commit, open a PR, or start parallel work |
| [delivery.md](docs/standards/delivery.md) | change CI workflows, the Dockerfile, Compose, profiles, configuration properties, or deployment |
| [standards README](docs/standards/README.md) | change a standard or write an ADR |
| [error-log README](docs/error-log/README.md) | write an error-log entry |
| [refactor-log README](docs/refactor-log/README.md) | write a refactor-log report |

## Agent rules

- Ask before adding a Maven dependency or plugin.
- When a spec or ticket contradicts a standard, stop and ask. Don't pick one.
- Read the time from the injected `Clock`. Never call a no-argument `now()`.

## Commands

Run from the repository root. Use `./mvnw` in bash and `.\mvnw.cmd` in PowerShell. `./mvnw` needs JDK 25: set `JAVA_HOME` to it if `java -version` shows another version.

| Command | Purpose |
|---|---|
| `./mvnw spotless:apply` | format the code |
| `./mvnw test` | `*Test` classes only: unit and architecture tests (fast) |
| `./mvnw -Dtest=<ClassTest> test` | run one unit test class |
| `./mvnw -Dit.test=<ClassIT> verify` | run one integration test class (the unit tests run too) |
| `./mvnw verify` | the full gate: compile with analysers, all `*Test` and `*IT` classes, coverage, OpenAPI drift |
| `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` | regenerate the committed spec `docs/api/openapi.yaml` after an API change |

Which suffix a test gets: [testing.md](docs/standards/testing.md#unit-vs-integration-split).

## Feedback loop

1. **Bug fix:** write a test that reproduces the bug and watch it fail before touching the fix.
2. **After each edit:** run the affected test class. Run `./mvnw test` before moving to the next step.
3. **Before reporting done:** run `spotless:apply`, then `verify`.

## Done means

This is the PR checklist. `.github/pull_request_template.md` copies it: change both together.

- [ ] `./mvnw verify` is green.
- [ ] New behaviour has the tests [testing.md](docs/standards/testing.md#required-tests) requires, each named in the ticket's requirements → tests table ([specs.md](docs/standards/specs.md#tickets)).
- [ ] No test was deleted, disabled or weakened to get green ([testing.md](docs/standards/testing.md#test-integrity)).
- [ ] A feature spec and its tickets follow [specs.md](docs/standards/specs.md).
- [ ] Schema changes ship as a new Flyway migration, and no migration on a shared branch was edited ([persistence.md](docs/standards/persistence.md#migrations)).
- [ ] API changes include the regenerated committed OpenAPI spec ([api.md](docs/standards/api.md#openapi-contract)).
- [ ] Domain terms match [CONTEXT.md](CONTEXT.md).
- [ ] Every document the change invalidates is updated in the same commit, and a decision that passes the ADR test has an ADR ([standards README](docs/standards/README.md)).
- [ ] Commit and PR titles follow [git.md](docs/standards/git.md#commits-and-pr-titles).
- [ ] A refactoring session added its report to `docs/refactor-log/` ([the refactor-log README](docs/refactor-log/README.md)).

## Error log rule

The user keeps a permanent record of development errors in [docs/error-log/](docs/error-log/README.md). Naming, templates and the index: [the error-log README](docs/error-log/README.md).

Create an entry in the same turn whenever:
- **a real failure is dealt with:** a failing build, test or migration, a runtime exception, a bug that reached a merged branch, or a wrong design that had to be reverted.
- **a review finds a verified error:** a standards violation, a spec gap, a concurrency or security defect, a test-integrity breach, or documentation drift that is a real defect, confirmed by a second look or a failing test. This applies to every review step (the `code-review` skill and its sub-agents, `/code-review`, `/security-review`, `/simplify`, any review of a branch, PR or commit range): one entry per distinct error, before the findings are reported. Unverified findings are reported, not logged.
- **the user asks** to record one.

Style nits, non-blocking smells and typos fixed within seconds are not logged. Never include secrets or personal data. Commit the entry with its fix, or as `docs(<module>): log error <name>`.

## Refactor log rule

A refactoring session adds one report to [docs/refactor-log/](docs/refactor-log/README.md) before it ends: the changes made, the decisions and their reasons, the rejected alternatives, the benefits, the impact and the verification. A refactoring session is any session that commits a `refactor` change, or that decides, specs or tickets one (an architecture review, a refactor spec). Template and naming: [the refactor-log README](docs/refactor-log/README.md).

## Agent skills

- **Issue tracker:** issues and specs are local markdown under `.scratch/<feature>/`. See `docs/agents/issue-tracker.md`.
- **Triage labels:** the default five roles (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix). See `docs/agents/triage-labels.md`.
- **Domain docs:** single context, one `CONTEXT.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
