# 07: Discard unconfirmed Images

**What to build:** an Image that is never Confirmed disappears after 24 hours, both its row and its raw upload, so abandoned uploads don't pile up. A Confirmed Image is never touched. Covers story 13 (P2).

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Media upload](../spec.md) (Cleanup job; NFR Timing and Concurrency)

- [ ] An hourly job under ShedLock selects `PENDING` Images with `created_at` older than 24 hours (configurable), in batches.
- [ ] Each row is removed with a conditional delete (`status = 'PENDING'` and the age), so an Image a Confirm just flipped survives. Its raw object is deleted after the row, and a storage failure doesn't stop the batch.
- [ ] No S3 call runs inside a DB transaction.
- [ ] The S3 lifecycle rule that expires `pending/` after 2 days is noted for `production-deploy`, not built here.
- [ ] Tests, using the movable test clock and calling the job method directly:
  - a `PENDING` Image 24 h 1 min old is gone, row and object;
  - a `PENDING` Image 23 h old is untouched;
  - a `CONFIRMED` Image older than 24 h is untouched, row and sizes;
  - more Images than one batch are all removed in one run.
