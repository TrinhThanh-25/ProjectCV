# Resolution: `platform`, `media`, `notification`, `shared`

Resolves the findings in `full-review-platform-media-notification-shared.md` on branch `claude/fix-platform-media-review-507947`, built on `feat/accounts-and-auth` at `fe7c987`. `docs/error-log/` was not consulted. No error-log entry was written: the only failures were a missing import and a test that needed the new `prod` issuer, both fixed within minutes.

## Findings

| # | Finding | Status | Resolution |
|---|---|---|---|
| P1 [IMP-02] | `Location` on upload-slot create | Resolved | `ImageController` returns `201` with the body and no header. `UploadSlotIT` asserts the header is absent. No GET was added. The Address half is in `fix-user-module` (`7f8fb33`). |
| P2 [IMP-03] | `traceId` rule overstated | Resolved by moving the rule to Planned | `delivery.md#runtime` now states what is true: the field is present when the MDC holds `traceId`. The "every response" rule moved to `## Planned` next to Micrometer Tracing. `api.md` says "when the request has one". `Problems` and `ProblemDetailsAdviceTest.traceId` are unchanged: they already test both cases. |
| P3 [IMP-04] | `AccessTokenApi.issue` Javadoc | Resolved | Contract documented. |
| P4 [IMP-06] | `UploadSlotResponse` built inline | Resolved | `UploadSlotResponse.from(UploadSlotView)`. |
| P5 [IMP-09] | Role suffixes | Resolved | `ImageUsabilityService` is now `ImageUsabilityQueryService`, and `UploadSlot` is now `UploadSlotView`. `AddressLookupService` belongs to the `user` session. |
| P6 [DOC-02] | `platform/internal/*` packages not in the layer table | **UNRESOLVED, by decision** | Nothing was changed: not the packages, `architecture.md`, or the ArchUnit rules. The ArchUnit layer rule still skips these packages silently. |
| P7 [IMP-10] | `Recipient` has no `version`, `created_by`, `updated_by` | **UNRESOLVED, by decision** | Nothing was changed: not the entity, the migration, or `persistence.md`. |

## Smells

| # | Status | Resolution |
|---|---|---|
| S1 `notification` edge | Resolved | The five `user` event records carry `@NamedInterface("events")`. `notification` declares `allowedDependencies = {"shared", "user::events"}`. `ModularityTest.verifiesModuleStructure` enforces it. A new `notificationDependsOnUserEventsOnly` ArchUnit test backs it. With a throwaway `notification` class that imported `UserApi`, both tests failed. The probe was removed. The `architecture.md` table row says `user::events`. |
| S2 log then rethrow | Resolved | Removed the `catch (DomainException)` that logged `outcome=busy` and rethrew. The client already gets `MEDIA_PROCESSING_BUSY` with `Retry-After`. The other `outcome=` lines log and then throw a *different* exception. They stay, as the one-line-per-Confirm record. |
| S3 `updated_by` | Resolved | `ImageRepository.confirm` sets `updatedBy` to the confirming owner. `ConfirmImageIT.confirmRecordsUpdatedBy` fails without the fix. |
| S4 `contentType` bound | Verified, no code change | The `@Pattern` is anchored and allows only three values, each at most 10 characters. `UploadSlotRequestTest` pins this against `varchar(16)`. |
| S5 JWT issuer | Resolved | The decoder now requires `iss` under every profile. The issuer defaults to `marketplace` outside `prod`. Under `prod`, an unset issuer stops startup (`JwtAccessTokenIssuer.resolveIssuer`). Tests: `JwtIssuerProfileTest` (new), `KidJwtDecoderTest`. `TestJwt` tokens default to `iss=marketplace`. `ApiDocsDisabledInProdIT` supplies an issuer. `security.md` and `.env.example` document it. |
| S6 `google-ip` | Resolved | Added to the `security.md` rate-limit table, with the "checked before the token" note and the `GoogleRateLimitIT` tag. |
| S7 `NOSONAR` | Resolved | Removed from `StatelessApiSecurity`. |
| S8 ADR-0025 link | **Not applicable on this base** | `docs/adr/0025-user-depends-on-platform.md` has no `architecture.md#planned` link at `fe7c987`. The link is in a note that exists only in the uncommitted Phase 4 work in the main checkout. Fix it there: point it at `architecture.md#module-structure`. |
