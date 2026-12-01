# 0039 — ImageUsabilityService is a read use case without the `*QueryService` suffix

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / MediaApi.requireUsable
- **Related issue / spec:** `.scratch/media-upload/issues/05-media-api-require-usable.md`
- **Related commits:**
  - Introduced by: `a1d4a26` feat(media): add MediaApi.requireUsable
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found a pure read use case annotated `@Transactional(readOnly = true)` and named `*Service`.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
ImageUsabilityService.java:14  @Transactional(readOnly = true)
ImageUsabilityService.java:15  public class ImageUsabilityService implements MediaApi {
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/standards/architecture.md:104: "`*QueryService` | Read use cases"; line 48 makes the suffixes the layer markers.

## Root cause
The class was named after the `UserApi`/`AddressApi` implementations, which are legacy code.

## Risks it brings
Low. Layer rules that key on suffixes will misclassify the class once ArchUnit is configured.

## How we solved it
Not fixed. Proposed fix: rename to `ImageUsabilityQueryService`.

## Code before
```java
public class ImageUsabilityService implements MediaApi {
```

## Code after
```java
public class ImageUsabilityQueryService implements MediaApi {   // proposed
```

## Prevention / lessons
Name new classes from architecture.md's suffix table, not from legacy code.

## Verification
Not yet verified: open.
