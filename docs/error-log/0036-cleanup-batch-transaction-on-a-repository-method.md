# 0036 — The cleanup batch's @Transactional sat on a repository method

- **Date/time found:** 2026-12-01 18:30 (+07:00)
- **Date/time resolved:** 2026-12-01 18:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / discard unconfirmed Images
- **Related issue / spec:** `.scratch/media-upload/issues/07-discard-unconfirmed-images.md`
- **Related commits:**
  - Introduced by: uncommitted work on ticket 07 (found before the commit)
  - Fixed by: the commit that carries ticket 07
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review of ticket 07 found `@Transactional` on `ImageRepository.deleteStaleBatch`. transactions.md puts `@Transactional` on application service methods only, never on repositories. The same review and the spec review also found that the storage-failure criterion ("a storage failure doesn't stop the batch") had no test.

```text
transactions.md, Boundaries: "@Transactional goes on application service methods only ... Never on controllers, repositories"
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** none; found in review, `./mvnw verify` was green with the violation.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
ImageRepository.java: @Transactional above @Query on deleteStaleBatch
```

## Root cause
The pattern was copied from the legacy `EmailVerificationCodeRepository.deleteExpiredBatch`, which predates the standards. The job class itself must stay non-transactional so S3 calls run outside a transaction, so the transaction needed a separate bean.

## Risks it brings
Low. Transaction boundaries scattered over repositories are hard to audit, and the copy would spread the legacy pattern. The untested storage-failure path could have regressed unnoticed and left a batch half done.

## How we solved it
Added the package-private `StaleImageBatches` service whose `deleteBatch` is `@Transactional` and calls the repository. The job calls it, so each batch commits before its objects are deleted. Added `PendingImageCleanupServiceTest`, which makes one S3 delete throw and checks the next object is still deleted.

## Code before
```java
// file: ImageRepository.java
@Transactional
@Query(value = "delete from media.images ... returning id as id, owner_id as ownerId", nativeQuery = true)
List<DiscardedImage> deleteStaleBatch(Instant cutoff, int batchSize);
```

## Code after
```java
// file: StaleImageBatches.java
@Transactional
List<DiscardedImage> deleteBatch(Instant cutoff, int batchSize) {
    return images.deleteStaleBatch(cutoff, batchSize);
}
```

## Prevention / lessons
Legacy code is not a source of conventions (CLAUDE.md). When copying a pattern from existing code, check it against the standards first.

## Verification
`./mvnw verify` green after the change.
