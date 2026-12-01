# 03: Confirm an Image and serve its public URLs

**What to build:** after uploading, the User Confirms the Image and gets back its three public URLs. The stored pictures are the right way up and carry no metadata, the raw upload is gone, and every URL resolves. Any module can build the same URLs from the Image ID alone. Covers stories 3, 4, 5, 12 and 16 (the Confirm side), all P1.

**Blocked by:** 01, 02

**Status:** done

Spec: [Media upload](../spec.md), [ADR-0030](../../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)

- [x] `shared` gains `ImageUrls`, which builds `{marketplace.media.public-base-url}/images/{id}/{size}.webp` for `full`, `md` and `sm`, and the image response record `{ id, urls: { full, md, sm } }`.
- [x] MinIO (Compose and the Testcontainer) has an anonymous-read policy on `images/` only.
- [x] `POST /api/v1/me/images/{id}/confirm`, happy path, following steps 1, 2, 4–7 of the spec's Confirm rules:
  - loads the caller's `PENDING` Image and reads the object's head;
  - checks that the size equals the declared size and that the magic bytes and pixel limits pass (100–10,000 px per edge, at most 50 MP, from the header);
  - processes through `ImageProcessor` and writes `images/{id}/{size}.webp`, with no S3 call inside a DB transaction;
  - flips the status with `UPDATE … WHERE status = 'PENDING'`, setting width, height and `confirmed_at`;
  - deletes the raw object (best effort);
  - returns 200 with the image response record.
- [x] Confirm logs the Image ID, the outcome and the processing time, and never a presigned URL.
- [x] OpenAPI spec regenerated.
- [x] Tests (HTTP seam plus MinIO):
  - slot, PUT, Confirm, then GET each URL anonymously: each is a WebP within its size bound, and the URLs equal `ImageUrls` for the ID;
  - a JPEG with EXIF orientation 6 and GPS tags comes back portrait with no EXIF, and nothing remains under `pending/`;
  - an anonymous GET on a `pending/` key is refused;
  - a log capture of a Confirm holds no presigned URL;
  - a unit test for `ImageUrls`.

## Requirements → tests

| Requirement | Test |
|---|---|
| Confirm, URLs, WebP bounds | `ConfirmImageIT.confirmServesEveryUrl`, `.rotatesAndStripsMetadata`, `ImageUrlsTest` |
| `pending/` is not public | `ConfirmImageIT.pendingKeysAreNotPublic` |
| No presigned URL in logs | `ConfirmImageIT.confirmLogsNoPresignedUrl` |

**Contended writes:** 

- **The conditional flip of `PENDING` to `CONFIRMED`:** `RepeatConfirmIT.concurrentConfirms` (ticket 06).

**Review note (2026-12-05):** Already `done` and ticked before this review.
