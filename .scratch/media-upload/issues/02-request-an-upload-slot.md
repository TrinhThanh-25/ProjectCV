# 02: Request an upload slot and upload to it

**What to build:** a signed-in User asks for an upload slot for a JPEG, PNG or WebP of up to 5 MB and gets a presigned PUT URL with the exact headers to send. Their PUT lands in object storage. A PUT with any other type or length is refused by storage. `media` is born here. Covers stories 1, 2, 6 and 16 (the slot side), all P1.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Media upload](../spec.md)

- [ ] `media` module created, depending only on `shared`. The module verification and architecture tests stay green.
- [ ] A `media` migration creates schema `media` and table `media.images` as the spec describes (status, content type, size and the CHECKs; width, height and `confirmed_at` nullable; auditing columns and `version`; the two indexes).
- [ ] `ImageStorage` (AWS SDK v2 `S3Client` and `S3Presigner`) presigns a PUT for `pending/{ownerId}/{imageId}`, signing `Content-Type` and `Content-Length`, valid 15 minutes (configurable).
- [ ] MinIO joins the `local` Compose file. The bucket is created at startup. `.env.example` gains fake MinIO credentials.
- [ ] `POST /api/v1/me/images` with `{ contentType, sizeBytes }`:
  - inserts a `PENDING` Image, then presigns outside the transaction;
  - returns 201 with `Location` and `{ imageId, uploadUrl, requiredHeaders, expiresAt }`;
  - returns 400 `VALIDATION_FAILED` for a type outside the three, a size of 0 or over 5,242,880, or a missing field;
  - returns 401 without authentication.
- [ ] Presigned URLs and `X-Amz-Signature` never appear in logs.
- [ ] OpenAPI spec regenerated.
- [ ] Tests:
  - a MinIO Testcontainer joins `TestInfrastructure`;
  - HTTP seam: the slot request, then a real PUT with the returned headers, then the object is present under `pending/`;
  - a PUT with a different `Content-Length` or `Content-Type` is refused by MinIO;
  - each validation boundary (5,242,880 passes, 5,242,881 fails);
  - a log capture of a slot request holds no presigned URL.
