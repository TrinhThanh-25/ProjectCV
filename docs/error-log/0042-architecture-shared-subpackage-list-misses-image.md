# 0042 — architecture.md's list of `shared` sub-packages omits the new `shared.image`

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** shared / image URLs
- **Related issue / spec:** `.scratch/media-upload/issues/03-confirm-and-public-urls.md`
- **Related commits:**
  - Introduced by: `2f9a2b3` feat(media): confirm an Image and serve its public URLs
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found documentation drift: `shared.image` (ImageResponse, ImageUrls) was added, but the standard still lists the old set.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
docs/standards/architecture.md:37  ... every sub-package (`money`, `id`, `error`, `paging`, `security`, `mapping`) is meant for all modules.
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

`src/main/java/com/trinhthanh/marketplace/shared/image/package-info.java` exists at HEAD.

## Root cause
The standard was not updated in the same change that added the package.

## Risks it brings
Low. Readers of the standard won't know `shared.image` is a sanctioned kernel package.

## How we solved it
Not fixed. Proposed fix: add `image` to the list.

## Code before
```java
(`money`, `id`, `error`, `paging`, `security`, `mapping`)
```

## Code after
```java
(`money`, `id`, `error`, `paging`, `security`, `mapping`, `image`)   // proposed
```

## Prevention / lessons
When adding a `shared` sub-package, grep the standards for the list.

## Verification
Not yet verified: open.
