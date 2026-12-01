# 0041 — PendingImageCleanupIT builds Images with raw SQL instead of test-data builders

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / discard unconfirmed Images
- **Related issue / spec:** `.scratch/media-upload/issues/07-discard-unconfirmed-images.md`
- **Related commits:**
  - Introduced by: `7a8570f` feat(media): discard unconfirmed Images after 24 hours
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found Image rows inserted with `jdbc.update("insert into media.images ...")`.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
PendingImageCleanupIT.java:42-45  insert into media.images (id, owner_id, status, content_type, size_bytes, created_at, updated_at, version) values (...)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/standards/testing.md:59: "Test data: builders in a `testFixtures` package ... No SQL dump fixtures".

## Root cause
Ageing rows needed `created_at` in the past, and SQL was the quickest way to set it.

## Risks it brings
Low. Every column or table rename (see 0037) has to be repeated in test SQL, and the fixtures bypass entity invariants.

## How we solved it
Not fixed. Proposed fix: add an `anImage()` builder in `testFixtures` that persists through the repository, and use the movable test clock to age rows.

## Code before
```java
jdbc.update("insert into media.images ...")
```

## Code after
```java
anImage().pending().createdAgo(age).persist()   // proposed
```

## Prevention / lessons
Reach for a builder first. Raw SQL only for state the entity cannot express, with a comment saying why.

## Verification
Not yet verified: open.
