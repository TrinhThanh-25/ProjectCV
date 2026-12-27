# 0046 — The Confirm endpoint has no unauthenticated (401) test

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / Confirm
- **Related issue / spec:** `.scratch/media-upload/issues/03-confirm-and-public-urls.md (spec Security NFR)`
- **Related commits:**
  - Introduced by: `2f9a2b3` feat(media): confirm an Image and serve its public URLs
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that only the slot request is tested without a token (UploadSlotIT.java:230).

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
(no test calls POST .../images/{id}/confirm without authentication)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

.scratch/media-upload/spec.md:57: "Every endpoint needs authentication."

## Root cause
The security matrix was tested once for the module, not per endpoint.

## Risks it brings
Low. A security config change that opened Confirm would not be caught.

## How we solved it
Not fixed. Proposed fix: add an unauthenticated Confirm case asserting 401 to ConfirmImageIT.

## Code before
```java
(no test)
```

## Code after
```java
(proposed test)
```

## Prevention / lessons
Every endpoint gets its own 401 test.

## Verification
Not yet verified: open.
