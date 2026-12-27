# The profile-and-avatar spec still says `media` is unchanged after the `ImageUrls` bean moved out of it

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media, platform / profile-and-avatar
- **Found by:** code-review Spec axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** `21e6b19` docs(identity): align the profile-and-avatar spec and tickets with the code

## What
`.scratch/profile-and-avatar/spec.md:128` says "**`media`** is unchanged." The branch removes the `ImageUrls` bean from `media/internal/config/MediaStorageConfiguration.java` and adds `platform/internal/config/ImageUrlsConfiguration.java`. The spec was not amended to match.

## Root cause
The move was a fix made during ticket 06 (20261213-1445), and the spec was not reopened.

## Fix
The spec now says `media` keeps its behaviour and only the bean and the property moved to `platform`.

## Lesson
A fix that touches a module the spec calls unchanged must update the spec in the same commit (specs.md).
