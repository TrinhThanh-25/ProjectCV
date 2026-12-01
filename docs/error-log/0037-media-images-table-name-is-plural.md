# 0037 — The media table is named `images`, against the singular-table rule

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** medium
- **Module / feature:** media / upload slot (schema)
- **Related issue / spec:** `.scratch/media-upload/issues/02-request-an-upload-slot.md`
- **Related commits:**
  - Introduced by: `348ea77` feat(media): request an upload slot and PUT to it
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The code review of the media-upload feature (Standards axis) found that the migration creates a plural table. persistence.md allows only `orders` and `users` as plural exceptions.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
src/main/resources/db/migration/media/V2026_12_01_1500__create_images.sql:6
CREATE TABLE media.images (...)   -- constraints pk_images_id, ix_images_*
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/standards/persistence.md:23: "`snake_case`, singular table names (`product_variant`)." Line 24 lists only `orders` and `users` as exceptions. The table is used by `Image.java` (`@Table`), by the native SQL in `ImageRepository.java`, by `PendingImageCleanupIT` and by `PendingCapIT` inserts.

## Root cause
The migration was written from the spec's prose ("images") rather than from the naming rule, and no automated naming check exists yet.

## Risks it brings
Medium. It's cheap to fix now because the migration has not been merged to `main`. Once merged, a rename needs an expand/contract migration, and every later module will copy the inconsistency.

## How we solved it
Not fixed. Proposed fix: edit the unmerged migration to `media.image` (with `pk_image_id`, `ix_image_*`), and update `@Table`, the native SQL and the test inserts. This must happen before the branch merges to `main`.

## Code before
```java
CREATE TABLE media.images (
```

## Code after
```java
CREATE TABLE media.image (   -- proposed
```

## Prevention / lessons
Check table names against persistence.md in review until a naming ArchUnit/SQL check exists.

## Verification
Not yet verified: open.
