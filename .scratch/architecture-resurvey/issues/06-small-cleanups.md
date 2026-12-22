# 06: Small cleanups from the re-survey

**What to build:** no behaviour change. Test classes are named after the class they test, a not-found exception is built from its error code alone, publishing looks up the Seller's Shop once, and the `IntegrationTest` Javadoc states the real number of Spring contexts.

**Blocked by:** 02 (both change the publish path)

**Status:** ready-for-agent

Spec: [Architecture re-survey fixes](../spec.md), stories 13–16, NFR 3.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R9, R10.

- [ ] Rename `PasswordResetEmailServiceIT` and `VerificationEmailServiceIT` after `AuthEmailService` (merge into one class or keep two, named for what each covers). Update any standard that names them.
- [ ] Add a one-argument not-found exception constructor taking the error code; use it at the call sites that pass `code.description()` by hand, including the copy of `ProductLocks.notFound` in the Product query.
- [ ] Publishing uses the Shop found while locking instead of looking it up again.
- [ ] `IntegrationTest` Javadoc: list the configuration variants that build their own context and why; no context merge.
- [ ] `./mvnw verify` green.

**Contended writes:** publish (unchanged path; row below).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 13: renamed classes | the renamed `AuthEmailService*IT` pass with the same test methods |
| Story 14: not-found unchanged | `SellerProductListIT`, `AdminShopDetailIT`, `VariantDeleteIT` pass unchanged |
| Story 15 / NFR 3: one Shop lookup | `ProductPublishIT` passes unchanged; review |
| Story 16: Javadoc | review |
| Required test: contended write, publish | `ProductPublishRaceIT` passes unchanged |
