# ADR-0010: Single AWS VM with Docker Compose, deployed via OIDC + SSM

- Status: Accepted
- Date: 2026-11-29

## Context
The project runs at demo scale with a solo maintainer, and wants a production-like but affordable deployment.

## Decision
- The application, PostgreSQL and Caddy run in Docker Compose on one EC2 VM.
- Images are pushed to ECR.
- GitHub Actions deploys release tags through OIDC and SSM Run Command, after manual approval.
- The deploy is gated by a health check with automatic rollback.
- Nightly `pg_dump` to S3.
- Rules: [delivery.md](../standards/delivery.md).

## Rejected alternatives
- **Kubernetes:** out of scope.
- **RDS:** cost.
- **SSH-based deploy:** open port 22 and a stored private key.
- **Watchtower auto-pull:** no approval gate.
- **A staging VM:** local Compose plus end-to-end tests stand in for staging.
