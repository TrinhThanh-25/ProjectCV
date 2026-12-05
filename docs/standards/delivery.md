# Delivery standards (CI/CD, environments, operations)

Rationale: [ADR-0010](../adr/0010-single-vm-docker-compose-deployment.md).

## Repository

Rationale: [ADR-0021](../adr/0021-public-repository-with-private-legacy-refs.md), [ADR-0038](../adr/0038-quality-gate-stack.md).

- The GitHub repository is public, a GitHub setting the repository can't show. *(review)*
- The legacy snapshot (`legacy/reference`, tag `legacy-snapshot`) lives in a separate private repository, never on this one's `origin`. *(review)*
- Never push with `--mirror`. *(review)*
- Commits use a GitHub `noreply` email. *(review)*

## PR pipeline (GitHub Actions)

`.github/workflows/pr.yml` runs these checks on every PR. The intended branch protection requires all eight ([git.md](git.md#branching)).

| # | Check | Defined in |
|---|---|---|
| 1 | `spotless:check`, compile with Error Prone and NullAway (`-Werror`), SpotBugs | [code-quality.md](code-quality.md) |
| 2 | `*Test` classes (Surefire): unit and architecture | [testing.md](testing.md#unit-vs-integration-split) |
| 3 | `*IT` classes (Failsafe): module integration, persistence, API, end-to-end, concurrency (Testcontainers on the runner) | [testing.md](testing.md#unit-vs-integration-split) |
| 4 | JaCoCo coverage gate | [testing.md](testing.md#gates) |
| 5 | OpenAPI drift check | [api.md](api.md#openapi-contract) |
| 6 | Flyway migrate and validate on a fresh PostgreSQL | [persistence.md](persistence.md#migrations) |
| 7 | gitleaks, dependency review, Trivy filesystem scan | [security.md](security.md#secrets) |
| 8 | commitlint on the PR title | [git.md](git.md#commits-and-pr-titles) |

Nightly: PIT mutation testing, for information (`nightly-pit.yml`, [testing.md](testing.md#gates)).

## Runtime

- PostgreSQL 18 runs in Docker Compose, not RDS. *(review)*
- Local Compose and Testcontainers use the same pinned `postgres:18.x` image. *(auto: `PostgresImagePinTest`)*
- A Problem Details response carries `traceId` when the request has a trace ID in the MDC key `traceId`, and omits it otherwise. Nothing fills that key yet ([Planned](#planned)). *(auto: `ProblemDetailsAdviceTest`)*

## Environments

| Profile | Purpose |
|---|---|
| `local` | Docker Compose (`compose.yaml`) with Postgres, MinIO (Chainguard image pinned by digest, [ADR-0032](../adr/0032-minio-from-chainguard-pinned-by-digest.md)) and Mailpit |
| `test` | Testcontainers |
| `prod` | The AWS VM (`application-prod.yml`) |

- Configuration is `application.yml` plus environment variables. *(review)*
- No committed profile file holds secrets. *(auto: gitleaks)*
- Every custom configuration property sits under `marketplace.`, bound by a `*Properties` class in the owning module's `config` package. *(review)*

## Planned

None of this is built yet. Each rule moves up in the commit that builds it.

- **CI:** the dormant SonarQube Cloud step in check 4 is removed ([ADR-0038](../adr/0038-quality-gate-stack.md)). A Maven Enforcer `requireJavaVersion` rule fails the build on a JDK other than 25.
- **Dockerfile:** multi-stage, built on an Eclipse Temurin 25 JRE base. Layered jar, non-root user, `-XX:MaxRAMPercentage=75`, `--enable-native-access=ALL-UNNAMED`. The runtime stage installs `libvips42t64` for image processing ([ADR-0031](../adr/0031-libvips-through-vips-ffm-for-image-processing.md)).
- **Image scan:** Trivy scans the image before push.
- **Registry:** images are pushed to Amazon ECR. Merges to `main` build and push an image tagged with the commit SHA and do not deploy. Release images are tagged with both the SemVer version and the commit SHA.
- **Deploy trigger:** only a release-please tag deploys to production, after manual approval in the GitHub Environment `production`. There is no staging VM.
- **Deploy mechanism:**
  - GitHub Actions authenticates to AWS through OIDC, so there are no long-lived AWS keys.
  - It runs the deploy through SSM Run Command, so there is no SSH and port 22 stays closed.
  - On the VM: pull the image tag, render `.env` from SSM Parameter Store, run `docker compose up -d`.
- **Health gate:** the deploy verifies `/actuator/health` (liveness and readiness, on the management port) and rolls back to the previous tag automatically on failure.
- **Migrations in production:** Flyway runs on application startup, which is safe with a single instance. From the first production deploy, migrations follow expand/contract ([persistence.md](persistence.md#planned)).
- **Reverse proxy:** Caddy handles TLS and edge rate limits, see [security.md](security.md#planned).
- **Backups:** a nightly `pg_dump` to S3, kept for 14 days. The restore procedure is documented in a runbook and tested.
- **Logs:** structured JSON (`logging.structured.format.console=ecs`), shipped to CloudWatch Logs through the Docker `awslogs` driver.
- **Tracing:** Micrometer Tracing (OpenTelemetry), so every log line carries `traceId` and every Problem Details response carries it, with a test that requires the field on every error response.
- **Metrics:** Prometheus metrics are exposed on the management port. No metrics backend for now.
- **Local MoMo sandbox** in the `local` profile.
- **Demo data seeder:** fills the planning dataset (1,500 products, 4,500 variants, 1,000 users, 5,000 orders) under a separate `demo` profile, run as `local,demo`, so a plain `local` start seeds nothing. It never runs in `prod` ([ADR-0015](../adr/0015-demo-seeder-module.md)).
- **Production email:** Amazon SES over SMTP, through the existing `spring-mail` setup, since it is in the same AWS account. Mailpit stays the `local` sender.
