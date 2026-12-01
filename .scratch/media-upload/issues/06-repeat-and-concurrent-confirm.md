# 06: Repeat and concurrent Confirm, and the processing cap

**What to build:** Confirming again, or from two tabs at once, simply succeeds with the same answer. A burst of Confirms can't exhaust the VM's memory: extra ones wait briefly, then are told to retry. Covers stories 9 and 15 (P2).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Media upload](../spec.md) (Confirm rules, steps 1, 3 and 6; NFR Performance and Concurrency)

- [ ] A Confirm on a `CONFIRMED` Image returns 200 with the same body, without touching storage.
- [ ] When the conditional flip changes no row, the Image is re-read. If it's `CONFIRMED`, the body is returned. If it's gone (the cleanup job won), the written sizes are deleted and the response is 404 `MEDIA_IMAGE_NOT_FOUND` (added here if 04 has not landed yet).
- [ ] At most N Confirms process at once (default 2, configurable). A Confirm waits up to 10 s (configurable) for a permit, then returns 503 `MEDIA_PROCESSING_BUSY` with `Retry-After`, and the Image stays `PENDING`. The permit is always released, including on failure.
- [ ] `MEDIA_PROCESSING_BUSY` is added to `MediaErrorCode` (created by whichever ticket adds the first code, with the convention test and the OpenAPI `code` enum covering it), and the OpenAPI spec is regenerated.
- [ ] Tests:
  - two sequential Confirms return equal bodies;
  - two Confirms released together both return 200 with equal bodies, and the row was flipped once (`confirmed_at` set once, `version` advanced once);
  - with the cap at 1 and the wait at 1 s, a held permit makes a Confirm return 503 with `Retry-After`, and the Image stays `PENDING`.
