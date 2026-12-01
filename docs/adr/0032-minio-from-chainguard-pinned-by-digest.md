# ADR-0032: Local and test S3 is Chainguard's MinIO, pinned by digest

- Status: Accepted
- Date: 2026-12-01

## Context
The media module needs an S3-compatible server in `local` Compose and in Testcontainers ([media-upload spec](../../.scratch/media-upload/spec.md)). The official `minio/minio` and `quay.io/minio/minio` images are no longer published: pulls from both are refused. Issue 02 had to pick another source, and the user chose among the options.

## Decision
- Compose and the Testcontainers `MinioTestcontainer` run `cgr.dev/chainguard/minio`, pinned by digest (`sha256:fdbc0d5b…`, MinIO `RELEASE.2026-11-23T00-10-37Z`). Chainguard publishes only a rolling `latest` tag for free, so the digest is the only way to pin it. Bumping it is a deliberate change to both files.
- The application's `BucketProvisioner` creates the bucket and the anonymous-read policy on `images/` at startup, when `media.s3.provision-bucket` is true (`local` and tests). There is no separate `mc` init container: the Chainguard image ships no `mc`, and one code path serves Compose and tests.
- Production uses AWS S3 with the instance role. Nothing in `prod` depends on MinIO.
- The S3 client is the AWS SDK v2 `s3` module (BOM `2.59.13`), used only from `media.internal.integration` and `media.internal.config` (architecture.md rule 18).

## Rejected alternatives
- **`bitnamilegacy/minio`:** frozen, receives no fixes.
- **Building MinIO from source:** the clearest provenance, but slow in CI and a build to maintain.
- **Another S3 server (Garage, SeaweedFS):** would change the spec's MinIO wording and its presign and policy behaviour, which the tests pin.

## Consequences
- A first `docker compose up` and a first test run pull a Chainguard image from `cgr.dev`.
- If Chainguard stops serving the digest, both files need a new source and a new ADR.
- MinIO is only a stand-in for S3. CloudFront, Origin Access Control and the lifecycle rule are checked in `production-deploy`.
