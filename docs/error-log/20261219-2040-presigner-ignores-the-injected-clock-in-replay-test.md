# `MediaIdempotencyTargetIT.replayAfterUrlExpiryIssuesANewUrl` assumed the S3 presigner honours the test Clock

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media (tests) / MED-83
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `MediaIdempotencyTargetIT.replayAfterUrlExpiryIssuesANewUrl` (G1)
- **Fixed by:** uncommitted

## What
The test advanced the injected Clock by two hours and expected a different upload URL. The AWS SDK presigner has no Clock option and signs with the system clock, so two calls in one second gave the same URL text.

## Root cause
The test asserted a property (URL text) that the code does not control. The slot service already re-presigns after expiry and takes `expiresAt` from the injected Clock.

## Fix
The test asserts that `expiresAt` is after both the new clock time and the first `expiresAt`. This weakens one assertion (the URL text); it was chosen because the SDK cannot take a Clock. No production change.

## Lesson
Assert what the code controls: the expiry from the injected Clock, not the SDK signature.
