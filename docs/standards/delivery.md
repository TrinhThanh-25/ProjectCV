# Delivery standards (CI/CD, environments, operations)

Rationale: [ADR-0010](../adr/0010-single-vm-docker-compose-deployment.md).

## Repository

Rationale: [ADR-0021](../adr/0021-public-repository-with-private-legacy-refs.md).

- The GitHub repository is public, which SonarQube Cloud's free tier (check 4) requires. *(config)*
- The legacy snapshot (`legacy/reference`, tag `legacy-snapshot`) lives in a separate private repository, never on this one's `origin`. *(review)*
- Never push with `--mirror`. Commits use a GitHub `noreply` email. *(review)*

## PR pipeline (GitHub Actions)

All eight checks are required for merge.

| # | Check | Defined in |
|---|---|---|
| 1 | `spotless:check`, plus compile with Error Prone and NullAway (`-Werror`) | [code-quality.md](code-quality.md) |
| 2 | `*Test` classes (Surefire): unit and architecture | [testing.md](testing.md#unit-vs-integration-split) |
| 3 | `*IT` classes (Failsafe): module integration, persistence, API, end-to-end, concurrency (Testcontainers on the runner) | [testing.md](testing.md#unit-vs-integration-split) |
| 4 | JaCoCo gate plus SonarQube Cloud quality gate | [testing.md](testing.md#gates), [code-quality.md](code-quality.md) |
| 5 | OpenAPI drift check | [api.md](api.md#openapi-contract) |
| 6 | Flyway validate against a fresh Postgres | [persistence.md](persistence.md#migrations) |
| 7 | gitleaks, Dependabot alerts, Trivy filesystem scan | [security.md](security.md#secrets) |
| 8 | commitlint on the PR title | [git.md](git.md) |

Nightly: PIT mutation testing ([testing.md](testing.md#gates)).

## Image

- **Dockerfile:** multi-stage, built on an Eclipse Temurin 25 JRE base. Layered jar, non-root user, `-XX:MaxRAMPercentage=75`, `--enable-native-access=ALL-UNNAMED`. The runtime stage installs `libvips42t64` for image processing ([ADR-0031](../adr/0031-libvips-through-vips-ffm-for-image-processing.md)).
- **Scan:** Trivy scans the image before push.
- **Registry:** images are pushed to Amazon ECR.
- **Tags:**
  - Merges to `main` build and push an image tagged with the commit SHA. They do not deploy.
  - Release images are tagged with both the SemVer version and the commit SHA.

## Deploy

- **Trigger:** only a release-please tag deploys to production, after manual approval in the GitHub Environment `production`. There is no staging VM.
- **Mechanism:**
  - GitHub Actions authenticates to AWS through OIDC, so there are no long-lived AWS keys.
  - It runs the deploy through SSM Run Command, so there is no SSH and port 22 stays closed.
  - On the VM: pull the image tag, render `.env` from SSM Parameter Store, run `docker compose up -d`.
- **Health gate:** the deploy verifies `/actuator/health` (liveness and readiness, on the management port) and rolls back to the previous tag automatically on failure.
- **Migrations:** Flyway runs on application startup (safe, because there is a single instance). Migrations follow expand/contract, see [persistence.md](persistence.md#migrations).

## Runtime

- **Reverse proxy:** Caddy handles TLS and edge rate limits, see [security.md](security.md#transport-and-exposure).
- **Database:** PostgreSQL 18 runs in Docker Compose, not RDS. Local Compose, Testcontainers and production use the same pinned `postgres:18.x` image.
- **Backups:** a nightly `pg_dump` to S3, kept for 14 days. The restore procedure is documented in a runbook and tested.
- **Logs:** structured JSON (`logging.structured.format.console=ecs`), shipped to CloudWatch Logs through the Docker `awslogs` driver.
- **Tracing:** Micrometer Tracing (OpenTelemetry). Every log line and every Problem Details response carries `traceId`.
- **Metrics:** Prometheus metrics are exposed on the management port. No metrics backend for now.

## Environments

| Profile | Purpose |
|---|---|
| `local` | Docker Compose with Postgres, MinIO (Chainguard image pinned by digest, [ADR-0032](../adr/0032-minio-from-chainguard-pinned-by-digest.md)), Mailpit, and the MoMo sandbox |
| `test` | Testcontainers |
| `prod` | The AWS VM |

- **Configuration:** `application.yml` plus environment variables. No committed profile file holds secrets.
- **Demo data seeder:** fills the planning dataset (1,500 products, 4,500 variants, 1,000 users, 5,000 orders). It never runs in `prod`. Which profile activates it is still open, see [open-decisions.md](open-decisions.md).
- **Time zone:** data is stored in UTC. Clients display `Asia/Ho_Chi_Minh`.
