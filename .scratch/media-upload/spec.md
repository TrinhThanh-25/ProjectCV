# Media upload

Status: living (specs.md#lifecycle). Tickets 01, 03–07 are done. Ticket 02 stays open until the `Location` header removal lands, and ticket 08 on an undecided point (standards review S10 / SPEC-08), so the spec is not frozen.
Agreed with the user (2026-12-01) over three rounds of grilling (round 1: Q1–Q8, round 2: Q1–Q10, round 3: Q1–Q4). Every recommendation was accepted except round 1 Q1, where the user kept `media-upload` at step 4 instead of moving it to the end.
Roadmap: step 4 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It settles open decision 6 (public image delivery) and "whether an upload records its purpose" (it doesn't).
Blocked by: [Accounts and auth](../accounts-and-auth/spec.md), for sign-in, `/api/v1/me/**` and Bucket4j.
Decision: [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md).
Rules: [security.md](../../docs/standards/security.md#uploads), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [transactions.md](../../docs/standards/transactions.md), [concurrency.md](../../docs/standards/concurrency.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Image**, **Confirm**).

## Problem Statement

Avatars (step 5), shop logos and banners (step 6), product and variant images (step 7) and review images (step 16) all need pictures. There's no `media` module yet, no object storage in any environment, and no way for the public to see an image. Legacy handed out presigned download URLs per request, which events-only modules (`storefront`, `notification`) can't do, because they can't call `media`. Legacy also kept the raw upload with its EXIF data, had no size limit and never cleaned up abandoned uploads.

## Solution

`media` is born. A signed-in User requests an upload slot, PUTs the picture straight to S3 with a presigned URL, and Confirms it. Confirm checks the picture, applies its rotation, and writes three WebP sizes (`full`, `md`, `sm`). It strips all metadata and deletes the raw upload. The Image is then `CONFIRMED`, and every module can embed its public URL. The URL is built from the Image ID and one configured base URL, so no module needs to call `media` to show an Image. CloudFront serves the URLs in `prod`, and MinIO serves them locally and in tests. An Image has no purpose: whoever uses it applies their own rules. Other modules accept an Image only through `MediaApi.requireUsable`, which allows only the caller's own confirmed Images. A job discards Images that are never confirmed.

## User Stories

1. As a User, I want to request an upload slot for a JPEG, PNG or WebP of up to 5 MB, so that I can upload a picture without sending it through the API.
2. As a User, I want to PUT my picture straight to the returned URL with the headers it tells me, so that a large upload doesn't tie up the API.
3. As a User, I want to Confirm my upload and get back the Image's URLs, so that I can use the Image straight away.
4. As a User, I want a phone photo to come out the right way up, so that it isn't shown sideways.
5. As a User, I want my photo's location and camera data removed, so that publishing a picture doesn't publish where I live.
6. As a User, I want a clear error when my slot request is invalid (wrong type, over 5 MB, zero bytes), so that I can pick another file.
7. As a User, I want a clear error when I Confirm before my upload finished, so that I can retry the Confirm once it has.
8. As a User, I want a clear error when my file isn't really the picture I declared, or is too small or too large in pixels, so that I know to pick another.
9. As a User, I want Confirming twice, or from two tabs at once, to simply succeed, so that a retry does no harm.
10. As a User, I want another User's Images to be invisible to me on Confirm, so that I can't touch someone else's upload.
11. As a developer of an Image-bearing feature, I want `MediaApi.requireUsable(imageIds, ownerId)` to reject unknown, foreign and unconfirmed Images alike, so that a User can only attach their own confirmed Images.
12. As a developer of any module, I want to build an Image's URLs from its ID alone, so that events-only modules can show Images without calling `media`.
13. As an operator, I want unconfirmed Images discarded after 24 hours, so that abandoned uploads don't pile up in the bucket.
14. As an operator, I want slot requests rate-limited and outstanding slots capped per User, so that nobody can fill the bucket.
15. As an operator, I want a burst of Confirms to wait or be turned away, not to exhaust the VM's memory, so that the rest of the API stays up.
16. As an operator, I want presigned URLs never logged, so that a log leak doesn't hand out upload rights.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1–3, 12 | P1 | Request a slot for a small JPEG, PUT it to the returned URL with the returned headers, Confirm, then GET each of the three returned URLs from MinIO and check each is a WebP no larger than its size bound. The URLs equal `ImageUrls.of(id)`. |
| 4, 5 | P1 | Confirm a JPEG with EXIF orientation 6 and GPS tags. The JPEG's stored pixels are landscape and the `full` WebP is portrait. The WebP carries no EXIF, and the raw object under `pending/` is gone. |
| 6–8, 10 | P1 | Send each invalid slot request (400 `VALIDATION_FAILED`). Confirm without uploading (409 `MEDIA_IMAGE_NOT_UPLOADED`, still `PENDING`). Upload a text file declared as `image/png`, and a PNG of 10,001 × 200 px (both 422 `MEDIA_IMAGE_REJECTED`, row and object gone). User B Confirms User A's Image (404 `MEDIA_IMAGE_NOT_FOUND`). |
| 11 | P1 | Call `MediaApi.requireUsable` with an own confirmed Image (passes), an own `PENDING` Image, another User's confirmed Image and an unknown ID (each throws `MEDIA_IMAGE_NOT_USABLE`). |
| 16 | P1 | A log capture of a slot request and a Confirm holds no presigned URL and no `X-Amz-Signature`. |
| 9 | P2 | Confirm the same uploaded Image twice in sequence, then two at once (released together). Every call returns 200 with the same body, and the row is `CONFIRMED` once. |
| 13 | P2 | Create a `PENDING` Image, move the test clock 24 hours and 1 minute ahead, run the job: the row and the raw object are gone. A `PENDING` Image 23 hours old and a `CONFIRMED` Image older than 24 hours are untouched. |
| 14 | P2 | Create 20 `PENDING` Images and request a 21st (409 `MEDIA_TOO_MANY_PENDING`). Separately, a 31st slot request within an hour returns 429 `RATE_LIMITED` with `Retry-After`. |
| 15 | P2 | With the processing cap set to 1 and the wait to 1 s in the test, hold the only permit and Confirm: 503 `MEDIA_PROCESSING_BUSY` with `Retry-After`, and the Image stays `PENDING`. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every endpoint needs authentication. Confirming another User's Image returns 404, never 403. | API tests, one negative test (story 10). |
| Security | The bucket is private. Public reads reach only `images/`, through CloudFront in `prod` and an anonymous-read policy on that prefix in MinIO. `pending/` is never publicly readable. | IT: an anonymous GET on a `pending/` key is refused by MinIO. CloudFront setup is checked in `production-deploy`. |
| Security | Stored output carries no metadata: no EXIF, XMP or ICC beyond sRGB. The raw upload is deleted after a successful Confirm. | IT on a fixture with GPS tags (story 5). |
| Security | Presigned URLs and their signatures are never logged. Image IDs and owner IDs may be logged. | Log-capture test (story 16). |
| Limits | Slot request: `contentType` one of `image/jpeg`, `image/png`, `image/webp`; `sizeBytes` 1 to 5,242,880. Both are signed into the PUT, so S3 refuses any other type or length. | API tests on each boundary. IT: a PUT with a different `Content-Length` is refused by MinIO. |
| Limits | Pixels: each edge at least 100 px and at most 10,000 px, and at most 50,000,000 px in total. Dimensions are read from the header before any full decode. | IT with fixtures at and past each bound. |
| Limits | Bucket4j: 30 slot requests per User per hour, no per-IP limit. At most 20 `PENDING` Images per User; this is a soft cap that parallel requests may overshoot slightly. | API tests (story 14). No concurrency test for the soft cap, by decision. |
| Timing | A presigned PUT URL lives 15 minutes. A `PENDING` Image is discarded after 24 hours. An S3 lifecycle rule expires `pending/` objects after 2 days as a backstop. All values are configuration. | Job IT with the movable test clock (story 13). The lifecycle rule is checked in `production-deploy`. |
| Performance | Confirm processes synchronously. At most N Confirms process at once (default 2). A Confirm waits up to 10 s for a slot, then returns 503 `MEDIA_PROCESSING_BUSY` with `Retry-After`. | IT with a cap of 1 (story 15). |
| Concurrency | Two Confirms of one Image both return the confirmed body, and the status flips once, by a conditional `UPDATE … WHERE status = 'PENDING'` ([ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md)). The job's delete is conditional on `status = 'PENDING'` and the age, so it can't remove an Image a Confirm just flipped. | Concurrency IT (story 9). |
| Transactions | No S3 call runs inside a DB transaction (transactions.md). Confirm reads the row, processes and writes to S3 outside any transaction, then flips the status in a short transaction. | Review. |
| Retention | A `CONFIRMED` Image and its three sizes are never deleted. | none (stated so no delete is added by accident) |
| Observability | Confirm logs the Image ID, the outcome (confirmed, not uploaded, rejected with reason, busy) and the processing time. | none beyond the log-capture test |

## Implementation Decisions

### Modules
- `media` is born and depends on `shared`, and on `platform` for `RateLimitApi` only ([ADR-0033](../../docs/adr/0033-media-depends-on-platform-for-rate-limits.md)). It publishes no events and listens to none.
- `media` gains a public `MediaApi` with `requireUsable(Set<UUID> imageIds, UUID ownerId)`. It throws a domain exception with `MEDIA_IMAGE_NOT_USABLE` (422) when any ID is unknown, owned by someone else or still `PENDING`, without saying which. An empty set passes. The consumer wiring (avatar, shop, catalog, review) is in each consumer's own feature.
- `shared` gains `ImageUrls` and the image response record ([ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)):
  - `ImageUrls` builds `{marketplace.media.public-base-url}/images/{id}/{size}.webp` for the sizes `full`, `md` and `sm`. It holds no business logic.
  - The response record is `{ "id": "…", "urls": { "full": "…", "md": "…", "sm": "…" } }`. Every module embeds Images in this shape.
- `media.integration` holds two ports and their adapters:
  - `ImageStorage`: AWS SDK v2 `S3Client` and `S3Presigner`. It presigns the PUT, reads the object's head and bytes, writes the sizes and deletes objects.
  - `ImageProcessor`: reads dimensions from the header, decodes, applies the EXIF orientation, converts to sRGB, resizes and encodes WebP. Libvips through `vips-ffm`, confirmed by the spike (issue 01, [ADR-0031](../../docs/adr/0031-libvips-through-vips-ffm-for-image-processing.md)). The fallback, unused, is ImageIO with TwelveMonkeys and a `webp-imageio` fork that bundles libwebp.

### Image rules
- **States:** `PENDING` (slot issued) and `CONFIRMED`. There is no `EXPIRED` or `REJECTED` state: a rejected or stale `PENDING` Image is deleted, row and object.
- **Object keys:** one bucket. The raw upload is `pending/{ownerId}/{imageId}`. The sizes are `images/{imageId}/{full|md|sm}.webp`.
- **Sizes:** each bounds the long edge and keeps the aspect ratio: `full` ≤ 2048 px, `md` ≤ 800 px, `sm` ≤ 320 px. A smaller original is never upscaled, but every size file is still written, so every URL resolves.
- **Normalisation:** apply the EXIF orientation first, then convert to sRGB, keep any alpha channel, keep only the first frame of an animated WebP, and write no metadata.
- **Confirm, in order:**
  1. Load the Image scoped to the caller. If it's missing or another User's: 404 `MEDIA_IMAGE_NOT_FOUND`. If it's already `CONFIRMED`: return 200 with the body.
  2. Read the object's head. If it's missing: 409 `MEDIA_IMAGE_NOT_UPLOADED`, and the Image stays `PENDING`.
  3. Acquire a processing permit, waiting at most 10 s. If none is free: 503 `MEDIA_PROCESSING_BUSY` with `Retry-After`.
  4. Check that the size equals the declared size and the magic bytes match the declared type, read the dimensions from the header and check the pixel limits, then decode. If any check fails: delete the object and the row, then 422 `MEDIA_IMAGE_REJECTED` with the reason in `detail`.
  5. Write the three sizes. The keys are deterministic, so a concurrent duplicate write is harmless.
  6. Flip the row with `UPDATE … SET status = 'CONFIRMED' … WHERE id = ? AND status = 'PENDING'`. If no row changed, re-read: if it's `CONFIRMED`, return the body; if it's gone (the job won), delete the written sizes and return 404.
  7. Delete the raw object (best effort; the lifecycle rule catches a failure).
- **Slot request:** count the caller's `PENDING` Images. At 20 or more: 409 `MEDIA_TOO_MANY_PENDING`. Otherwise insert the `PENDING` row, then presign outside the transaction.
- **Cleanup job:** hourly, under ShedLock. It selects `PENDING` Images with `created_at` older than 24 hours in batches, deletes each row with a conditional delete (`status = 'PENDING'`), then deletes its raw object.

### Schema
- A new `media` migration creates schema `media` and table `media.images`.
  - Columns: `id uuid` PK (UUIDv7), `owner_id uuid NOT NULL` (a plain UUID, no cross-schema FK, per persistence.md), `status varchar NOT NULL` with a CHECK on the two values, `content_type varchar NOT NULL` with a CHECK on the three types, `size_bytes integer NOT NULL` with a CHECK on 1 to 5,242,880, `width integer` and `height integer` (null until confirmed), `confirmed_at timestamptz`, and the aggregate-root auditing columns and `version` (persistence.md).
  - Indexes on `(owner_id, status)` for the cap and `requireUsable`, and on `(status, created_at)` for the job.
- Expand-only: a new schema and table.

### API contract

| Method and path | Body | Success | Errors |
|---|---|---|---|
| `POST /api/v1/me/images` | `contentType`, `sizeBytes` | 201 with `{ imageId, uploadUrl, requiredHeaders, expiresAt }` | 400 `VALIDATION_FAILED`, 409 `MEDIA_TOO_MANY_PENDING`, 429 `RATE_LIMITED` |
| `POST /api/v1/me/images/{id}/confirm` | — | 200 with the image response record | 404 `MEDIA_IMAGE_NOT_FOUND`, 409 `MEDIA_IMAGE_NOT_UPLOADED`, 422 `MEDIA_IMAGE_REJECTED`, 503 `MEDIA_PROCESSING_BUSY` |

- `requiredHeaders` lists the exact `Content-Type` and `Content-Length` the PUT must send.
- New `MediaErrorCode` values: `MEDIA_IMAGE_NOT_FOUND` (404), `MEDIA_IMAGE_NOT_UPLOADED` (409), `MEDIA_IMAGE_REJECTED` (422), `MEDIA_TOO_MANY_PENDING` (409), `MEDIA_PROCESSING_BUSY` (503), `MEDIA_IMAGE_NOT_USABLE` (422, thrown through `MediaApi`).
- No idempotency key: Confirm is naturally idempotent, and a repeated slot request costs one `PENDING` row that the job discards.
- The committed OpenAPI spec is regenerated.

### Configuration
- `marketplace.media.public-base-url`, `marketplace.media.bucket`, the S3 endpoint and region, the presign TTL, the `PENDING` TTL, the `PENDING` cap, the processing cap and wait, and the Bucket4j value. MinIO credentials come from `.env` locally and from the instance role in `prod`.
- `local` Compose gains MinIO with the bucket and an anonymous-read policy on `images/`. Provisioning CloudFront, Origin Access Control and the lifecycle rule in AWS belongs to `production-deploy`.

## Testing Decisions

### What a good test is here
Tests check behaviour through HTTP, a real PUT to the presigned URL, a GET on the public URL, and the public `MediaApi`. They inspect the stored WebP (format, dimensions, no metadata) by reading it back from MinIO, never through `media`'s internals. The exceptions are the job test, which checks that the row is gone, and the busy test, which holds a permit directly.

### Seams
1. **HTTP API plus MinIO (main seam).** `@IntegrationTest` classes sign a User in with `AuthSupport`, request a slot through MockMvc, PUT the fixture to MinIO with a plain HTTP client, Confirm, and GET the public URLs. It covers stories 1–10 and 14–16.
2. **`MediaApi.requireUsable` (public boundary).** Its first caller is avatar (step 5), so an integration test calls it directly (story 11).
3. **Cleanup job.** It runs the job method directly with the movable test clock from `d286d1e` (story 13).
4. **`ImageProcessor` unit tests.** Rotation, sRGB, alpha, first frame and size bounds on small generated fixtures, with no S3. They are fast and isolate the library behind the port.

New test infrastructure: a MinIO Testcontainer in `TestInfrastructure`, with the bucket and the `images/` read policy created at startup. Fixtures are generated in the test where possible (a small JPEG with orientation 6 and GPS tags, a PNG with alpha, a 10,001 × 200 px PNG, a text file), and committed only when generation isn't practical.

### Modules tested and prior art
`media` and the `shared` helper. Prior art: `SessionsIT` for `/me` calls and ownership 404s, `LoginLockoutIT` for released-together concurrency, the email verification ITs for the movable clock, and the auth rate-limit ITs for Bucket4j.

## Out of Scope

- **Using Images** (avatar, shop logo and banner, product, variant and review images). Owned by steps 5, 6, 7 and 16, through `MediaApi.requireUsable` and `ImageUrls`.
- **Upload purpose and per-purpose rules** (square avatars, banner ratios). Rejected: the client crops; consumers check their own rules.
- **A download endpoint or signed URLs.** Rejected by ticket 12 and ADR-0022: events-only modules can't call `media`.
- **Deleting a confirmed Image**, or listing "my Images". Rejected: confirmed Images are never deleted, and nothing needs the list.
- **Async processing** (202 and polling). Rejected: every consumer would need to handle "not ready yet".
- **A `CONFIRMING` state** against duplicate work. Rejected: a concurrent duplicate costs only CPU.
- **An exact `PENDING` cap.** Rejected: `media` has no per-User row to lock, and the rate limit bounds the overshoot.
- **Presigned POST with `content-length-range`.** Rejected: the standard says PUT, and an exact signed length is enough.
- **Public-read bucket or Caddy proxying images.** Rejected in ADR-0030.
- **Admin moderation of Images** and malware scanning beyond the re-encode. Rejected for now: re-encoding discards everything but pixels.
- **Provisioning CloudFront, Origin Access Control and the S3 lifecycle rule.** Owned by `production-deploy`.
- **Demo Images** and the performance dataset's images. Owned by the demo seeder milestone.

## Issues

| # | Issue | Stories | Priority | Blocked by |
|---|---|---|---|---|
| 01 | [Spike: image processing library](issues/01-image-processing-spike.md) | — | P1 | — |
| 02 | [Request an upload slot and upload to it](issues/02-request-an-upload-slot.md) | 1, 2, 6, 16 | P1 | — |
| 03 | [Confirm an Image and serve its public URLs](issues/03-confirm-and-public-urls.md) | 3, 4, 5, 12, 16 | P1 | 01, 02 |
| 04 | [Confirm failures and another User's Image](issues/04-confirm-failures.md) | 7, 8, 10 | P1 | 03 |
| 05 | [MediaApi.requireUsable](issues/05-media-api-require-usable.md) | 11 | P1 | 03 |
| 06 | [Repeat and concurrent Confirm, and the processing cap](issues/06-repeat-and-concurrent-confirm.md) | 9, 15 | P2 | 03 |
| 07 | [Discard unconfirmed Images](issues/07-discard-unconfirmed-images.md) | 13 | P2 | 02 |
| 08 | [Slot rate limit and the PENDING cap](issues/08-slot-rate-limit-and-pending-cap.md) | 14 | P2 | 02 |

Issues 01–05 cover every P1 story before the P2 issues 06–08 (specs.md). 01 and 02 may be built in parallel, and so may 07 and 08 once 02 is done.

Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- Legacy used `PENDING`, `COMPLETED` and `EXPIRED`, a `complete` verb and `staging/users/{userId}/…` keys. The rebuild uses **Confirm** and keeps no `EXPIRED` rows.
- Legacy Completing again returned the same result. That behaviour is kept (story 9).
- A 5 MB JPEG can decode to a much larger bitmap, which is why the pixel limits are read from the header before decoding, and why processing is capped.
