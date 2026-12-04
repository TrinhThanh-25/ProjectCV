# Multi-vendor marketplace backend

This repository is a Spring Boot 4.x / Java 25 / Maven modular monolith (Spring Modulith) for a multi-vendor e-commerce marketplace. It runs on PostgreSQL and S3, deployed with Docker Compose on one AWS VM.

## Where conventions come from

The rules for this repository are in `docs/standards/` and `docs/adr/`. The existing code in `src/`, and the other docs in `docs/` (everything outside `docs/standards/`, `docs/adr/` and `docs/agents/`), predate those standards and are **legacy**: they are not a source of conventions. Where they conflict with the standards, the standards win. Migrating legacy code to the standards is deferred until the user asks for it. Until then, change legacy code only as far as the task needs.

How to read the standards:
- **MUST / MUST NOT** and unmarked rules are mandatory.
- **SHOULD** is a recommendation. A deviation is stated in the PR description.
- Enforcement tags state what is true today:
  - *(auto: <check>)*: the named test, rule or plugin fails the build
  - *(config: <where>)*: set in the named configuration
  - *(review)*: no check exists; a human checks it in review
- The checks that exist are binding. *(review)* rules are the ones most often missed: check them yourself.
- A `## Planned` section is design intent for something not built yet. It binds nothing until the commit that builds it moves the rule up.

## Read before you act

| Read | Before you… |
|---|---|
| [docs/standards/open-decisions.md](docs/standards/open-decisions.md) | implement anything touching an open `OD-NN` item. Stop and ask instead of choosing. |
| [docs/standards/architecture.md](docs/standards/architecture.md) | create or move a class or package, add a module or a dependency between modules, publish or handle an event, add a cache |
| [docs/standards/api.md](docs/standards/api.md) | add or change an endpoint, DTO, error response, or pagination |
| [docs/standards/persistence.md](docs/standards/persistence.md) | write a migration, entity, repository, or query |
| [docs/standards/security.md](docs/standards/security.md) | touch authentication, roles or ownership checks, uploads, the MoMo webhook, secrets, or logging of user data |
| [docs/standards/transactions.md](docs/standards/transactions.md) | place `@Transactional`, call an external service, or change checkout |
| [docs/standards/concurrency.md](docs/standards/concurrency.md) | write to stock, vouchers, order status, or payments; add a scheduled job or an idempotent endpoint |
| [docs/standards/testing.md](docs/standards/testing.md) | write any test. Every change needs one. Never make a test pass by deleting, skipping or weakening it. |
| [docs/standards/specs.md](docs/standards/specs.md) | write or change a feature spec or ticket in `.scratch/` |
| [docs/standards/code-quality.md](docs/standards/code-quality.md) | use Lombok, map to a DTO, use nullness annotations, or fix a formatting or analyser failure |
| [docs/standards/git.md](docs/standards/git.md) | branch, commit, open a PR, or start parallel work |
| [docs/standards/README.md](docs/standards/README.md) | change a standard or write an ADR |
| [docs/standards/delivery.md](docs/standards/delivery.md) | change CI workflows, the Dockerfile, Compose, profiles, configuration, or deployment |

## Commands

Run from the repository root. Use `./mvnw` in bash and `.\mvnw.cmd` in PowerShell.

| Command | Purpose |
|---|---|
| `./mvnw spotless:apply` | format the code |
| `./mvnw test` | `*Test` classes only: unit and architecture tests (fast) |
| `./mvnw -Dtest=<ClassTest> test` | run one unit test class |
| `./mvnw -Dit.test=<ClassIT> verify` | run one integration test class (the unit tests run too) |
| `./mvnw verify` | the full gate: compile with analysers, all `*Test` and `*IT` classes, coverage, OpenAPI drift |
| `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` | regenerate the committed spec `docs/api/openapi.yaml` after an API change |

Which suffix a test gets is defined in [testing.md](docs/standards/testing.md#unit-vs-integration-split).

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
- [ ] Schema changes ship as a new expand/contract Flyway migration ([persistence.md](docs/standards/persistence.md#migrations)).
- [ ] API changes include the regenerated committed OpenAPI spec ([api.md](docs/standards/api.md#openapi-contract)).
- [ ] Domain terms match [CONTEXT.md](CONTEXT.md).
- [ ] Every document the change invalidates is updated in the same commit; decisions with a real rejected alternative have an ADR ([docs/standards/README.md](docs/standards/README.md)).
- [ ] Commit and PR titles follow [git.md](docs/standards/git.md#commits-and-pr-titles).

## Error log rule

The user keeps a permanent record of development errors in [docs/error-log/](docs/error-log/README.md), to re-read later. How to name, fill and index an entry: [the error-log README](docs/error-log/README.md).

Create an entry in the same turn whenever:
- **a real failure is dealt with:** a failing build, test or migration, a runtime exception, a bug that reached a merged branch, or a wrong design that had to be reverted.
- **a review finds an error:** a standards violation, a spec gap, a concurrency or security defect, a test-integrity breach, or documentation drift that is a real defect. Every review step logs (the `code-review` skill and its sub-agents, `/code-review`, `/security-review`, `/simplify`, any review of a branch, PR or commit range), one entry per distinct error, before the findings are reported.
- **the user asks** to record one.

Which template an entry uses is in the README. Style nits, non-blocking code smells and typos fixed within seconds are reported, not logged. An entry whose fix is not done yet has `Status: open`; when it is fixed, set the Status line and append an `## Update <date>` section. Never include secrets or personal data. Commit the entry with the fix, or as `docs(<module>): log error <name>`.

## Agent skills

### Issue tracker

Issues and specs live as local markdown under `.scratch/<feature>/`. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `CONTEXT.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
