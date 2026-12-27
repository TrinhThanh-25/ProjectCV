# 0017 — The bucket provisioner never ran in tests: a condition ran before the dynamic properties existed

- **Date/time found:** 2026-12-01 09:40 (+07:00)
- **Date/time resolved:** 2026-12-01 09:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / request an upload slot
- **Related issue / spec:** `.scratch/media-upload/issues/02-request-an-upload-slot.md`
- **Related commits:**
  - Introduced by: not committed (found while writing the change)
  - Fixed by: the commit of media-upload issue 02
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`UploadSlotIT` failed 5 of 17 tests with `NoSuchBucketException` when the test listed `pending/`, though the slot requests worked. The bucket `marketplace-test` was never created in the MinIO container.

```text
software.amazon.awssdk.services.s3.model.NoSuchBucketException: The specified bucket does not exist (Service: S3, Status Code: 404)
	at software.amazon.awssdk.services.s3.DefaultS3Client.listObjectsV2(DefaultS3Client.java:10294)
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=UploadSlotIT verify`: 17 run, 2 failures, 3 errors.
- **Stack trace:** see above.
- **Database state:** n/a. **Request / response:** n/a.

## Root cause
`BucketProvisioner` was annotated `@ConditionalOnProperty("media.s3.provision-bucket")`. The test sets that property through a `DynamicPropertyRegistrar` bean. Conditions are evaluated while bean definitions are registered, before that bean exists, so the property looked unset and the provisioner was never registered. Binding `MediaProperties` happens later, at bean creation, so it saw the value.

## Risks it brings
A test-only gap: with no bucket every test touching storage fails loudly. The same mistake with a silent default could hide a missing component.

## How we solved it
The provisioner is always a bean and reads `MediaProperties.s3().provisionBucket()` inside `run`. `UploadSlotIT` guards it: its storage tests need the bucket.

## Code before
```java
@Component
@ConditionalOnProperty("media.s3.provision-bucket")
class BucketProvisioner implements ApplicationRunner {
```

## Code after
```java
@Component
class BucketProvisioner implements ApplicationRunner {
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
```

## Prevention / lessons
Do not use `@ConditionalOnProperty` on a property that a test supplies through `DynamicPropertyRegistrar`. Read it from a bound properties record instead.

## Verification
`./mvnw -Dit.test=UploadSlotIT verify`: 17 tests green.
