# 03: One owner for the Image path

**What to build:** media's storage key for a confirmed Image and shared's public Image URL come from one path function in `shared`, so they cannot disagree. Every Image URL keeps pointing at the stored Image.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Architecture re-survey fixes](../spec.md), story 8.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R5. Rules: ADR-0030 (URL derivation lives in `shared`).

- [ ] `ImageUrls` gains a static path function (`images/{id}/{size}.webp`) that its own URL builder uses.
- [ ] Media's key builder for a confirmed Image calls it with its size key. Media's size type stays internal to media.
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 8: path is the URL suffix for `full`, `md`, `sm` | new `ImageUrlsTest.pathIsTheUrlSuffix` |
| Story 8: stored keys unchanged | `ConfirmImageIT` passes unchanged |
