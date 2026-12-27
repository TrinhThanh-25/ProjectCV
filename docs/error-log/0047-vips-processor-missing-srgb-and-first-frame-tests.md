# 0047 — VipsImageProcessorTest has no sRGB or animated-WebP first-frame test

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / image processing
- **Related issue / spec:** `.scratch/media-upload/issues/01-image-processing-spike.md (spec seam 4)`
- **Related commits:**
  - Introduced by: `9f0709d` feat(media): process images with libvips through vips-ffm
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that spec seam 4 lists "Rotation, sRGB, alpha, first frame and size bounds". The test class covers orientation, alpha, upscaling, the long edge and refusals, but not sRGB conversion or the first frame.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
VipsImageProcessorTest: appliesOrientationAndStripsMetadata, keepsAlpha, neverUpscales, boundsTheLongEdge, acceptsWebp, readsDimensions, refuses* (no sRGB / first-frame test)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

.scratch/media-upload/spec.md:87 (normalisation) and :130 (seam 4).

## Root cause
These fixtures (a non-sRGB ICC profile, an animated WebP) are harder to generate, so they were skipped.

## Risks it brings
Low/medium. Wrong colours, or an animation leaking through, would reach public URLs without a failing test.

## How we solved it
Not fixed. Proposed fix: generate a small Display-P3 or CMYK JPEG and a two-frame WebP with libvips in the test, then assert the sRGB interpretation and a single page.

## Code before
```java
(no test)
```

## Code after
```java
(proposed tests)
```

## Prevention / lessons
Map each spec seam bullet to a test name before closing the ticket.

## Verification
Not yet verified: open.
