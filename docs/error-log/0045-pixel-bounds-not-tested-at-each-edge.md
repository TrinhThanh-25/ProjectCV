# 0045 — The 50 MP limit and the accepted edge bounds have no test

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / Confirm failures
- **Related issue / spec:** `.scratch/media-upload/issues/04-confirm-failures.md (spec Limits NFR)`
- **Related commits:**
  - Introduced by: `3e7753f` test(media): cover Confirm failures and another User's Image
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that the spec asks for "IT with fixtures at and past each bound", but only two rejections are tested: 10,001 px wide and 99 px narrow.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
ConfirmImageService.java:140  if (dimensions.pixels() > MAX_PIXELS) { ... }   // no test
ConfirmFailuresIT.java:101,110  only 10,001 px and 99 px cases
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

.scratch/media-upload/spec.md:62: "each edge at least 100 px and at most 10,000 px, and at most 50,000,000 px in total ... IT with fixtures at and past each bound."

## Root cause
The failure tests were written per error message, not per bound.

## Risks it brings
Low. An off-by-one error, or a dropped total-pixel check, would ship unnoticed. The 50 MP check guards against decompression bombs.

## How we solved it
Not fixed. Proposed fix: ITs for 100 px and 10,000 px accepted, and for 10,000 x 5,001 (50,010,000 px) rejected. Use header-only fixtures so no large decode is needed.

## Code before
```java
(no test)
```

## Code after
```java
(proposed cases in ConfirmFailuresIT)
```

## Prevention / lessons
For every numeric bound, test the value at the bound and one past it.

## Verification
Not yet verified: open.
