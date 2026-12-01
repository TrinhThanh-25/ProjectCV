# 04: Confirm failures and another User's Image

**What to build:** a Confirm that can't succeed tells the User why. Too early leaves the Image waiting. A file that isn't the picture it claimed to be is thrown away, and the User requests a new slot. Another User's Image doesn't exist as far as the caller can tell. Covers stories 7, 8 and 10, all P1.

**Blocked by:** 03

**Status:** done

Spec: [Media upload](../spec.md) (Confirm rules, steps 1, 2 and 4)

- [x] Nothing uploaded yet: 409 `MEDIA_IMAGE_NOT_UPLOADED`, and the Image stays `PENDING`. A Confirm after the PUT then succeeds.
- [x] Verification fails (size differs from the declared size, magic bytes don't match the declared type, the file doesn't decode, or a pixel limit is broken): the object and the row are deleted, and the response is 422 `MEDIA_IMAGE_REJECTED` with the reason in `detail`.
- [x] Unknown ID, or another User's Image: 404 `MEDIA_IMAGE_NOT_FOUND`, never 403.
- [x] The three codes are added to `MediaErrorCode` (created by whichever ticket adds the first code, with the convention test and the OpenAPI `code` enum covering it), and the OpenAPI spec is regenerated.
- [x] Tests (HTTP seam plus MinIO):
  - Confirm before the PUT returns 409 and the row is still `PENDING`, and Confirm after the PUT returns 200;
  - a text file declared as `image/png` returns 422, with row and object gone;
  - a 10,001 × 200 px PNG and a 99 × 500 px PNG each return 422;
  - User B Confirming User A's Image returns 404, and A's Image is untouched;
  - an unknown ID returns 404.

## Requirements → tests

| Requirement | Test |
|---|---|
| 409 before the upload, then 200 | `ConfirmFailuresIT.confirmBeforeUpload` |
| 422 verification failures | `ConfirmFailuresIT.textFileIsRejected`, `.tooWideIsRejected`, `.tooNarrowIsRejected`, `.undecodableIsRejected`, `.sizeMismatchIsRejected` |
| Required test: ownership, 404 for another User's Image | `ConfirmFailuresIT.anotherUsersImageIsNotFound`, `.unknownImageIsNotFound` |

**Contended writes:** none. The conditional flip is race-tested in ticket 06.
