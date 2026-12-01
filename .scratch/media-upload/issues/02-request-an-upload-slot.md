# 02: Request an upload slot and upload to it

**What to build:** a signed-in User asks for an upload slot for a JPEG, PNG or WebP of up to 5 MB and gets a presigned PUT URL with the exact headers to send. Their PUT lands in object storage. A PUT with any other type or length is refused by storage. `media` is born here. Covers stories 1, 2, 6 and 16 (the slot side), all P1.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Media upload](../spec.md)

- [x] `media` module created, depending on `shared` and, from ticket 08, on `platform` for `RateLimitApi` only (ADR-0033). The module verification and architecture tests stay green.
- [x] A `media` migration creates schema `media` and table `media.images` as the spec describes (status, content type, size and the CHECKs; width, height and `confirmed_at` nullable; auditing columns and `version`; the two indexes).
- [x] `ImageStorage` (AWS SDK v2 `S3Client` and `S3Presigner`) presigns a PUT for `pending/{ownerId}/{imageId}`, signing `Content-Type` and `Content-Length`, valid 15 minutes (configurable).
- [x] MinIO joins the `local` Compose file. The bucket is created at startup. `.env.example` gains fake MinIO credentials.
- [ ] `POST /api/v1/me/images` with `{ contentType, sizeBytes }`:
  - inserts a `PENDING` Image, then presigns outside the transaction;
  - returns 201 with `{ imageId, uploadUrl, requiredHeaders, expiresAt }` in the body and no `Location` header (api.md#methods-and-status-codes);
  - returns 400 `VALIDATION_FAILED` for a type outside the three, a size of 0 or over 5,242,880, or a missing field;
  - returns 401 without authentication.
- [x] Presigned URLs and `X-Amz-Signature` never appear in logs.
- [x] OpenAPI spec regenerated.
- [x] Tests:
  - a MinIO Testcontainer joins `TestInfrastructure`;
  - HTTP seam: the slot request, then a real PUT with the returned headers, then the object is present under `pending/`;
  - a PUT with a different `Content-Length` or `Content-Type` is refused by MinIO;
  - each validation boundary (5,242,880 passes, 5,242,881 fails);
  - a log capture of a slot request holds no presigned URL.

## Requirements → tests

| Requirement | Test |
|---|---|
| Slot request, real PUT, object under `pending/` | `UploadSlotIT.slotRequestAnswersWithTheUploadDetails`, `.putWithTheReturnedHeadersLandsInStorage` |
| PUT with another length or type refused | `UploadSlotIT.putWithAnotherLengthIsRefused`, `.putWithAnotherTypeIsRefused` |
| Validation boundaries | `UploadSlotIT.validRequestsPass`, `.invalidRequestsAreRefused`, `.nonNumericSizeIsMalformed` |
| Required test: secured endpoint, 401 | `UploadSlotIT.unauthenticatedIsRefused` |
| NFR Observability: no presigned URL in logs | `UploadSlotIT.slotRequestLogsNoPresignedUrl` |
| Pending objects not public | `UploadSlotIT.pendingObjectsAreNotPubliclyReadable` |

**Contended writes:** 

- **A slot request against the PENDING cap:** unresolved, see ticket 08.

**Review note (2026-12-05):** Open: the `Location` header. This ticket and the spec no longer ask for it (api.md#methods-and-status-codes), but `UploadSlotIT.slotRequestAnswersWithTheUploadDetails` still asserts it and `ImageController` still sends it, until the media code change lands (assigned to the platform-media review session). That bullet stays unticked.
