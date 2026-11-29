# Multi-vendor marketplace backend

This repository is a Spring Boot 4.x / Java 25 / Maven modular monolith (Spring Modulith) for a multi-vendor e-commerce marketplace. It runs on PostgreSQL and S3, deployed with Docker Compose on one AWS VM.

## Where conventions come from

The rules for this repository are in `docs/standards/` and `docs/adr/`. The existing code in `src/`, and the other docs in `docs/` (everything outside `docs/standards/`, `docs/adr/` and `docs/agents/`), predate those standards and are **legacy**: they are not a source of conventions. Where they conflict with the standards, the standards win. Migrating legacy code to the standards is deferred until the user asks for it. Until then, change legacy code only as far as the task needs.

How to read the standards:
- **MUST / MUST NOT** and unmarked rules are mandatory.
- **SHOULD** is a recommendation. A deviation is stated in the PR description.
- Enforcement tags:
  - *(auto: …)*: an automated check
  - *(config)*: set once in configuration
  - *(review)*: checked in review
- None of the automated checks are configured yet. Until each tool is set up, follow the rule and treat it as *(review)*.

## Read before you act

| Read | Before you… |
|---|---|
| [docs/standards/open-decisions.md](docs/standards/open-decisions.md) | implement anything touching a listed item. Stop and ask instead of choosing. |
| [docs/standards/architecture.md](docs/standards/architecture.md) | create or move a class or package, add a module or a dependency between modules, publish or handle an event, add a cache |
| [docs/standards/api.md](docs/standards/api.md) | add or change an endpoint, DTO, error response, or pagination |
| [docs/standards/persistence.md](docs/standards/persistence.md) | write a migration, entity, repository, or query |
| [docs/standards/security.md](docs/standards/security.md) | touch authentication, roles or ownership checks, uploads, the MoMo webhook, secrets, or logging of user data |
| [docs/standards/transactions.md](docs/standards/transactions.md) | place `@Transactional`, call an external service, or change checkout |
| [docs/standards/concurrency.md](docs/standards/concurrency.md) | write to stock, vouchers, order status, or payments; add a scheduled job or an idempotent endpoint |
| [docs/standards/testing.md](docs/standards/testing.md) | write any test. Every change needs one. |
| [docs/standards/code-quality.md](docs/standards/code-quality.md) | use Lombok, MapStruct, or nullness annotations, or fix a formatting or analyser failure |
| [docs/standards/git.md](docs/standards/git.md) | branch, commit, or open a PR |
| [docs/standards/delivery.md](docs/standards/delivery.md) | change CI workflows, the Dockerfile, Compose, profiles, configuration, or deployment |

Changing any standard requires a new ADR in `docs/adr/` that supersedes the old decision. Update the standard in the same change.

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

- [ ] `./mvnw verify` is green.
- [ ] New behaviour has the tests [testing.md](docs/standards/testing.md#required-tests) requires.
- [ ] Schema changes ship as a new expand/contract Flyway migration. Merged migrations are untouched.
- [ ] API changes include the regenerated committed OpenAPI spec.
- [ ] Domain terms match [CONTEXT.md](CONTEXT.md).
- [ ] Architectural decisions have an ADR.
- [ ] Commit and PR titles are Conventional Commits with the module as scope.

## Agent skills

### Issue tracker

Issues and specs live as local markdown under `.scratch/<feature>/`. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `CONTEXT.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
