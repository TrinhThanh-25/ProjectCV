# 06: Repeat and concurrent Confirm, and the processing cap

**What to build:** Confirming again, or from two tabs at once, simply succeeds with the same answer. A burst of Confirms can't exhaust the VM's memory: extra ones wait briefly, then are told to retry. Covers stories 9 and 15 (P2).

**Blocked by:** 03

**Status:** done

Spec: [Media upload](../spec.md) (Confirm rules, steps 1, 3 and 6; NFR Performance and Concurrency)

- [x] A Confirm on a `CONFIRMED` Image returns 200 with the same body, without touching storage.
- [x] When the conditional flip changes no row, the Image is re-read. If it's `CONFIRMED`, the body is returned. If it's gone (the cleanup job won), the written sizes are deleted and the response is 404 `MEDIA_IMAGE_NOT_FOUND` (added here if 04 has not landed yet).
- [x] At most N Confirms process at once (default 2, configurable). A Confirm waits up to 10 s (configurable) for a permit, then returns 503 `MEDIA_PROCESSING_BUSY` with `Retry-After`, and the Image stays `PENDING`. The permit is always released, including on failure.
- [x] `MEDIA_PROCESSING_BUSY` is added to `MediaErrorCode` (created by whichever ticket adds the first code, with the convention test and the OpenAPI `code` enum covering it), and the OpenAPI spec is regenerated.
- [x] Tests:
  - two sequential Confirms return equal bodies;
  - two Confirms released together both return 200 with equal bodies, and the row was flipped once (`confirmed_at` set once, `version` advanced once);
  - with the cap at 1 and the wait at 1 s, a held permit makes a Confirm return 503 with `Retry-After`, and the Image stays `PENDING`.

## Requirements → tests

| Requirement | Test |
|---|---|
| Repeat Confirm | `RepeatConfirmIT.sequentialConfirms` |
| Concurrent Confirms flip once | `RepeatConfirmIT.concurrentConfirms` |
| Cleanup job winning | `ConfirmRaceIT.anotherConfirmFinishedFirst`, `.cleanupJobWonWhileWaiting` |
| Processing cap, 503 | `ProcessingCapIT.busy`, `.failureReleasesPermit` |

**Contended writes:** 

- **Two Confirms of one Image:** `RepeatConfirmIT.concurrentConfirms`.
- **A Confirm against the cleanup job:** `ConfirmRaceIT.cleanupJobWonWhileWaiting`.
- **The processing permits:** `ProcessingCapIT`.
