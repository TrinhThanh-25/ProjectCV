# 0018 — Media's storage adapter and slot service read `MediaProperties` from `config` and broke the layer rule

- **Date/time found:** 2026-12-01 09:55 (+07:00)
- **Date/time resolved:** 2026-12-01 10:00 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / request an upload slot
- **Related issue / spec:** `.scratch/media-upload/issues/02-request-an-upload-slot.md`
- **Related commits:**
  - Introduced by: not committed (found by `./mvnw verify` before the commit)
  - Fixed by: the commit of media-upload issue 02
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`./mvnw verify` failed `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure` with 8 violations: `S3ImageStorage`, `BucketProvisioner` (both `integration`) and `UploadSlotService` (`service`) took `MediaProperties` from `internal.config`. It is the same mistake as [0015](0015-notification-service-depends-on-config.md), made again because that entry was not read first.

```text
Constructor <...integration.S3ImageStorage.<init>(S3Presigner, ...config.MediaProperties)> has parameter of type <...config.MediaProperties>
```

## Evidence
- **Failing test or command:** `./mvnw verify`, surefire: `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure`, 207 run, 1 failure.

## Root cause
architecture.md's layer table lets only `config` depend on every package of its module. `service` and `integration` may not depend on `config`, so a `@ConfigurationProperties` record there is out of reach.

## Risks it brings
None at runtime; the rule exists to keep layers one-way. Caught by the architecture test, so the risk was only a failed build.

## How we solved it
`MediaStorageConfiguration` (layer `config`) builds `S3ImageStorage`, `BucketProvisioner` and a new `UploadSlotSettings` record from `MediaProperties`, and passes plain values (the bucket name, a flag, a `Duration`). The classes behind the beans no longer import `config`.

## Code before
```java
@Component
class S3ImageStorage implements ImageStorage {
    S3ImageStorage(S3Presigner presigner, MediaProperties properties) {
```

## Code after
```java
public class S3ImageStorage implements ImageStorage {
    public S3ImageStorage(S3Presigner presigner, String bucket) {
```

## Prevention / lessons
Before adding a `@ConfigurationProperties` record, read the error log entry 0015. A service or an adapter takes plain values or a small settings record, and `config` builds it.

## Verification
`./mvnw verify` green (see the commit).
