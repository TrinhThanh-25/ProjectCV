# 0043 — The media spec still says `media` depends only on `shared` after ADR-0033

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / slot rate limit
- **Related issue / spec:** `.scratch/media-upload/spec.md`
- **Related commits:**
  - Introduced by: `3bb875e` feat(media): rate-limit upload slots and cap PENDING Images
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that ADR-0033 added a `media -> platform` edge, but spec.md was not updated.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
.scratch/media-upload/spec.md:74  - `media` is born and depends only on `shared`, as the module table already says.
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/adr/0033-media-depends-on-platform-for-rate-limits.md, and `UploadSlotService` injects `RateLimitApi`.

## Root cause
The ADR and architecture.md were updated, but the feature spec was missed.

## Risks it brings
Low. A reader of the spec gets a wrong module graph.

## How we solved it
Not fixed. Proposed fix: amend line 74 to say `media` depends on `shared` and on `platform` (RateLimitApi, ADR-0033).

## Code before
```java
depends only on `shared`
```

## Code after
```java
depends on `shared`, and on `platform` for rate limits (ADR-0033)   // proposed
```

## Prevention / lessons
When an ADR changes a dependency, grep the specs too.

## Verification
Not yet verified: open.
