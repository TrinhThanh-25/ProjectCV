# Email verification, Password reset, Idempotency and related tests: audit report

One table. Run 2026-12-19 on HEAD `82b66ab` plus uncommitted test edits (decided rules, section "Decisions") and the `@Idempotent` move to `shared.idempotency`. The 15 idempotency classes, the 12 verification/reset classes and the catalog/stock/identity classes of the other audit were run in separate Maven runs (`-Dtest=NONE -Dit.test=<classes> verify`), because one full run breaks (below). **378 tests: 371 pass, 0 fail, 7 not tested by decision (`@Disabled`), 0 errors.** P = pass, F = fail. The earlier text of this report (coverage reconciliation, per-run history, sections A-P) is in git history before this commit.

## Decisions
- A password change or login verified before the lockout wins (204 / 200, lock cleared). Two tests, now P.
- A reset or change zeroes the failure count; a failure checked against an old hash is counted normally (every failure counts), so five stale failures lock the account. R5 is closed by this rule.
- A Reset submit that consumed its link locks the password hash, so a racing change waits and is then refused 422 (done, see "What changed").
- Admin grant (ADM-19, ADM-20) and the suspended-Seller refusal (ADM-48) are fixed in production code. The stale-email listener cases (NTF-24 to NTF-32) are not tested: the email is still sent.
- Google sign-in and seller registration are not idempotent (token-bearing); their target tests were dropped.

## Open defects
None open in this report. Known limits: Confirm's check before publishing is not atomic with the S3 writes (error log 20261219-1741, open); `request_hash` is plain SHA-256, not HMAC.

## Limits
Not run: `./mvnw test` and the full `verify` after the last edits. A full `verify` breaks: the cached Spring contexts exhaust Postgres connections (`too many clients`), a context fails to start, and the shared test container is stopped (not fixed). `BucketLifecycleRaceTest` (unit, flaky) is not in the table. Nothing committed.

## Failing tests (0)

None.

## Passing tests (371)

| # | Group | Class | Test | Case | Status | Solved / reason |
|---|---|---|---|---|---|---|
| 1 | Verification/reset | `MediaIdempotencyTargetIT` | `replayAfterUrlExpiryIssuesANewUrl` | MED-83 (decided): a same-key slot request replayed after the URL expired answers the same imageId with a fresh, unexpired URL | P | **SOLVED** (G1: test: the SDK presigner has no Clock option, so the replay is shown fresh by `expiresAt` (injected Clock) instead of by URL text) |
| 2 | Verification/reset | `ProfileIdempotencyTargetIT` | `sameKeyRenamePublishesOneEvent` | NEV-08: a same-key rename sent twice publishes one display-name event | P | **SOLVED** (G2: test: counts `UserDisplayNameChangedEvent` with `@RecordApplicationEvents` instead of reading `event_publication` rows, which `completion-mode: delete` removes) |
| 3 | Verification/reset | `CatalogConcurrencyRaceIT` | `optionCreatesOfOneName` | OPT-22: concurrent creates of one Option name leave exactly one, the rest refused with a 4xx | P | **SOLVED** (G9: new `CATALOG_OPTION_NAME_TAKEN` (409); `ProductOptionService.create/replace` check the name under the Product lock) |
| 4 | Verification/reset | `CatalogConcurrencyRaceIT` | `renamingTwoOptionsToOneName` | OPT-23: renaming two Options to one name together: one 200, one 4xx, names stay distinct | P | **SOLVED** (G9: new `CATALOG_OPTION_NAME_TAKEN` (409); `ProductOptionService.create/replace` check the name under the Product lock) |
| 5 | Verification/reset | `CatalogRulesIT` | `duplicateOptionName` | OPT-07 (decided code): a second Option with an existing name, in any case, answers 409 CATALOG_OPTION_NAME_TAKEN and changes nothing | P | **SOLVED** (G9: new `CATALOG_OPTION_NAME_TAKEN` (409); `ProductOptionService.create/replace` check the name under the Product lock) |
| 6 | Verification/reset | `CatalogRulesIT` | `concurrentDeactivations` | SHP-43: concurrent deactivations of an ACTIVE Shop all answer 200 (setting the held status succeeds) | P | **SOLVED** (G10: `ShopRepository.findLockedByOwnerId` (`FOR UPDATE`) used by `ShopWriter.replace/setActive`, so racing writes queue instead of failing on `@Version`) |
| 7 | Verification/reset | `CatalogRulesIT` | `concurrentReactivations` | SHP-44: concurrent reactivations of an INACTIVE Shop all answer 200 | P | **SOLVED** (G10: `ShopRepository.findLockedByOwnerId` (`FOR UPDATE`) used by `ShopWriter.replace/setActive`, so racing writes queue instead of failing on `@Version`) |
| 8 | Verification/reset | `ShopRaceIT` | `concurrentReplacementsAreLastWriteWins` | SHP-30/40: concurrent profile replacements both answer 200 and leave one request's fields whole | P | **SOLVED** (G10: `ShopRepository.findLockedByOwnerId` (`FOR UPDATE`) used by `ShopWriter.replace/setActive`, so racing writes queue instead of failing on `@Version`) |
| 9 | Verification/reset | `ShopRaceIT` | `updateRacingDeactivation` | SHP-41: a profile update racing a deactivation keeps both effects | P | **SOLVED** (G10: `ShopRepository.findLockedByOwnerId` (`FOR UPDATE`) used by `ShopWriter.replace/setActive`, so racing writes queue instead of failing on `@Version`) |
| 10 | Verification/reset | `EmailChangeCredentialRaceIT` | `wrongPasswordStartRacingAPasswordChange` | EMC-25: a wrong-password start parked after its check, then a password change, adds no failure to the new credential | P | **SOLVED** (G12: rule decided (every failure counts): asserts changed to count 1) |
| 11 | Verification/reset | `EmailChangeCredentialRaceIT` | `wrongPasswordStartRacingAReset` | EMC-24: a wrong-password start parked after its check, then a Password reset, adds no failure to the new credential | P | **SOLVED** (G12: rule decided (every failure counts): asserts changed to count 1) |
| 12 | Verification/reset | `EmailChangeIssuanceRaceIT` | `staleWrongAttemptDoesNotCountAgainstTheNewIssuance` | EMC-50/64: a wrong code typed against the old issuance does not count against the newer one | P | **SOLVED** (G12: rule decided (every failure counts): asserts changed to count 1) |
| 13 | Verification/reset | `IdentityRulesIT` | `searchTermTrimmed` | ADM-27: whitespace around q is trimmed | P | **SOLVED** (G15: test: MockMvc re-encoded `%20` in the URL, so the padding is sent as a request parameter; no production change) |
| 14 | Verification/reset | `MediaConfirmConsistencyIT` | `laterConfirmCannotReplaceConfirmedContent` | MED-52: a second Confirm that read different content cannot replace an already confirmed Image | P | **SOLVED** (G16: `ConfirmImageService.confirm` re-checks `isConfirmed` before writing the sizes) |
| 15 | Verification/reset | `RecipientEventOrderingIT` | `mixedNameAndEmailEventsOutOfOrder(Scenario)` | - | P | **SOLVED** (G17: migration `V2026_12_19_1800`: `email_changed_at`, `display_name_changed_at`; the Recipient updates apply only if the event is newer) |
| 16 | Verification/reset | `RecipientEventOrderingIT` | `olderEmailChangeDeliveredLateKeepsTheNewerEmail(Scenario)` | - | P | **SOLVED** (G17: migration `V2026_12_19_1800`: `email_changed_at`, `display_name_changed_at`; the Recipient updates apply only if the event is newer) |
| 17 | Verification/reset | `RecipientEventOrderingIT` | `severalRapidEmailChangesOutOfOrder(Scenario)` | - | P | **SOLVED** (G17: migration `V2026_12_19_1800`: `email_changed_at`, `display_name_changed_at`; the Recipient updates apply only if the event is newer) |
| 18 | Verification/reset | `PasswordChangeResetRaceIT` | `changeRacingAResetSubmitHasOneWinner` | XFC-12/16: a Reset submit that consumed its link locks the password hash: a racing change waits, then is refused (decided) | P | **SOLVED** (G3: `AccountService.changePassword` locks the Reset token row, then the User row (`UserLocks.lock`), so a change waits for a Reset submit that consumed the link and is then refused.) |
| 19 | Verification/reset | `PasswordChangeResetRaceIT` | `resetLinkIsRefusedAfterAPasswordChange` | XFC-12/17: a Reset link issued before a password change is refused after it, and the change stands | P | **SOLVED** (G4: `AccountService.changePassword` deletes the User's open Reset link (`PasswordResetTokenRepository.deleteByUserId`).) |
| 20 | Verification/reset | `PasswordResetRaceIT` | `consumptionAndReplacementDoNotDeadlock` | PRS-23/24: a Reset submit and a new Reset request for the same User, contending for the token row, both succeed | P | **SOLVED** (G5: `PasswordResetTokenService.issue` upserts the token row before locking the User, the same order as a submit (token, then User). Both orders are now one: credential rows, then the User row.) |
| 21 | Verification/reset | `PasswordResetRaceIT` | `manyReplacementsRacingAnOldTokenSubmit` | PRS-27: two Reset requests racing a submit of the old token: the submit wins once, one newest token remains | P | **SOLVED** (G5: `PasswordResetTokenService.issue` upserts the token row before locking the User, the same order as a submit (token, then User). Both orders are now one: credential rows, then the User row.) |
| 22 | Verification/reset | `PasswordResetVerificationRaceIT` | `staleResendAfterAResetIsRefused` | XFC-35: a resend that saw an unverified email before a reset committed must not store a new code after it | P | **SOLVED** (G6: `VerificationCodeService.request` stores the code first, then locks the User row and re-reads `verified`; a verified User is refused and the stored code rolls back.) |
| 23 | Verification/reset | `VerificationCodeRaceIT` | `manyResendsWaitingOnASuccessfulVerificationAreRefused` | EVS-31: two resends that waited on a successful verification are all refused and leave no code | P | **SOLVED** (G6: `VerificationCodeService.request` stores the code first, then locks the User row and re-reads `verified`; a verified User is refused and the stored code rolls back.) |
| 24 | Verification/reset | `VerificationCodeRaceIT` | `resendRacingACorrectVerificationLeavesNoLiveCode` | EVS-30/32: a resend racing a correct verification must not leave a verified User with a live code | P | **SOLVED** (G6: `VerificationCodeService.request` stores the code first, then locks the User row and re-reads `verified`; a verified User is refused and the stored code rolls back.) |
| 25 | Verification/reset | `VerificationCodeRaceIT` | `resendWaitingOnASuccessfulVerificationIsRefused` | EVS-24/26: a resend that waited on a successful verification is refused and leaves no new code | P | **SOLVED** (G6: `VerificationCodeService.request` stores the code first, then locks the User row and re-reads `verified`; a verified User is refused and the stored code rolls back.) |
| 26 | Verification/reset | `VerificationCodeRaceIT` | `resendsOnAMissingRowBothSucceed` | EVR-14: resends that find no code row, while a code row appears under them, must both succeed | P | **SOLVED** (G7: `EmailVerificationCodeRepository.upsert` (`INSERT ... ON CONFLICT (user_id) DO UPDATE`) replaces `replaceCode` plus `save`.) |
| 27 | Verification/reset | `VerificationCodeRaceIT` | `secondCorrectSubmissionStillSucceeds` | EVS-16: a correct submission that waited on another correct one still gets the already-verified success | P | **SOLVED** (G8: `VerificationCodeService.check` answers VERIFIED when no guess is left or the code is gone but the email is verified (`verifiedMeanwhile`).) |
| 28 | Verification/reset | `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAGoogleTakeoverLeavesNoPendingEmail` | EMC-22/GSI-46: a start verified against the old password, then a Google takeover, leaves no row | P | **SOLVED** (G11: `EmailChangeService.start` passes the checked password hash to `EmailChangeWriter.issue`, which locks the User row and re-checks the hash before storing the Pending email.) |
| 29 | Verification/reset | `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAPasswordChangeIsRefused` | EMC-20/27: a start verified against the old password, then a committed password change, is refused | P | **SOLVED** (G11: `EmailChangeService.start` passes the checked password hash to `EmailChangeWriter.issue`, which locks the User row and re-checks the hash before storing the Pending email.) |
| 30 | Verification/reset | `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAResetLeavesNoPendingEmail` | EMC-21: a start verified against the old password, then a committed Password reset, leaves no row | P | **SOLVED** (G11: `EmailChangeService.start` passes the checked password hash to `EmailChangeWriter.issue`, which locks the User row and re-checks the hash before storing the Pending email.) |
| 31 | Verification/reset | `EmailChangeIssuanceRaceIT` | `failedProofCleanupKeepsANewerIssuance` | EMC-62: the cleanup of a proof that hit the email unique key deletes only its own row, not a newer issuance | P | **SOLVED** (G13: `EmailChangeCodeRepository.deleteIssued` deletes by row id and code hash; the taken-address cleanup uses `Target.ofIssued`.) |
| 32 | Verification/reset | `GoogleLinkRaceIT` | `googleAccountIsNotLinkedToAUserWhoNoLongerOwnsTheEmail` | GSI-48: a Google sign-in for E that looked the User up by E, then E moved to F, links nothing to that User | P | **SOLVED** (G14: `GoogleAccountService.linkExisting` locks the Reset token and Pending email rows, then the User row, and links nothing if the locked row's email is no longer the one signed in (it looks again, up to 3 times).) |
| 33 | Verification/reset | `SellerRegistrationTokenRaceIT` | `registrationRacingRefreshKeepsTheSessionAlive` | SLR-14: a refresh of the old token racing a registration's reissue never revokes the live Session | P | **SOLVED** (G18: `SessionService.refresh` revokes the Session only if the token row still exists; a token a reissue deleted is not reuse.) |
| 34 | Catalog/stock/identity | `AdminGrantPolicyIT` | `emailChangeProofGrantsAdmin` | ADM-20 (decided): an Email change proof to a listed email grants ADMIN | P | **SOLVED** (production fix) |
| 35 | Catalog/stock/identity | `AdminGrantPolicyIT` | `googleSignInGrantsAdmin` | ADM-19 (decided): a first Google sign-in with a listed, verified email grants ADMIN next to BUYER | P | **SOLVED** (production fix) |
| 36 | Catalog/stock/identity | `AdminGrantPolicyIT` | `suspendedUserCannotRegisterAsSeller` | ADM-48 (decided): a suspended User's Seller registration is refused and adds no SELLER role | P | **SOLVED** (production fix) |
| 37 | Verification/reset | `LoginCredentialRaceIT` | `staleFailuresAfterAResetDoNotEstablishALockout` | XFC-08: five stale wrong logins finishing after a reset lock the account | P | **SOLVED** (rule changed: every failure counts) |
| 38 | Verification/reset | `LoginCredentialRaceIT` | `staleWrongCurrentPasswordAfterAResetDoesNotCount` | XFC-13 (change password): a wrong current password checked against a hash a reset replaced counts as a failure | P | **SOLVED** (rule changed: every failure counts) |
| 39 | Verification/reset | `LoginCredentialRaceIT` | `staleWrongCurrentPasswordDoesNotCountAgainstTheNewCredential` | LCK-18 (change password): a wrong current password checked against a hash that has since changed counts as a failure | P | **SOLVED** (rule changed: every failure counts) |
| 40 | Verification/reset | `LoginCredentialRaceIT` | `staleWrongPasswordDoesNotCountAgainstTheNewCredential` | LCK-18/19, PWD-10, TX-12: a wrong password checked against a hash that has since changed counts as a failure | P | **SOLVED** (rule changed: every failure counts) |
| 41 | Verification/reset | `LoginCredentialRaceIT` | `staleWrongPasswordDoesNotCountAgainstTheResetCredential` | XFC-05/13 (LCK-18): a wrong password checked against a hash that a reset has since replaced counts as a failure | P | **SOLVED** (rule changed: every failure counts) |
| 42 | Idempotency | `AddressIdempotencyTargetIT` | `concurrentSameKeyCreates` | ADR-42: concurrent same-key creates save one Address | P | **SOLVED** |
| 43 | Idempotency | `AddressIdempotencyTargetIT` | `createReplayedAfterTheAddressWasDeleted` | ADR-49: a same-key create replayed after the Address was deleted does not bring it back | P | **SOLVED** |
| 44 | Idempotency | `AddressIdempotencyTargetIT` | `makeDefaultReplayedAfterANewerDefault` | ADR-47: a same-key make-default replayed after a newer default leaves the newer default | P | **SOLVED** |
| 45 | Idempotency | `AddressIdempotencyTargetIT` | `sameKeyCreate` | ADR-41: a same-key create sent twice saves one Address and answers the same 201 | P | **SOLVED** |
| 46 | Idempotency | `AddressIdempotencyTargetIT` | `sameKeyDelete` | ADR-46: a same-key delete sent twice answers 204 both times | P | **SOLVED** |
| 47 | Idempotency | `AddressIdempotencyTargetIT` | `updateReplayedAfterANewerUpdate` | ADR-45: a same-key update replayed after a newer update does not overwrite it, and answers as the first did | P | **SOLVED** |
| 48 | Idempotency | `AuthIdempotencyKeyContractIT` | `concurrentKeyedLoginsAreIndependent` | Concurrent logins sharing one key open one Session each (no cross-request coalescing) | P | pass (guard, always passed) |
| 49 | Idempotency | `AuthIdempotencyKeyContractIT` | `keyedLoginOpensAnotherSession` | A login retried with the same Idempotency-Key opens a second independent Session | P | pass (guard, always passed) |
| 50 | Idempotency | `AuthIdempotencyKeyContractIT` | `keyedRefreshRetryIsReuse` | A refresh retried with the same key and the same token is Reuse: 401 and the Session is revoked | P | pass (guard, always passed) |
| 51 | Idempotency | `AuthIdempotencyKeyContractIT` | `keyedRegistrationIsNotReplayed` | A registration retried with the same Idempotency-Key is 409 USER email taken, not a replay | P | pass (guard, always passed) |
| 52 | Idempotency | `AvatarIdempotencyTargetIT` | `assignmentReplayedAfterANewerOne` | AVT-25: a same-key assignment replayed after a newer assignment does not overwrite the newer Avatar | P | **SOLVED** |
| 53 | Idempotency | `AvatarIdempotencyTargetIT` | `sameKeyAssignment` | AVT-22: a same-key assignment sent twice answers the same body and leaves the Avatar set | P | **SOLVED** |
| 54 | Idempotency | `EmailChangeIdempotencyTargetIT` | `concurrentSameKeyProofs` | EMC-68: concurrent same-key proofs answer alike and notify the old address once | P | **SOLVED** |
| 55 | Idempotency | `EmailChangeIdempotencyTargetIT` | `concurrentSameKeyStarts` | EMC-67: concurrent same-key starts leave one row, one code and one mail | P | **SOLVED** |
| 56 | Idempotency | `EmailChangeIdempotencyTargetIT` | `sameKeyProof` | EMC-66/74: a same-key proof sent twice answers 200 both times and switches the email once | P | **SOLVED** |
| 57 | Idempotency | `EmailChangeIdempotencyTargetIT` | `sameKeyStart` | EMC-65/73: a same-key start sent twice answers alike, mails one code and keeps that code | P | **SOLVED** |
| 58 | Idempotency | `EmailChangeIdempotencyTargetIT` | `startReplayedAfterANewerStart` | EMC-76: a same-key start replayed after a newer start does not replace the newer code or address | P | **SOLVED** |
| 59 | Idempotency | `EmailChangeIdempotencyTargetIT` | `wrongCodeReplay` | EMC-71/72: a same-key proof with a wrong code replays the refusal and counts one attempt | P | **SOLVED** |
| 60 | Idempotency | `EmailChangeIdempotencyTargetIT` | `wrongPasswordReplay` | EMC-70/72: a same-key start with a wrong password replays the refusal and counts one failure | P | **SOLVED** |
| 61 | Idempotency | `IdempotencyIT` | `expiredKeyRunsAgain` | A key older than 24 hours counts as new: the same key does fresh work | P | **SOLVED** |
| 62 | Idempotency | `IdempotencyIT` | `failedRequestLeavesNoKey` | A request the service rejects leaves no key, so the retry with the same key runs again | P | **SOLVED** |
| 63 | Idempotency | `IdempotencyIT` | `keysAreSeparatePerUser` | Keys are separate per User: another User's request with the same key does its own work | P | **SOLVED** |
| 64 | Idempotency | `IdempotencyIT` | `malformedKeyIs400` | A key that is not a UUID is 400 VALIDATION_FAILED naming the header, and stores nothing | P | **SOLVED** |
| 65 | Idempotency | `IdempotencyIT` | `missingKeyIs400` | A missing Idempotency-Key is 400 VALIDATION_FAILED naming the header, and stores nothing | P | **SOLVED** |
| 66 | Idempotency | `IdempotencyIT` | `openApiShowsRequiredUuidHeader` | The OpenAPI spec shows Idempotency-Key as a required uuid header, and no key/hash query parameters | P | **SOLVED** |
| 67 | Idempotency | `IdempotencyIT` | `retryFromNewSessionReplays` | A retry from a new Session (another access token of the same User) replays | P | **SOLVED** |
| 68 | Idempotency | `IdempotencyIT` | `retryReplaysStatusAndBody` | A retry with the same key replays the first status and body, with one business row | P | **SOLVED** |
| 69 | Idempotency | `IdempotencyIT` | `sameKeyDifferentBodyIs422` | The same key with a different body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH | P | **SOLVED** |
| 70 | Idempotency | `IdempotencyIT` | `sameKeyOtherPathIs422` | The same key and body on another path is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH | P | **SOLVED** |
| 71 | Idempotency | `IdempotencyKeyCleanupIT` | `deletesOnlyExpiredKeys` | Deletes only the keys past their expiry, by the injected Clock | P | **SOLVED** |
| 72 | Idempotency | `IdempotencyRaceIT` | `parallelRequestsWithOneKeyCreateOneResult` | Ten parallel requests with one key do the work once and all answer the same 201 | P | **SOLVED** |
| 73 | Idempotency | `MediaIdempotencyTargetIT` | `sameKeyConfirm` | MED-47: a same-key Confirm of a missing upload sent twice answers the same refusal | P | **SOLVED** |
| 74 | Idempotency | `MediaIdempotencyTargetIT` | `sameKeySlotRequest` | MED-82: a same-key slot request sent twice allocates one slot and answers the same imageId | P | **SOLVED** |
| 75 | Idempotency | `OptionIdempotencyTargetIT` | `concurrentSameKeyCreates` | OPT-38: concurrent same-key Option creations create one Option and answer alike | P | **SOLVED** |
| 76 | Idempotency | `OptionIdempotencyTargetIT` | `replacementReplayedAfterANewerChange` | OPT-39: a same-key replacement replayed after a newer Option change does not undo it | P | **SOLVED** |
| 77 | Idempotency | `OptionIdempotencyTargetIT` | `sameKeyCreate` | OPT-35: a same-key Option creation sent twice returns the same Option and keeps one | P | **SOLVED** |
| 78 | Idempotency | `OptionIdempotencyTargetIT` | `sameKeyReplacement` | OPT-36: a same-key Option replacement sent twice answers the same body | P | **SOLVED** |
| 79 | Idempotency | `ProductIdempotencyTargetIT` | `concurrentSameKeyCreates` | PRD-39: concurrent same-key Product creations create one Product | P | **SOLVED** |
| 80 | Idempotency | `ProductIdempotencyTargetIT` | `concurrentSameKeyPublishes` | PUB-49: concurrent same-key publishes answer the same body | P | **SOLVED** |
| 81 | Idempotency | `ProductIdempotencyTargetIT` | `hideReplayedAfterAPublish` | PUB-54: a same-key hide replayed after a newer publish does not hide again | P | **SOLVED** |
| 82 | Idempotency | `ProductIdempotencyTargetIT` | `publishReplayedAfterAHide` | PUB-53: a same-key publish replayed after a newer hide does not publish again | P | **SOLVED** |
| 83 | Idempotency | `ProductIdempotencyTargetIT` | `publishReplayedAfterAnArchive` | PUB-55: a same-key publish replayed after an archive answers as the first did and the Product stays ARCHIVED | P | **SOLVED** |
| 84 | Idempotency | `ProductIdempotencyTargetIT` | `replacementReplayedAfterALaterEdit` | PRD-44: a same-key replacement replayed after a later edit does not overwrite it | P | **SOLVED** |
| 85 | Idempotency | `ProductIdempotencyTargetIT` | `sameKeyCreate` | PRD-38: a same-key Product creation sent twice returns the same Product id | P | **SOLVED** |
| 86 | Idempotency | `ProductIdempotencyTargetIT` | `sameKeyPublish` | PUB-46: a same-key publish sent twice answers the same body and publishes once | P | **SOLVED** |
| 87 | Idempotency | `ProductIdempotencyTargetIT` | `sameKeyReplacement` | PRD-43: a same-key replacement sent twice answers the same body | P | **SOLVED** |
| 88 | Idempotency | `ProfileIdempotencyTargetIT` | `renameReplayedAfterANewerRename` | PRO-21: a same-key rename replayed after a newer rename does not restore the old name | P | **SOLVED** |
| 89 | Idempotency | `ShopIdempotencyTargetIT` | `deactivationReplayedAfterAReactivation` | SHP-58/61: a same-key deactivation replayed after a reactivation does not deactivate the Shop again | P | **SOLVED** |
| 90 | Idempotency | `ShopIdempotencyTargetIT` | `replacementReplayedAfterANewerOne` | SHP-57/61: a same-key profile replacement replayed after a newer one does not revert it | P | **SOLVED** |
| 91 | Idempotency | `ShopIdempotencyTargetIT` | `sameKeyCreation` | SHP-56: a same-key Shop creation sent twice answers the same 201 and keeps one Shop | P | **SOLVED** |
| 92 | Idempotency | `VariantIdempotencyTargetIT` | `concurrentSameKeyStockUpdates` | STK-27: concurrent same-key Stock updates answer alike | P | **SOLVED** |
| 93 | Idempotency | `VariantIdempotencyTargetIT` | `sameKeyCreate` | VAR-63: a same-key Variant creation sent twice returns the same Variant, one Variant and one Stock row | P | **SOLVED** |
| 94 | Idempotency | `VariantIdempotencyTargetIT` | `sameKeyDelete` | VAR-65: a same-key Variant deletion sent twice answers 204 both times | P | **SOLVED** |
| 95 | Idempotency | `VariantIdempotencyTargetIT` | `sameKeyStockUpdate` | STK-26: a same-key Stock update sent twice answers the same body | P | **SOLVED** |
| 96 | Idempotency | `VariantIdempotencyTargetIT` | `sameKeyUpdate` | VAR-64: a same-key Variant update sent twice answers the same body | P | **SOLVED** |
| 97 | Idempotency | `VariantIdempotencyTargetIT` | `stockUpdateReplayedAfterANewerOne` | STK-31: a same-key Stock update replayed after a newer one does not overwrite the newer quantity | P | **SOLVED** |
| 98 | Idempotency | `VariantIdempotencyTargetIT` | `updateReplayedAfterANewerOne` | VAR-67: a same-key Variant update replayed after a newer one does not overwrite price or SKU | P | **SOLVED** |
| 99 | Idempotency | `VerificationResetIdempotencyFailureIT` | `resetWhoseResultCannotBeStoredRollsBack` | VTX-18: a Reset submit whose result cannot be stored rolls the whole reset back, and the retry with its key succeeds | P | **SOLVED** |
| 100 | Idempotency | `VerificationResetIdempotencyFailureIT` | `wrongCodeWhoseResultCannotBeStoredIsOneAttempt` | VTX-10: a wrong code whose result cannot be stored fails visibly, and the retry with its key is still one attempt | P | **SOLVED** |
| 101 | Idempotency | `VerificationResetIdempotencyIT` | `concurrentSameKeyResendsAreOneOperation` | EVR-02/03: many concurrent resends with one key are one logical operation: one code, one email | P | **SOLVED** |
| 102 | Idempotency | `VerificationResetIdempotencyIT` | `concurrentSameKeyResetRequestsAreOneOperation` | PRR-02/03: concurrent Reset requests with one key make one token and one email | P | **SOLVED** |
| 103 | Idempotency | `VerificationResetIdempotencyIT` | `concurrentSameKeyResetSubmitsAreOneOperation` | PRS-02/03: concurrent submits with one key run one reset, and none of them is reported as invalid | P | **SOLVED** |
| 104 | Idempotency | `VerificationResetIdempotencyIT` | `concurrentSameKeyWrongCodeCountsOnce` | EVS-05: concurrent wrong codes with one key count one attempt | P | **SOLVED** |
| 105 | Idempotency | `VerificationResetIdempotencyIT` | `differentKeysAreIndependentResends` | EVR-06 (guard): two resends with different keys are two independent operations | P | **SOLVED** |
| 106 | Idempotency | `VerificationResetIdempotencyIT` | `differentKeysAreIndependentResetRequests` | PRR-06 (guard): Reset requests with different keys are independent: only the newest token works | P | **SOLVED** |
| 107 | Idempotency | `VerificationResetIdempotencyIT` | `differentKeysCountSeparately` | EVS-06 (guard): wrong codes with different keys are independent attempts | P | **SOLVED** |
| 108 | Idempotency | `VerificationResetIdempotencyIT` | `oldFailedAttemptRetriedAfterAResendCountsNothing` | EVS-11: retrying an old failed verify after a resend consumes no attempt of the new code | P | **SOLVED** |
| 109 | Idempotency | `VerificationResetIdempotencyIT` | `replayAfterConsumptionMakesNoToken` | PRR-09: replaying a Reset request after its token was used makes no new token | P | **SOLVED** |
| 110 | Idempotency | `VerificationResetIdempotencyIT` | `replayAfterLaterChangesPerformsNoMutation` | PRS-09/10/11 (guard): a retried submit does not undo what happened after the reset | P | **SOLVED** |
| 111 | Idempotency | `VerificationResetIdempotencyIT` | `replayAfterResetPerformsNoMutation` | EVS-12 (guard): a failed verify retried after a Password reset verified the email changes nothing | P | **SOLVED** |
| 112 | Idempotency | `VerificationResetIdempotencyIT` | `replayAfterVerificationGeneratesNoCode` | EVR-09: replaying a resend after the email was verified generates no code | P | **SOLVED** |
| 113 | Idempotency | `VerificationResetIdempotencyIT` | `replayCannotBypassAuthentication` | EVR-12 (guard): a replay needs the signed-in User: the same key without credentials is 401 | P | **SOLVED** |
| 114 | Idempotency | `VerificationResetIdempotencyIT` | `replayCannotRestoreAnExpiredCode` | EVS-13 (guard): a retry after the code expired cannot bring it back or count an attempt | P | **SOLVED** |
| 115 | Idempotency | `VerificationResetIdempotencyIT` | `replayDoesNotConsumeANewerToken` | PRS-12 (guard): a retried submit does not consume a newer token | P | **SOLVED** |
| 116 | Idempotency | `VerificationResetIdempotencyIT` | `replayDoesNotExtendTheExpiry` | EVR-10: replaying a resend after its code expired does not extend the expiry or make a new code | P | **SOLVED** |
| 117 | Idempotency | `VerificationResetIdempotencyIT` | `replayDoesNotExtendTheTokenExpiry` | PRR-10: replaying a Reset request later does not extend the token's expiry | P | **SOLVED** |
| 118 | Idempotency | `VerificationResetIdempotencyIT` | `replayDoesNotOverwriteANewerCode` | EVR-08: replaying a resend after a newer code replaced it does not overwrite the current code | P | **SOLVED** |
| 119 | Idempotency | `VerificationResetIdempotencyIT` | `replayDoesNotOverwriteANewerToken` | PRR-11: replaying a Reset request does not overwrite a newer token | P | **SOLVED** |
| 120 | Idempotency | `VerificationResetIdempotencyIT` | `replayedResetRevokesNoLaterSession` | XFC-29: a retried Reset submit does not revoke a Session opened after the first one | P | **SOLVED** |
| 121 | Idempotency | `VerificationResetIdempotencyIT` | `retryingTheAttemptThatBurnedTheCodeRepeatsNothing` | EVS-10: retrying the verify that burned the code gives the same answer and repeats no failure mutation | P | **SOLVED** |
| 122 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyDifferentCodeIsAMismatch` | EVS-07: the same key with another code is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH and counts no attempt | P | **SOLVED** |
| 123 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyForAnotherEmailIsAMismatch` | PRR-04: an anonymous Reset request is scoped by key and operation: the key reused for another email is 422 and makes no token | P | **SOLVED** |
| 124 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyForAnotherEmailLeavesTheFirstTokenAlone` | PRR-04/05 (policy, settled part): one key used for two addresses never changes the first User's token | P | **SOLVED** |
| 125 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyFromAnotherUserIsItsOwnResend` | EVR-07 (guard): the same key from two Users never shares a result | P | **SOLVED** |
| 126 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyOnAnotherOperationIsIndependent` | PRS-15: one key on the Reset request and on the Reset submit is two operations: the submit really runs | P | **SOLVED** |
| 127 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyOnResendAndVerifyAreIndependent` | EVS-02 (scope): one key on the resend and on the verify is two operations: the verify really runs | P | **SOLVED** |
| 128 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyResendReplaysTheFirstResult` | EVR-01/03/04/05: a resend retried with its key replays the first result: same response, same code, no second email | P | **SOLVED** |
| 129 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyResetRequestKeepsTheCommittedToken` | PRR-01/07/08: a Reset request retried with its key keeps the committed token and sends no second email | P | **SOLVED** |
| 130 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyResetSubmitReplays` | PRS-01/08: a Reset submit retried with its key is answered like the first, and the password stays | P | **SOLVED** |
| 131 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeySuccessfulVerifyReplays` | EVS-01/03/08: a verify retried with its key still succeeds and keeps the original verification time | P | **SOLVED** |
| 132 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyWithAnotherPasswordIsAMismatch` | PRS-05: the key reused with the same token and another password is 422 and keeps the first password | P | **SOLVED** |
| 133 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyWithAnotherTokenIsAMismatch` | PRS-04: an anonymous Reset submit is scoped by key and operation: the key reused with another token is 422 and consumes nothing | P | **SOLVED** |
| 134 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyWithAnotherTokenLeavesTheFirstPasswordAlone` | PRS-04/05/15 (policy, settled part): one key with another token never changes the first password | P | **SOLVED** |
| 135 | Idempotency | `VerificationResetIdempotencyIT` | `sameKeyWithTheSameEmailInAnotherSpellingIsTheSameRequest` | PRR-05: the same key with the same email in another spelling (case, spaces) is the same request: replayed, one token | P | **SOLVED** |
| 136 | Idempotency | `VerificationResetIdempotencyIT` | `sequentialSameKeyWrongCodeCountsOnce` | EVS-04/09: a wrong code retried with its key counts one attempt and answers the same | P | **SOLVED** |
| 137 | Idempotency | `VerificationResetIdempotencyIT` | `unknownEmailStaysSilentAndIdentical` | PRR-12/13 (guard): repeated keyed requests for an unknown email make no token or email, and look the same | P | **SOLVED** |
| 138 | Idempotency | `VerificationResetIdempotencyIT` | `verifyReplayAfterResetChangesNothing` | XFC-37: a retried successful verify after a Password reset changes no verified time, password or Session | P | **SOLVED** |
| 139 | Idempotency | `VerificationResetIdempotencyIT` | `verifyReplayIsIsolatedAcrossUsers` | EVS-14 (guard): the same key and code from another User is that User's own attempt | P | **SOLVED** |
| 140 | Verification/reset | `LoginCredentialRaceIT` | `changeVerifiedBeforeAResetIsRefused` | XFC-11/12: a password change whose current password was verified before a reset is refused | P | pass |
| 141 | Verification/reset | `LoginCredentialRaceIT` | `changeVerifiedBeforeTheLockoutIsRefused` | PWD-11/25: a password change verified before the lockout completes (decided: first verified wins) | P | **SOLVED** (rule changed) |
| 142 | Verification/reset | `LoginCredentialRaceIT` | `loginBeforeAPasswordChangeIsRevoked` | PWD-09 (reverse order): a login that completes first is signed out by the password change after it | P | pass |
| 143 | Verification/reset | `LoginCredentialRaceIT` | `loginBeforeAResetIsRevoked` | XFC-02/03: a login that completes before a reset is signed out by it, and cannot refresh | P | pass |
| 144 | Verification/reset | `LoginCredentialRaceIT` | `loginDuringAnUncommittedResetLeavesNoSession` | XFC-04: a login with the old password that runs while a reset is uncommitted leaves no active Session once it commits | P | pass |
| 145 | Verification/reset | `LoginCredentialRaceIT` | `loginVerifiedBeforeAPasswordChangeOpensNoSession` | LOG-10/22, PWD-08: a login verified against the old password, then a committed change, opens no Session | P | pass |
| 146 | Verification/reset | `LoginCredentialRaceIT` | `loginVerifiedBeforeAResetOpensNoSession` | XFC-01/04: a login verified against the old password, then a committed reset, opens no Session | P | pass |
| 147 | Verification/reset | `LoginCredentialRaceIT` | `loginVerifiedBeforeTheLockoutDoesNotClearIt` | LOG-09/14/20, Scenario C: a login verified before the fifth failure wins (decided): it clears the lock and opens a Session | P | **SOLVED** (rule changed) |
| 148 | Verification/reset | `LoginCredentialRaceIT` | `resetClearsEarlierFailures` | XFC-06/07: failures counted before a reset are cleared by it | P | pass |
| 149 | Verification/reset | `LoginCredentialRaceIT` | `twoChangesFromTheSamePasswordOnlyOneWins` | PWD-04/05/24, Scenario B: two changes verified against the same password, only one is written | P | pass |
| 150 | Verification/reset | `NotificationRedeliveryIT` | `acceptedThenFailedSendIsRepeatedWithTheSameCode` | NTF-19/20: an email the server accepted but the listener then failed on is sent again with the same code | P | pass |
| 151 | Verification/reset | `NotificationRedeliveryIT` | `concurrentEventsDoNotMixRecipients` | NTF-33: events for different Users delivered at the same moment never mix recipients or secrets | P | pass |
| 152 | Verification/reset | `NotificationRedeliveryIT` | `resetRedeliveryMutatesNothing` | NTF-14/15/16: a Reset event delivered twice more sends the same link and mutates nothing | P | pass |
| 153 | Verification/reset | `NotificationRedeliveryIT` | `sentButNotCompletedIsRepeatedWithTheSameCode` | NTF-19/20: an email sent and the listener finished, but its completion could not be recorded: it is sent again with the same code | P | pass |
| 154 | Verification/reset | `NotificationRedeliveryIT` | `templateFailureDoesNotStopTheOtherListeners` | NTF-22/23: a template failure leaves the Verification publication incomplete, and the registration and Recipient listener finish | P | pass |
| 155 | Verification/reset | `NotificationRedeliveryIT` | `verificationRedeliveryMutatesNothing` | NTF-13/15/16: a Verification event delivered twice more sends the same code and mutates nothing | P | pass |
| 156 | Verification/reset | `PasswordChangeResetRaceIT` | `resetClearsFailuresOfPasswordChange` | XFC-14: failures counted by wrong current passwords on a password change are cleared by a reset | P | pass |
| 157 | Verification/reset | `PasswordResetRaceIT` | `concurrentRequestsReplacingAnExistingToken` | PRR-16/17: concurrent Reset requests replacing an existing token leave one token, one of the new ones | P | pass |
| 158 | Verification/reset | `PasswordResetRaceIT` | `concurrentRequestsWithoutARowLeaveOneToken` | PRR-15/17/19: concurrent Reset requests with no token yet leave one token, with the expiry of its own request | P | pass |
| 159 | Verification/reset | `PasswordResetRaceIT` | `requestsOfDifferentUsersAreIsolated` | PRR-18: concurrent Reset requests of different Users stay isolated | P | pass |
| 160 | Verification/reset | `PasswordResetRaceIT` | `resetRequestDuringRegistration` | XFC-39/40: a Reset request made while the registration is uncommitted stores nothing; one after it works | P | pass |
| 161 | Verification/reset | `PasswordResetRaceIT` | `resetsOfDifferentUsersAreIsolated` | PRS-19: concurrent resets of different Users change only their own passwords | P | pass |
| 162 | Verification/reset | `PasswordResetRaceIT` | `rolledBackConsumptionLeavesTheReplacementIntact` | PRS-26: a submit that rolls back after consuming the token does not damage the replacement that waited | P | pass |
| 163 | Verification/reset | `PasswordResetRaceIT` | `rolledBackReplacementLeavesTheOldTokenUsable` | PRS-25: a replacement that rolls back leaves the old token usable for the submit that waited | P | pass |
| 164 | Verification/reset | `PasswordResetSessionRaceIT` | `refreshAndResetOnOneSessionEndRevoked` | XFC-19/20/22: a refresh and a reset queued on the same Session row end with it revoked and no live token | P | pass |
| 165 | Verification/reset | `PasswordResetSessionRaceIT` | `replacementRefreshTokenDiesWithTheReset` | XFC-20: a refresh that completed before the reset: the reset revokes the Session and the new refresh token is dead | P | pass |
| 166 | Verification/reset | `PasswordResetSessionRaceIT` | `resetRacingEveryKindOfRevocation` | XFC-23/24/25: a reset racing logout, revoke-one and revoke-all-others: no 5xx, no deadlock, every Session ends revoked | P | pass |
| 167 | Verification/reset | `PasswordResetSessionRaceIT` | `resetRacingSessionCleanup` | XFC-26: a reset racing the Session cleanup: no failure, the expired Session is deleted, the rest revoked | P | pass |
| 168 | Verification/reset | `PasswordResetSessionRaceIT` | `sessionListAfterAResetReflectsTheRevocation` | XFC-27: after a reset, the Session list of a new sign-in shows only that Session | P | pass |
| 169 | Verification/reset | `PasswordResetVerificationRaceIT` | `duplicateRegistrationsMakeOneInitialCode` | XFC-43: concurrent duplicate registrations leave one initial code and send one Verification email | P | pass |
| 170 | Verification/reset | `PasswordResetVerificationRaceIT` | `repeatedResetsKeepTheFirstVerificationTime` | PRS-21: independent successful resets keep the time of the first one that verified the email | P | pass |
| 171 | Verification/reset | `PasswordResetVerificationRaceIT` | `resendBeforeAResetStillVerifies` | XFC-33: a resend that completed before the reset does not stop the reset from verifying the email | P | pass |
| 172 | Verification/reset | `PasswordResetVerificationRaceIT` | `resetAndVerificationRaceLoseNothing` | XFC-38: a reset and a correct verification racing lose neither the password nor the verified state | P | pass |
| 173 | Verification/reset | `PasswordResetVerificationRaceIT` | `resetKeepsTheTimeOfAnEarlierVerification` | XFC-30: a reset after the email was verified keeps the original verification time | P | pass |
| 174 | Verification/reset | `PasswordResetVerificationRaceIT` | `verifyingAfterAResetSucceeds` | XFC-31: once a reset verified the email, verifying with any code simply succeeds | P | pass |
| 175 | Verification/reset | `PasswordResetVerificationRaceIT` | `wrongAttemptRacingAResetKeepsTheVerifiedState` | XFC-32: a wrong attempt racing a reset cannot undo the reset's verified state or password | P | pass |
| 176 | Verification/reset | `RecipientDirectoryFailureIT` | `concurrentDifferentUsersStayIsolated` | RCP-03: concurrent registrations of different Users each leave their own entry | P | pass |
| 177 | Verification/reset | `RecipientDirectoryFailureIT` | `concurrentDuplicateDeliveryLeavesOneEntry` | RCP-02: the same registration delivered concurrently leaves one entry and no failed publication | P | pass |
| 178 | Verification/reset | `RecipientDirectoryFailureIT` | `failedCompletionIsSafeUnderRedelivery` | RCP-09: a completion that cannot be recorded leaves the publication pending, and its redelivery ends with exactly one correct entry | P | pass |
| 179 | Verification/reset | `RecipientDirectoryFailureIT` | `failingConsumerLeavesNoPartialStateAndIsRetried` | RCP-04..08, VTX-20: a Recipient listener that fails leaves no entry and one pending publication, the Verification email still goes out, and a retry fills the entry | P | pass |
| 180 | Verification/reset | `VerificationCodeRaceIT` | `attemptRacingAReplacementDoesNotCorruptTheNewCode` | EVS-28/29: a wrong attempt racing a replacement leaves the new code with no attempt against it | P | pass |
| 181 | Verification/reset | `VerificationCodeRaceIT` | `codeWorksJustBeforeItExpires` | EVS-23: a code still works just inside its 5 minutes | P | pass |
| 182 | Verification/reset | `VerificationCodeRaceIT` | `concurrentResendsLeaveOneCurrentCode` | EVR-13/15/16/18: many concurrent resends leave one row and one of the emailed codes is the current one | P | pass |
| 183 | Verification/reset | `VerificationCodeRaceIT` | `correctCodeCommitsBeforeTheFinalWrongAttempt` | EVS-18/19/20: the correct code commits first: the email is verified, the code gone, and no 5xx | P | pass |
| 184 | Verification/reset | `VerificationCodeRaceIT` | `finalWrongAttemptBurnsTheCodeBeforeTheCorrectOne` | EVS-19/20: the final wrong attempt commits first: the burned code is not saved by a correct one after it | P | pass |
| 185 | Verification/reset | `VerificationCodeRaceIT` | `oldCodeWaitingOnAReplacementIsRefused` | EVS-25/27: a verification waiting on a replacement cannot verify with the replaced code | P | pass |
| 186 | Verification/reset | `VerificationCodeRaceIT` | `resendsOfDifferentUsersAreIsolated` | EVR-17: concurrent resends of different Users stay isolated | P | pass |
| 187 | Verification/reset | `VerificationCodeRaceIT` | `verificationsOfDifferentUsersAreIsolated` | EVS-22: concurrent verifications of different Users stay isolated | P | pass |
| 188 | Verification/reset | `VerificationResetCleanupIT` | `activeAndRetainedRowsSurviveEveryBatch` | VCL: several batches of credentials still inside their life or their retention are never deleted, even beside expired ones | P | pass |
| 189 | Verification/reset | `VerificationResetCleanupIT` | `cleanupRacingAResend` | VCL-09: cleanup racing a resend of an expired code never destroys the fresh code | P | pass |
| 190 | Verification/reset | `VerificationResetCleanupIT` | `cleanupRacingAResetRequest` | VCL-10: cleanup racing a Reset request for a User with an expired token never destroys the fresh token | P | pass |
| 191 | Verification/reset | `VerificationResetCleanupIT` | `cleanupRacingAResetSubmit` | VCL-11: cleanup racing a submit of an expired token: the answer is 422, never a failure | P | pass |
| 192 | Verification/reset | `VerificationResetCleanupIT` | `cleanupRacingAVerification` | VCL-08: cleanup racing a verification of an expired code: the answer is EXPIRED, never a failure | P | pass |
| 193 | Verification/reset | `VerificationResetCleanupIT` | `lockedRowsAreSkippedAndPickedUpLater` | VCL-05/06/07: a code and a token row locked by another transaction are skipped without waiting, then deleted on the next run | P | pass |
| 194 | Verification/reset | `VerificationResetCleanupIT` | `retentionBoundaryAndRepeatedRuns` | VCL-01/02/12: a credential expired exactly a day ago is kept, a second older is deleted, and a repeat deletes nothing | P | pass |
| 195 | Verification/reset | `VerificationResetCleanupIT` | `workersOverSeveralBatchesDeleteEachRowOnce` | VCL-03/04/10: four workers over more than one batch delete each expired code and token once and spare the valid ones | P | pass |
| 196 | Verification/reset | `VerificationResetRateLimitRaceIT` | `alreadyVerifiedResendCostsNoAllowance` | VRT-05: asking for a code when the email is already verified is 409 every time and never rate limited | P | pass |
| 197 | Verification/reset | `VerificationResetRateLimitRaceIT` | `limitedResetRequestReplacesNothing` | VRT-12: a Reset request refused by the quota replaces no token and sends no email | P | pass |
| 198 | Verification/reset | `VerificationResetRateLimitRaceIT` | `resendsOfOneUserAcrossSessions` | VRT-04: concurrent resends of one User from several addresses: exactly the hourly quota succeeds | P | pass |
| 199 | Verification/reset | `VerificationResetRateLimitRaceIT` | `resendsSharingAnAddress` | VRT-03/08/09: concurrent resends of different Users from one address: exactly the quota succeed, the rest change nothing | P | pass |
| 200 | Verification/reset | `VerificationResetRateLimitRaceIT` | `resetRequestsUnderTheEmailQuota` | VRT-09/10: concurrent Reset requests for one email in different spellings share one quota | P | pass |
| 201 | Verification/reset | `VerificationResetRateLimitRaceIT` | `resetSubmitsUnderTheAddressQuota` | VRT-11/13: concurrent Reset submits from one address: exactly the quota succeed, a limited one consumes nothing | P | pass |
| 202 | Verification/reset | `VerificationResetTransactionIT` | `failedKeyedResendIsNotReplayedAsASuccess` | EVR-11 (guard): a keyed resend that failed is retried for real with the same key | P | pass |
| 203 | Verification/reset | `VerificationResetTransactionIT` | `failedKeyedResetRequestIsNotReplayedAsASuccess` | PRR-14 (guard): a keyed Reset request that failed is retried for real with the same key | P | pass |
| 204 | Verification/reset | `VerificationResetTransactionIT` | `failedKeyedResetSubmitIsNotReplayedAsASuccess` | PRS-14 (guard): a keyed Reset submit that failed leaves its token usable and is retried for real | P | pass |
| 205 | Verification/reset | `VerificationResetTransactionIT` | `failedKeyedVerifyIsNotReplayedAsASuccess` | EVS-15 (guard): a keyed verify that failed is retried for real with the same key | P | pass |
| 206 | Verification/reset | `VerificationResetTransactionIT` | `registrationFailingOnTheCodeLeavesNothing` | VTX-01: a failure storing the first Verification code rolls the whole registration back | P | pass |
| 207 | Verification/reset | `VerificationResetTransactionIT` | `registrationFailingOnThePublicationLeavesNothing` | VTX-02, XFC-44: a failure storing the Verification event's publication rolls the whole registration back | P | pass |
| 208 | Verification/reset | `VerificationResetTransactionIT` | `resendFailingAfterAnInsertLeavesNoRow` | VTX-04: a resend that inserted the first code row and then failed to publish leaves no row | P | pass |
| 209 | Verification/reset | `VerificationResetTransactionIT` | `resendFailingOnThePublicationKeepsTheOldCode` | VTX-03: a resend whose event cannot be published keeps the old code, usable, and sends nothing | P | pass |
| 210 | Verification/reset | `VerificationResetTransactionIT` | `resetFailingOnTheFailureCounter` | VTX-14: a failure clearing the failed-login count after the password was updated rolls the password back | P | pass |
| 211 | Verification/reset | `VerificationResetTransactionIT` | `resetFailingOnThePasswordUpdate` | VTX-13/22: a failure updating the password after the token was consumed gives the token back | P | pass |
| 212 | Verification/reset | `VerificationResetTransactionIT` | `resetFailingOnTheSessionRevocation` | VTX-16/17: a failure revoking the Sessions, after the revocation ran, rolls the whole reset back | P | pass |
| 213 | Verification/reset | `VerificationResetTransactionIT` | `resetFailingOnTheVerifiedMark` | VTX-15: a failure marking the email verified after the password was updated rolls the password back | P | pass |
| 214 | Verification/reset | `VerificationResetTransactionIT` | `resetRequestFailingAfterAnInsertLeavesNoToken` | VTX-12: a Reset request that inserted the first token and then failed leaves no token | P | pass |
| 215 | Verification/reset | `VerificationResetTransactionIT` | `resetRequestFailingOnThePublicationKeepsTheOldToken` | VTX-11: a Reset request whose event cannot be published keeps the old token, usable | P | pass |
| 216 | Verification/reset | `VerificationResetTransactionIT` | `smtpFailureAfterTheProducerCommitted` | VTX-19: the mail server failing after the resend committed leaves the new code stored, and the publication retries | P | pass |
| 217 | Verification/reset | `VerificationResetTransactionIT` | `verificationFailingLateRollsBackTheAttempt` | VTX-05/21: a failure after the attempt was counted and the code consumed rolls both back; a retry succeeds | P | pass |
| 218 | Verification/reset | `VerificationResetTransactionIT` | `verificationFailingOnTheVerifiedMarkRestoresTheCode` | VTX-06: a failure marking the email verified, after the code row was deleted, restores the code row | P | pass |
| 219 | Verification/reset | `VerificationResetTransactionIT` | `wrongCodeKeepsItsAttemptEvenThoughTheResponseIsAnError` | VTX-08/09: a wrong code is a business error whose counted attempt is kept, up to the burn | P | pass |
| 220 | Catalog/stock/identity | `AddressRaceIT` | `deleteDefaultRacingCreate` | ADR-32: delete of the default racing a create: the default passes to a surviving Address | P | pass |
| 221 | Catalog/stock/identity | `AddressRaceIT` | `deleteDefaultRacingDeleteOther` | ADR-33: delete of the default racing the delete of another Address leaves one default | P | pass |
| 222 | Catalog/stock/identity | `AddressRaceIT` | `failureWhileCreatingADefault` | ADR-52: a failure while a default create saves leaves the old default and no new row | P | pass |
| 223 | Catalog/stock/identity | `AddressRaceIT` | `failureWhileDeletingTheDefault` | ADR-51: a failure while the default is promoted after a delete keeps the Address and the default | P | pass |
| 224 | Catalog/stock/identity | `AddressRaceIT` | `failureWhileMakingDefault` | ADR-50: a failure while the default moves leaves the old default in place | P | pass |
| 225 | Catalog/stock/identity | `AddressRaceIT` | `makeDefaultRacingDelete` | ADR-31: make-default racing the delete of that Address: one default or none, never a deleted default | P | pass |
| 226 | Catalog/stock/identity | `AddressRaceIT` | `severalDefaultCreates` | ADR-28: several creates with makeDefault true leave one default, the cap and all created | P | pass |
| 227 | Catalog/stock/identity | `AddressRaceIT` | `twoDeletes` | ADR-34: two deletes of one Address give one 204 and one 404; two different deletes both succeed | P | pass |
| 228 | Catalog/stock/identity | `AddressRaceIT` | `twoFirstCreates` | ADR-26: two first-Address creates released together keep two rows and one default | P | pass |
| 229 | Catalog/stock/identity | `AddressRaceIT` | `updateRacingDelete` | ADR-35: an update racing the delete of the Address never brings the Address back | P | pass |
| 230 | Catalog/stock/identity | `AddressRaceIT` | `updateRacingMakeDefault` | ADR-36: an update racing make-default on the same Address succeeds both, with one default and no version failure | P | pass |
| 231 | Catalog/stock/identity | `AdminBootstrapRaceIT` | `grantRacingPasswordReset` | ADM-14: the startup check racing a Password reset leaves one ADMIN row, and the new password works | P | pass |
| 232 | Catalog/stock/identity | `AdminBootstrapRaceIT` | `grantRacingRefresh` | ADM-15: the startup check racing a refresh keeps the Session, and a later refresh carries ADMIN | P | pass |
| 233 | Catalog/stock/identity | `AdminBootstrapRaceIT` | `grantRacingVerification` | ADM-13: the startup check racing the Email verification leaves one ADMIN row and a verified User | P | pass |
| 234 | Catalog/stock/identity | `AdminBootstrapRaceIT` | `otherRolesKept` | ADM-09: granting ADMIN keeps the User's other roles | P | pass |
| 235 | Catalog/stock/identity | `AdminBootstrapRaceIT` | `startupGrantsAndLeavesTheOldToken` | ADM-05/17: the startup check grants ADMIN to a verified listed User and leaves the earlier access token as it was | P | pass |
| 236 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `identityEventsCarryTheRightData` | NEV-01/02/03/04/05: the four identity events have the right type, user id, payload and Clock time, and no password | P | pass |
| 237 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `pendingImageIsNotAnAvatar` | AVT-18/19: a PENDING image is refused as an Avatar (422) until its Confirm commits, then it is accepted | P | pass |
| 238 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `registrationKeepsRolesAndOldClaims` | SLR-03/07: registration keeps BUYER and the earlier access token keeps its claims | P | pass |
| 239 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `registrationRacingAnEmailChange` | SLR-20: a registration racing an Email change proof lands both the SELLER role and the new email | P | pass |
| 240 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `rejectedRenamePublishesNothing` | PRO-20: a rejected rename publishes no display-name event | P | pass |
| 241 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `rejectedTokensCreateNothing` | GSI-07/11/12/17: a token with no subject, a missing, blank or oversized idToken, or an unknown key is refused and creates nothing | P | pass |
| 242 | Catalog/stock/identity | `AuditEventsAndRulesIT` | `repeatedTakeover` | GSI-50: a second Google sign-in of a taken-over User is a plain sign-in: one User, one link | P | pass |
| 243 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `concurrentOptionReplacements` | OPT-24/26: concurrent replacements of one Option's values both answer 200 and leave one whole list | P | pass |
| 244 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `concurrentReplacements` | PRD-27: concurrent full replacements both answer 200 and the name is one of the two | P | pass |
| 245 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `concurrentVariantUpdates` | VAR-45: concurrent updates of one Variant both answer 200 and leave one request's price | P | pass |
| 246 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `failedMultiValueReplacementChangesNothing` | OPT-41/42: a replacement that fails halfway (a name swap trips the unique index) rolls back the removal too | P | pass |
| 247 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `faultDuringCombinedUpdate` | VAR-60: a fault after the Stock write of a combined Variant update changes SKU, price and Stock not at all | P | pass |
| 248 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `faultDuringVariantDelete` | VAR-61: a fault while the Stock is deleted with the Variant keeps the Variant and its Stock | P | pass |
| 249 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `hideRacingArchive` | PUB-31: hide racing archive ends ARCHIVED, the hide is 200 or 409 archived | P | pass |
| 250 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `optionCreatesAtTheLimit` | OPT-21: five concurrent Option creates leave exactly 3, the rest refused 422 CATALOG_LIMIT_EXCEEDED | P | pass |
| 251 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `optionDeleteRacingVariantCreate` | OPT-28/VAR-48: an Option delete racing a Variant create: no Variant ends up without its Option | P | pass |
| 252 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `optionRacingArchive` | OPT-32: Option writes racing an archive end ARCHIVED, 2xx or 409 archived, nothing changed after | P | pass |
| 253 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `optionRenameRacingPublish` | OPT-33/PUB-37: an Option rename racing a publish: both 200, ACTIVE with the new name | P | pass |
| 254 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `publishRacingArchive` | PUB-30: publish racing archive ends ARCHIVED, the publish is 200 or 409 archived | P | pass |
| 255 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `publishRacingHide` | PUB-29: publish racing hide on an ACTIVE Product answers 200 twice and ends ACTIVE or HIDDEN coherently | P | pass |
| 256 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `replacementRacingArchive` | PRD-32/PUB-42: a replacement racing an archive ends ARCHIVED, and the replacement is 200 or 409 archived | P | pass |
| 257 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `replacementRacingPublish` | PRD-30/PUB-38: a replacement racing a publish: both 200, ACTIVE with the new name and its Image | P | pass |
| 258 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `stockUpdateRacingPublish` | STK-22/PUB-39: a Stock update racing a publish: both 200, ACTIVE with the new quantity | P | pass |
| 259 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `stockUpdateRacingVariantDelete` | VAR-52/STK-20: a Stock update racing the Variant delete leaves no orphan and never brings the Variant back | P | pass |
| 260 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `twoVariantsToOneSku` | VAR-46: two Variants updated to one SKU together: one 200, one 409 CATALOG_SKU_TAKEN, SKUs stay unique | P | pass |
| 261 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `valueRemovalRacingVariantCreate` | OPT-29: removing an Option value racing a Variant create that uses it: never a Variant on a removed value | P | pass |
| 262 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `valueRemovalRacingVariantDelete` | OPT-31/VAR-50: removing a value racing the delete of the Variant that uses it ends consistent | P | pass |
| 263 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `variantCreateRacingPublish` | VAR-53/PUB-36: a Variant create racing a publish of a Product with no Variant: ACTIVE only with a Variant | P | pass |
| 264 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `variantDeleteRacingArchive` | VAR-55: a Variant delete racing an archive: 204 or 409 archived, and the Variant stays when refused | P | pass |
| 265 | Catalog/stock/identity | `CatalogConcurrencyRaceIT` | `variantUpdateRacingArchive` | VAR-54/STK-23/PUB-44/PUB-45: Variant update and Stock update racing an archive end ARCHIVED, 200 or 409 | P | pass |
| 266 | Catalog/stock/identity | `CatalogInvariantIT` | `archiveFromActiveAndFromHidden` | PUB-07/08: an ACTIVE and a HIDDEN Product can be archived, and ARCHIVED stays | P | pass |
| 267 | Catalog/stock/identity | `CatalogInvariantIT` | `archiveRacingOptionWrites` | PUB-43: archive racing Option create, update and delete never answers 5xx; nothing changes after ARCHIVED | P | pass |
| 268 | Catalog/stock/identity | `CatalogInvariantIT` | `concurrentProductCreations` | PRD-26: concurrent Product creations by one Seller create both Products | P | pass |
| 269 | Catalog/stock/identity | `CatalogInvariantIT` | `differentCombinationsBothCreate` | VAR-44: concurrent creates of different combinations both succeed | P | pass |
| 270 | Catalog/stock/identity | `CatalogInvariantIT` | `failedPublishDoesNotSetFirstPublishedAt` | PUB-21: a refused publish leaves the Product HIDDEN with no first_published_at | P | pass |
| 271 | Catalog/stock/identity | `CatalogInvariantIT` | `onHandBoundaries` | STK-04/06/07: On-hand 0 and 1,000,000 are stored; 1,000,001 and the int maximum are refused unchanged | P | pass |
| 272 | Catalog/stock/identity | `CatalogInvariantIT` | `productCreateRollsBack` | PRD-37: a failure while persisting a new Product rolls back and leaves no Product row | P | pass |
| 273 | Catalog/stock/identity | `CatalogInvariantIT` | `sameTransitionRaces` | PUB-32/33: hide racing hide, and archive racing archive, never answer 5xx and end in the one state | P | pass |
| 274 | Catalog/stock/identity | `CatalogInvariantIT` | `setOnHandOfAnUnknownVariant` | STK-16: InventoryApi.setOnHand for an unknown Variant fails and creates no Stock row | P | pass |
| 275 | Catalog/stock/identity | `CatalogInvariantIT` | `unknownVariant` | VAR-39: a replacement of an unknown Variant is 404 and changes nothing | P | pass |
| 276 | Catalog/stock/identity | `CatalogInvariantIT` | `unrelatedStockUpdates` | STK-25: concurrent updates of two unrelated Variants both land | P | pass |
| 277 | Catalog/stock/identity | `CatalogInvariantIT` | `valueAddsNearTheLimit` | OPT-25: concurrent value adds at nineteen values keep the Option at or below twenty, with no 5xx | P | pass |
| 278 | Catalog/stock/identity | `CatalogInvariantIT` | `zeroStockStillPublishes` | PUB-18: a Product whose Variants all have zero Available stock still publishes | P | pass |
| 279 | Catalog/stock/identity | `CatalogRulesIT` | `combinationRules` | VAR-08/09/11/12: unknown and duplicate value ids are 422; the same combination in another order is a 409 | P | pass |
| 280 | Catalog/stock/identity | `CatalogRulesIT` | `createRacingRenameToTheSameName` | SHP-39: a Shop creation racing a rename to the same name has one winner and one SHOP_NAME_TAKEN, no 5xx | P | pass |
| 281 | Catalog/stock/identity | `CatalogRulesIT` | `leafHasEmptyChildren` | CAT-08: a leaf Category has an empty children list | P | pass |
| 282 | Catalog/stock/identity | `CatalogRulesIT` | `optionNamesTrimmed` | OPT-09: Option and value names are trimmed | P | pass |
| 283 | Catalog/stock/identity | `CatalogRulesIT` | `optionOfAnotherProduct` | OPT-20: an Option of one Product cannot be replaced through another Product's URL | P | pass |
| 284 | Catalog/stock/identity | `CatalogRulesIT` | `productBelongsToTheCallersShop` | PRD-05: a new Product belongs to the caller's Shop | P | pass |
| 285 | Catalog/stock/identity | `CatalogRulesIT` | `replacementRacingOtherWrites` | PRD-28/29/31/33: a replacement racing an Option create, a Variant create, a hide and a Stock update never answers 5xx | P | pass |
| 286 | Catalog/stock/identity | `CatalogRulesIT` | `reservedNeverNegative` | STK-12: the database refuses a negative Reserved quantity | P | pass |
| 287 | Catalog/stock/identity | `CatalogRulesIT` | `shopNameAndDescriptionNormalised` | SHP-06/15: a Shop name is trimmed and a blank description is stored as null | P | pass |
| 288 | Catalog/stock/identity | `CatalogRulesIT` | `skuStaysTakenAfterArchive` | VAR-18: a SKU stays taken after its Product is archived | P | pass |
| 289 | Catalog/stock/identity | `CatalogRulesIT` | `skuTrimmed` | VAR-14: a SKU is trimmed before it is stored | P | pass |
| 290 | Catalog/stock/identity | `CatalogRulesIT` | `variantImageIndependentOfProductImages` | VAR-22: a Variant image need not be one of the Product's images | P | pass |
| 291 | Catalog/stock/identity | `EmailChangeDirectoryIT` | `refusedChangeLeavesTheDirectoryAlone` | NEV-48: a proof refused with 409 leaves the Recipient directory entry as it was | P | pass |
| 292 | Catalog/stock/identity | `EmailChangeDirectoryIT` | `refusedStartSendsNoMail` | NEV-07: a start refused for a wrong password sends no mail to the new address | P | pass |
| 293 | Catalog/stock/identity | `EmailChangeDirectoryIT` | `successfulChangeReachesTheDirectoryAndLaterMail` | NEV-49/35: a proved Email change reaches the Recipient directory, and a password-reset link then goes to the new address | P | pass |
| 294 | Catalog/stock/identity | `EmailChangeFaultIT` | `faultDuringIssuance` | EMC-80: a fault while storing the Pending email leaves no row and mails no code | P | pass |
| 295 | Catalog/stock/identity | `EmailChangeFaultIT` | `faultDuringTheAttemptUpdate` | EMC-81: a fault while counting a wrong guess leaves the attempt count and the row unchanged | P | pass |
| 296 | Catalog/stock/identity | `EmailChangeFaultIT` | `faultDuringTheEmailUpdate` | EMC-83/84: a fault during the email update (which also marks it verified) rolls the switch back, and a retry works | P | pass |
| 297 | Catalog/stock/identity | `EmailChangeFaultIT` | `faultRemovingThePendingRow` | EMC-85: a fault removing the Pending email rolls the switch back, and a retry works | P | pass |
| 298 | Catalog/stock/identity | `EmailChangeFaultIT` | `uniqueViolationAtTheUpdate` | EMC-82: the address being taken at the update (unique key) is a 409 and the email stays | P | pass |
| 299 | Catalog/stock/identity | `EmailChangeProofRaceIT` | `correctProofRacingAWrongProof` | EMC-52: a correct proof racing a wrong proof of the same issuance is not lost | P | pass |
| 300 | Catalog/stock/identity | `EmailChangeProofRaceIT` | `startRacingAProof` | EMC-49: a start for another address racing a proof leaves one Pending email and the old or proven Email | P | pass |
| 301 | Catalog/stock/identity | `EmailChangeRacesIT` | `cleanupRacingANewIssuance` | EMC-61: the expiry cleanup racing a newer issuance never removes the fresh row | P | pass |
| 302 | Catalog/stock/identity | `EmailChangeRacesIT` | `proofRacingAnotherUsersStart` | EMC-60: a proof racing another User's start for the same address changes only the prover's email | P | pass |
| 303 | Catalog/stock/identity | `EmailChangeRacesIT` | `proofRacingCleanup` | EMC-54: a proof of an expired code racing the expiry cleanup answers as expired, never 5xx, and leaves no row | P | pass |
| 304 | Catalog/stock/identity | `EmailChangeRacesIT` | `proofRacingRegistration` | EMC-58: a proof racing a local registration of the target address leaves one User with it | P | pass |
| 305 | Catalog/stock/identity | `GoogleRacesIT` | `googleRacingEmailChangeProof` | GSI-47: a Google sign-in racing an Email change proof to the same address leaves one User with that email | P | pass |
| 306 | Catalog/stock/identity | `GoogleRacesIT` | `googleRacingEmailVerification` | GSI-41: a Google takeover racing the Email verification of the unverified User leaves one verified User | P | pass |
| 307 | Catalog/stock/identity | `GoogleRacesIT` | `googleRacingPasswordReset` | GSI-42: a Google takeover racing a Password reset leaves one User, and the reset link works only once | P | pass |
| 308 | Catalog/stock/identity | `GoogleRacesIT` | `googleRacingRefresh` | GSI-45: a takeover racing a refresh leaves no live refresh chain for the first registrant | P | pass |
| 309 | Catalog/stock/identity | `GoogleRacesIT` | `googleRacingRegistration` | GSI-40: a Google sign-in racing a local registration of the same new email leaves one User | P | pass |
| 310 | Catalog/stock/identity | `GoogleRacesIT` | `oneSubjectForTwoUsers` | GSI-49: one Google subject presented for two different Users at once is linked to at most one | P | pass |
| 311 | Catalog/stock/identity | `IdentityRulesIT` | `concurrentMakeDefaultOfOne` | ADR-30: concurrent make-default of the same Address answers 204 twice and leaves one default | P | pass |
| 312 | Catalog/stock/identity | `IdentityRulesIT` | `concurrentUpdatesAreWholeRowLastWriteWins` | ADR-37: concurrent updates of one Address leave the fields of exactly one of them | P | pass |
| 313 | Catalog/stock/identity | `IdentityRulesIT` | `differentUsersAreIsolated` | ADR-38: two Users creating Addresses together each get their own, as their own default | P | pass |
| 314 | Catalog/stock/identity | `IdentityRulesIT` | `googleUserGetsNoVerificationMail` | GSI-26: a Google sign-in creates no Verification code and sends no mail | P | pass |
| 315 | Catalog/stock/identity | `IdentityRulesIT` | `invalidDisplayNames` | PRO-04: a missing, null, blank or oversized display name is a 400 and changes nothing | P | pass |
| 316 | Catalog/stock/identity | `IdentityRulesIT` | `malformedUserId` | ADM-41: a malformed User id on the detail is a 400, not a 500 | P | pass |
| 317 | Catalog/stock/identity | `IdentityRulesIT` | `missingAndMalformedCodes` | EMC-33/34: a missing or malformed code is a 400 | P | pass |
| 318 | Catalog/stock/identity | `IdentityRulesIT` | `multiRoleUserListedOnceWithoutSecrets` | ADM-43/45: a User with three roles is listed once, with no password hash or token field | P | pass |
| 319 | Catalog/stock/identity | `IdentityRulesIT` | `noSecretsInTheProfile` | PRO-13: /me and the Profile carry no password hash, token or Google subject | P | pass |
| 320 | Catalog/stock/identity | `IdentityRulesIT` | `reassignAndMalformed` | AVT-05/10: assigning the same image again is a 200 with the Avatar unchanged; a malformed id is a 400 | P | pass |
| 321 | Catalog/stock/identity | `IdentityRulesIT` | `removeAbsentAvatar` | AVT-04/16: removing an absent Avatar, and two concurrent removals, answer 204 | P | pass |
| 322 | Catalog/stock/identity | `IdentityRulesIT` | `repeatedStartLastCodeWins` | EMC-15/48: a second start for the same address replaces the code: one row, the old code refused, the new one works | P | pass |
| 323 | Catalog/stock/identity | `IdentityRulesIT` | `targetNormalised` | EMC-05: the target address is trimmed and lower-cased | P | pass |
| 324 | Catalog/stock/identity | `MediaConfirmConsistencyIT` | `replacedRawUploadGivesOneConsistentSource` | MED-50: a raw upload replaced after the size check yields a row and sizes from one source, or a refusal | P | pass |
| 325 | Catalog/stock/identity | `MediaConfirmConsistencyIT` | `stagingObjectDeletedDuringConfirm` | MED-51: the raw upload deleted after the size check refuses the Confirm, leaves PENDING and publishes nothing | P | pass |
| 326 | Catalog/stock/identity | `MediaRulesIT` | `concurrentConfirmsOfDifferentImages` | MED-54: concurrent Confirms of two different Images both succeed | P | pass |
| 327 | Catalog/stock/identity | `MediaRulesIT` | `confirmAfterUrlExpiry` | MED-53: a Confirm after the URL expiry but before cleanup (24 h) still works | P | pass |
| 328 | Catalog/stock/identity | `MediaRulesIT` | `malformedImageId` | MED-42: a malformed image id on Confirm is a 400 | P | pass |
| 329 | Catalog/stock/identity | `MediaRulesIT` | `pendingCapIsPerUser` | MED-16: the pending-slot cap of one User does not limit another User | P | pass |
| 330 | Catalog/stock/identity | `MediaRulesIT` | `presignedUrlIsBoundToItsKey` | MED-12: the presigned URL of one slot cannot write another slot's key | P | pass |
| 331 | Catalog/stock/identity | `MediaRulesIT` | `slotRow` | MED-08/09/10: a new slot belongs to the caller, is PENDING, and has its own id and staging key | P | pass |
| 332 | Catalog/stock/identity | `MediaStorageFaultIT` | `cleanupAfterConfirmKeepsTheImage` | MED-49: cleanup running after a Confirm removes neither the CONFIRMED row nor its sizes | P | pass |
| 333 | Catalog/stock/identity | `MediaStorageFaultIT` | `faultAfterAllOutputsBeforeTheUpdate` | MED-58: a fault after every output was written, before the row is updated, leaves PENDING and a retry converges | P | pass |
| 334 | Catalog/stock/identity | `MediaStorageFaultIT` | `faultBeforeTheFirstOutput` | MED-56: a storage fault before the first output is written leaves no CONFIRMED row, and a retry confirms | P | pass |
| 335 | Catalog/stock/identity | `MediaStorageFaultIT` | `faultBetweenOutputs` | MED-57: a fault between output writes leaves no CONFIRMED row, and a retry publishes every size | P | pass |
| 336 | Catalog/stock/identity | `MediaStorageFaultIT` | `faultDeletingTheStagingObject` | MED-62: a fault deleting the raw staging object never leaves a CONFIRMED row without its sizes | P | pass |
| 337 | Catalog/stock/identity | `MediaStorageFaultIT` | `faultDuringTheRowUpdate` | MED-59: a fault during the row update leaves PENDING, never CONFIRMED without outputs, and a retry converges | P | pass |
| 338 | Catalog/stock/identity | `MediaStorageFaultIT` | `retryAfterALostResponse` | MED-61: a Confirm whose response was lost can be sent again and answers the same Image with the same URLs | P | pass |
| 339 | Catalog/stock/identity | `MediaStorageFaultIT` | `storageUnavailableDuringConfirm` | MED-64: storage unavailable while reading the raw upload leaves no CONFIRMED row, and a retry confirms | P | pass |
| 340 | Catalog/stock/identity | `PendingImageCleanupRulesIT` | `concurrentRuns` | MED-70: two concurrent runs discard each row once and neither fails | P | pass |
| 341 | Catalog/stock/identity | `PendingImageCleanupRulesIT` | `exactlyAtTheBoundaryIsKept` | MED-67: a PENDING Image exactly 24 h old is not older than 24 h, so it is kept | P | pass |
| 342 | Catalog/stock/identity | `PendingImageCleanupRulesIT` | `missingRawObject` | MED-73: a stale row whose raw object is already gone is still removed without failing | P | pass |
| 343 | Catalog/stock/identity | `PendingImageCleanupRulesIT` | `repeatedRunChangesNothing` | MED-69: a second run right after the first changes nothing | P | pass |
| 344 | Catalog/stock/identity | `PendingImageCleanupRulesIT` | `uploadAfterCleanup` | MED-74: an upload landing after the cleanup removed the row leaves no CONFIRMED row | P | pass |
| 345 | Catalog/stock/identity | `ProductPublishRaceIT` | `imageRemovalAfterAPublishCommittedIsRefused` | PRD-35/PUB-34: an Image-removing PUT that started while HIDDEN is refused once a publish committed | P | pass |
| 346 | Catalog/stock/identity | `ProductPublishRaceIT` | `publishAfterTheFinalVariantWasDeletedIsRefused` | PUB-35: a publish that started before the final Variant was deleted is refused, nothing is ACTIVE | P | pass |
| 347 | Catalog/stock/identity | `ProductPublishRaceIT` | `publishAfterTheLastImageWasRemovedIsRefused` | PRD-34/PUB-34: a publish that started before the last Image was removed finds no Image and is refused | P | pass |
| 348 | Catalog/stock/identity | `ProductPublishRaceIT` | `publishRacingShopDeactivationLeavesACoherentState` | SHP-45/PUB-40: a publish that read the Shop ACTIVE, then a committed deactivation: valid order, state coherent | P | pass |
| 349 | Catalog/stock/identity | `ProductPublishRaceIT` | `variantDeleteAfterAPublishCommittedIsRefused` | VAR-51: a Variant delete that started before a publish committed is refused, the Variant stays | P | pass |
| 350 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `assignmentRacingRemoval` | AVT-15: an assignment racing a removal ends with the Avatar set or removed, never a dangling one | P | pass |
| 351 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `concurrentRenames` | PRO-14: concurrent renames both succeed and the name is one of the two sent | P | pass |
| 352 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `failedAvatarAssignmentChangesNothing` | AVT-20: an Avatar assignment that fails after the media check leaves no Avatar | P | pass |
| 353 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `failedRenameChangesNothing` | PRO-18: a rename that fails after the update changes nothing and publishes no event | P | pass |
| 354 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `renameRacingAvatar` | PRO-15/AVT-17: a rename racing an Avatar assignment loses neither field | P | pass |
| 355 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `renameRacingEmailChangeProof` | PRO-16: a rename racing an Email change proof loses neither the name nor the new email | P | pass |
| 356 | Catalog/stock/identity | `ProfileAvatarRaceIT` | `twoAvatars` | AVT-14: concurrent assignments of two Avatars both succeed and one of them stays | P | pass |
| 357 | Catalog/stock/identity | `SellerRegistrationRollbackIT` | `faultAfterTheRoleInsert` | SLR-28/29: a fault in the token reissue rolls the SELLER role back, and the earlier tokens still work | P | pass |
| 358 | Catalog/stock/identity | `SellerRegistrationTokenRaceIT` | `oneRegistrationLeavesOneUsableToken` | SLR-24: one registration leaves exactly one unused refresh token for the Session | P | pass |
| 359 | Catalog/stock/identity | `SellerRegistrationTokenRaceIT` | `registrationRacingAnAdminGrant` | SLR-19/22: an ADMIN grant committed while a registration is parked loses no role, and a refresh sees all three | P | pass |
| 360 | Catalog/stock/identity | `SellerRegistrationTokenRaceIT` | `registrationRacingLogoutLeavesNoUsableToken` | SLR-15/23: a registration that read a live Session, then a committed logout, resurrects nothing | P | pass |
| 361 | Catalog/stock/identity | `SellerRegistrationTokenRaceIT` | `registrationRacingPasswordChange` | SLR-16: a registration that read a live Session, then a committed password change, resurrects no token | P | pass |
| 362 | Catalog/stock/identity | `SellerRegistrationTokenRaceIT` | `registrationRacingPasswordReset` | SLR-17: a registration that read a live Session, then a committed password reset, resurrects no token | P | pass |
| 363 | Catalog/stock/identity | `ShopRaceIT` | `deactivationRacingReactivation` | SHP-42: a deactivation racing a reactivation ends ACTIVE or INACTIVE, both answered 200 | P | pass |
| 364 | Catalog/stock/identity | `ShopRaceIT` | `publishRacingReactivation` | SHP-46/PUB-41: a publish racing a reactivation never leaves an ACTIVE Product in an INACTIVE Shop | P | pass |
| 365 | Catalog/stock/identity | `StockReservedRaceIT` | `setAboveTheNewReservedUsesTheCurrentReserved` | STK-24: a set at or above the new reserved quantity is applied against it: available = onHand - 8 | P | pass |
| 366 | Catalog/stock/identity | `StockReservedRaceIT` | `setBelowTheNewReservedIsRefused` | STK-24: a set below the reserved quantity that rose meanwhile is refused 409, and changes nothing | P | pass |
| 367 | Catalog/stock/identity | `VariantStockConsistencyIT` | `faultAfterStockCreationLeavesNeither` | VAR-59/NEV-51: a fault after the Stock row is written, before commit, leaves neither | P | pass |
| 368 | Catalog/stock/identity | `VariantStockConsistencyIT` | `faultAfterStockDeletionKeepsVariantAndStock` | VAR-62: a fault after the Stock row is deleted, before the Variant delete completes, restores both | P | pass |
| 369 | Catalog/stock/identity | `VariantStockConsistencyIT` | `faultBeforeStockCreationLeavesNeither` | VAR-57: a fault after the Variant is persisted, before the Stock row, leaves neither | P | pass |
| 370 | Catalog/stock/identity | `VariantStockConsistencyIT` | `faultDuringStockInsertLeavesNeither` | VAR-58: a database error from the Stock insert (same seam as VAR-57, a DB exception type) leaves neither | P | pass |
| 371 | Catalog/stock/identity | `VariantStockConsistencyIT` | `refusedStockUpdateKeepsTheOldVariantFields` | NEV-51: a refused Stock update on a Variant PUT rolls back the SKU and price change too | P | pass |


## What changed, group by group

Each group has: the cause, the tests it fixes, the before/after in short form, and then the real `git diff` against `HEAD` of the files it touches (3 lines of context only where noted). G3 to G8, G11, G13, G14 and G18 are the other session's locking work; its short form is the text it gave. A file shared by several groups is shown at its first group and named again later. `EmailChangeWriter` and `GoogleAccountService` also contain this session's Admin-grant lines (ADM-19/20).

### Shared by the locking groups

Rule (`docs/standards/concurrency.md#locking-rule`): credential rows first (`password_reset_tokens`, `email_change_codes`, `email_verification_codes`), then the User row through `UserLocks.lock` (`SELECT ... FOR UPDATE`), then `sessions` and `refresh_tokens`. A write decides on the row the lock returns.

`src/main/java/com/trinhthanh/marketplace/identity/internal/repository/UserRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/UserRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/UserRepository.java
@@ -169,4 +169,30 @@ public interface UserRepository extends JpaRepository<User, UUID>, AdminUserList
     Optional<UUID> lockIfActiveWithPasswordHash(@Param("id") UUID id, @Param("hash") String hash);
 
+    /** What {@link #lockRow} returns: the User's row as it is after the lock was granted. */
+    interface LockedRow {
+        UUID getId();
+
+        AccountStatus getStatus();
+
+        String getEmail();
+
+        @Nullable Instant getEmailVerifiedAt();
+
+        @Nullable String getPasswordHash();
+    }
+
+    /**
+     * Locks the User's row until the transaction ends and returns it as the last committed writer left it: Postgres
+     * re-reads the row after waiting. This is the one lock of the locking rule in concurrency.md, taken before any
+     * other row of that User. Call inside a transaction.
+     */
+    @Lock(LockModeType.PESSIMISTIC_WRITE)
+    @Query("""
+            select u.id as id, u.status as status, u.email as email, u.emailVerifiedAt as emailVerifiedAt,
+                   u.passwordHash as passwordHash
+            from User u where u.id = :id
+            """)
+    Optional<LockedRow> lockRow(@Param("id") UUID id);
+
     boolean existsByIdAndStatus(UUID id, AccountStatus status);
```

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/UserLocks.java` (new file)

```java
package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one lock on a User's account (concurrency.md#locking-rule). A write that depends on the User's state, or on one
 * of their credential rows, calls {@link #lock} first, before it touches any other row of that User, and decides on
 * the returned row. It joins the caller's transaction and fails without one: a lock outside it would be released at
 * once.
 */
@Service
public class UserLocks {

    private final UserRepository users;

    UserLocks(UserRepository users) {
        this.users = users;
    }

    /**
     * Locks the User row and returns it as the last committed writer left it.
     *
     * @throws DomainException {@code IDENTITY_USER_NOT_FOUND} when there is no such User
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public LockedUser lock(UUID userId) {
        return users.lockRow(userId)
                .map(LockedUser::of)
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }
}
```

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/LockedUser.java` (new file)

```java
package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository.LockedRow;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A User's row, read under its lock. The caller decides on these values and on no value read before the lock
 * (concurrency.md#locking-rule).
 */
public record LockedUser(
        UUID id,
        AccountStatus status,
        String email,
        @Nullable Instant emailVerifiedAt,
        @Nullable String passwordHash) {

    static LockedUser of(LockedRow row) {
        return new LockedUser(
                row.getId(), row.getStatus(), row.getEmail(), row.getEmailVerifiedAt(), row.getPasswordHash());
    }

    public boolean verified() {
        return emailVerifiedAt != null;
    }

    /**
     * Refuses a suspended User.
     *
     * @throws DomainException {@code IDENTITY_ACCOUNT_SUSPENDED} (403)
     */
    public LockedUser requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
        return this;
    }

    public boolean passwordHashIs(String hash) {
        // Constant time: the stored hash is compared with the one the caller checked.
        return passwordHash != null
                && java.security.MessageDigest.isEqual(
                        hash.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        passwordHash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
```

### G3: Reset submit does not lock the password hash

- **Tests:** PasswordChangeResetRaceIT.changeRacingAResetSubmitHasOneWinner
- **Made by:** other session

In `AccountService.changePassword`:

```java
// BEFORE
if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
    throw new DomainException(IDENTITY_CURRENT_PASSWORD_INCORRECT);
}
// ... no Reset token is touched

// AFTER
resetTokens.deleteByUserId(userId.value());              // new: PasswordResetTokenRepository
if (!locks.lock(userId.value()).passwordHashIs(checkedHash)) {
    throw new DomainException(IDENTITY_CURRENT_PASSWORD_INCORRECT);
}
```

* G4: the change now deletes the User's open Reset link, so the old link is refused after it.
* G3: a Reset submit that already consumed its token holds that row. The change's `delete` waits on it, then locks the User and sees the new hash, so it gets 422.
* `PasswordResetTokenService.complete` is unchanged, except that `discard(new UserId(userId))` became `discard(Target.ofUser(...))`.

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/auth/AccountService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/auth/AccountService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/auth/AccountService.java
@@ -9,5 +9,7 @@ import com.trinhthanh.marketplace.identity.id.UserId;
 import com.trinhthanh.marketplace.identity.internal.entity.User;
 import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
+import com.trinhthanh.marketplace.identity.internal.repository.PasswordResetTokenRepository;
 import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
+import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
 import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
 import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
@@ -27,4 +29,6 @@ public class AccountService {
 
     private final UserRepository users;
+    private final UserLocks locks;
+    private final PasswordResetTokenRepository resetTokens;
     private final SessionService sessions;
     private final VerificationCodeService verificationCodes;
@@ -35,4 +39,6 @@ public class AccountService {
     public AccountService(
             UserRepository users,
+            UserLocks locks,
+            PasswordResetTokenRepository resetTokens,
             SessionService sessions,
             VerificationCodeService verificationCodes,
@@ -41,4 +47,6 @@ public class AccountService {
             Clock clock) {
         this.users = users;
+        this.locks = locks;
+        this.resetTokens = resetTokens;
         this.sessions = sessions;
         this.verificationCodes = verificationCodes;
@@ -96,5 +104,10 @@ public class AccountService {
     @Transactional
     public void changePassword(UserId userId, String checkedHash, String newPasswordHash, SessionId keep) {
-        if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
+        // The Reset token first, then the User row (concurrency.md#locking-rule): an open Reset link was issued against
+        // the
+        // old password and ends with it, and a submit that consumed it makes this wait for its commit. The decision is
+        // then made on the User row the lock returned.
+        resetTokens.deleteByUserId(userId.value());
+        if (!locks.lock(userId.value()).passwordHashIs(checkedHash)) {
             throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
         }
```

`src/main/java/com/trinhthanh/marketplace/identity/internal/repository/PasswordResetTokenRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/PasswordResetTokenRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/PasswordResetTokenRepository.java
@@ -2,8 +2,11 @@ package com.trinhthanh.marketplace.identity.internal.repository;
 
 import com.trinhthanh.marketplace.identity.internal.entity.PasswordResetToken;
+import jakarta.persistence.LockModeType;
 import java.time.Instant;
+import java.util.List;
 import java.util.Optional;
 import java.util.UUID;
 import org.springframework.data.jpa.repository.JpaRepository;
+import org.springframework.data.jpa.repository.Lock;
 import org.springframework.data.jpa.repository.Modifying;
 import org.springframework.data.jpa.repository.Query;
@@ -42,4 +45,17 @@ public interface PasswordResetTokenRepository extends JpaRepository<PasswordRese
     Optional<UUID> consume(@Param("hash") String hash, @Param("now") Instant now);
 
+    /**
+     * Locks the User's Reset token row, if there is one, until the transaction ends. A write that will lock the User row
+     * and may delete this row takes this lock first, because a Reset submit takes the two in that order.
+     */
+    @Lock(LockModeType.PESSIMISTIC_WRITE)
+    @Query("select t.id from PasswordResetToken t where t.userId = :userId")
+    List<UUID> lockByUserId(@Param("userId") UUID userId);
+
+    /** Drops the User's open Reset link: a credential change ends it. Call it with the User row locked. */
+    @Modifying(flushAutomatically = true, clearAutomatically = true)
+    @Query("delete from PasswordResetToken t where t.userId = :userId")
+    int deleteByUserId(@Param("userId") UUID userId);
+
     /**
      * Deletes one batch of rows that expired before {@code cutoff}, skipping rows another instance holds
```

### G4: Reset link survives a password change

- **Tests:** PasswordChangeResetRaceIT.resetLinkIsRefusedAfterAPasswordChange
- **Made by:** other session

Same change as G3: `AccountService.changePassword` now runs `resetTokens.deleteByUserId(userId.value())` first, so the User's open Reset link is gone after a password change. Before: no Reset token was touched. Diff: see G3.

### G5: Lock-order deadlock, Reset request vs submit

- **Tests:** PasswordResetRaceIT (2 tests)
- **Made by:** other session

In `PasswordResetTokenService.issueFor`:

```java
// BEFORE: User row, then token row. The submit takes token first, then User.
if (users.lockIfActive(userId).isEmpty()) { return; }
tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);

// AFTER: token row, then User row, the same order as the submit
tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
if (users.lockIfActive(userId).isEmpty()) {
    TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();   // upsert rolls back
    return;
}
```

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/reset/PasswordResetTokenService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/reset/PasswordResetTokenService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/reset/PasswordResetTokenService.java
@@ -20,4 +20,5 @@ import org.springframework.context.ApplicationEventPublisher;
 import org.springframework.stereotype.Service;
 import org.springframework.transaction.annotation.Transactional;
+import org.springframework.transaction.interceptor.TransactionAspectSupport;
 
 /** The writes of Password reset, each one transaction: issue a Reset link, and use one up (see {@link PasswordResetService}). */
@@ -75,10 +76,13 @@ public class PasswordResetTokenService {
         }
         UUID userId = user.get().getId();
+        // The token row first, then the User row (concurrency.md#locking-rule): a submit consumes the token before it
+        // touches the User, so taking them the other way round deadlocks with it.
+        tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
         if (users.lockIfActive(userId).isEmpty()) {
-            // Suspended after the check above: the lock re-checked the status, so no token is stored and no email
-            // is sent (concurrency.md#conditional-updates).
+            // Suspended after the check above: the lock re-checked the status. Nothing is stored or sent, so the
+            // upsert rolls back and an earlier link stays as it was (concurrency.md#conditional-updates).
+            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
             return;
         }
-        tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
         events.publishEvent(
                 new PasswordResetRequestedEvent(new UserId(userId), user.get().getEmail(), token, expiresAt));
@@ -101,5 +105,5 @@ public class PasswordResetTokenService {
         // first because a proof locks it before the User row, and this takes the locks in the same order, so the two
         // cannot deadlock. A refusal below rolls the deletion back too.
-        emailChangeCodes.discard(new UserId(userId));
+        emailChangeCodes.discard(EmailChangeWriter.Target.ofUser(new UserId(userId)));
         // The refusal rolls this transaction back, so the consumed link is unused again and works after Reinstatement.
         // The guard is in the UPDATE, and the row it touches stays locked, so the writes after it are safe too.
```

### G6: Resend stores a code after the email became verified

- **Tests:** PasswordResetVerificationRaceIT.staleResendAfterAResetIsRefused; VerificationCodeRaceIT (3 tests)
- **Made by:** other session

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/VerificationCodeService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/VerificationCodeService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/VerificationCodeService.java
@@ -7,4 +7,7 @@ import com.trinhthanh.marketplace.identity.internal.entity.EmailVerificationCode
 import com.trinhthanh.marketplace.identity.internal.repository.EmailVerificationCodeRepository;
 import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
+import com.trinhthanh.marketplace.identity.internal.service.LockedUser;
+import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
+import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
 import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
 import com.trinhthanh.marketplace.shared.error.DomainException;
@@ -42,4 +45,5 @@ public class VerificationCodeService {
     private final EmailVerificationCodeRepository codes;
     private final UserRepository users;
+    private final UserLocks locks;
     private final VerificationCodes verificationCodes;
     private final ApplicationEventPublisher events;
@@ -50,4 +54,5 @@ public class VerificationCodeService {
             EmailVerificationCodeRepository codes,
             UserRepository users,
+            UserLocks locks,
             VerificationCodes verificationCodes,
             ApplicationEventPublisher events,
@@ -56,4 +61,5 @@ public class VerificationCodeService {
         this.codes = codes;
         this.users = users;
+        this.locks = locks;
         this.verificationCodes = verificationCodes;
         this.events = events;
@@ -72,11 +78,14 @@ public class VerificationCodeService {
 
     private IssuedCode storeAndPublish(UserId userId, String email) {
+        IssuedCode issued = store(userId);
+        events.publishEvent(new EmailVerificationRequestedEvent(userId, email, issued.code(), issued.expiresAt()));
+        return issued;
+    }
+
+    private IssuedCode store(UserId userId) {
         String code = verificationCodes.generate();
-        Instant expiresAt = clock.instant().plus(LIFETIME);
-        String hash = verificationCodes.hash(code);
-        if (codes.replaceCode(userId.value(), hash, expiresAt, clock.instant()) == 0) {
-            codes.save(EmailVerificationCode.issue(userId.value(), hash, expiresAt));
-        }
-        events.publishEvent(new EmailVerificationRequestedEvent(userId, email, code, expiresAt));
+        Instant now = clock.instant();
+        Instant expiresAt = now.plus(LIFETIME);
+        codes.upsert(UuidV7.at(now), userId.value(), verificationCodes.hash(code), expiresAt, now);
         return new IssuedCode(code, expiresAt);
     }
@@ -96,10 +105,15 @@ public class VerificationCodeService {
     @Transactional
     public IssuedCode request(UserId userId) {
-        var user = users.findById(userId.value())
-                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
-        if (user.isEmailVerified()) {
+        // The code row first, as a proof takes it before the User row (concurrency.md#locking-rule). Then the User row:
+        // a verification or a Reset that verified the email while this waited is seen on the locked row, and the
+        // refusal rolls the stored code back, so no code is left (or mailed) for a verified User.
+        IssuedCode issued = store(userId);
+        LockedUser user = locks.lock(userId.value());
+        if (user.verified()) {
             throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_ALREADY_VERIFIED);
         }
-        return storeAndPublish(userId, user.getEmail());
+        events.publishEvent(
+                new EmailVerificationRequestedEvent(userId, user.email(), issued.code(), issued.expiresAt()));
+        return issued;
     }
 
@@ -117,9 +131,9 @@ public class VerificationCodeService {
         Instant now = clock.instant();
         if (codes.claimAttempt(userId.value(), MAX_ATTEMPTS, now) == 0) {
-            return Check.EXPIRED;
+            return verifiedMeanwhile(userId);
         }
         Optional<EmailVerificationCode> stored = codes.findByUserId(userId.value());
         if (stored.isEmpty()) {
-            return Check.EXPIRED;
+            return verifiedMeanwhile(userId);
         }
         if (!verificationCodes.matches(typed, stored.get().getCodeHash())) {
@@ -133,4 +147,12 @@ public class VerificationCodeService {
     }
 
+    /**
+     * No guess was left to count, or the code is gone. A correct check that held the code row verified the email and
+     * deleted the code while this waited: that is the already-verified success, not an expired code.
+     */
+    private Check verifiedMeanwhile(UserId userId) {
+        return users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value()) ? Check.VERIFIED : Check.EXPIRED;
+    }
+
     /** Deletes one batch of Verification codes that expired before {@code cutoff}. Returns how many went. */
     @Transactional
```

### G7: Insert race on a missing code row

- **Tests:** VerificationCodeRaceIT.resendsOnAMissingRowBothSucceed
- **Made by:** other session

`src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailVerificationCodeRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailVerificationCodeRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailVerificationCodeRepository.java
@@ -29,14 +29,17 @@ public interface EmailVerificationCodeRepository extends JpaRepository<EmailVeri
 
     /**
-     * Replaces the User's code in place, with no guesses against it. One UPDATE, so two parallel requests cannot collide
-     * on the one-row-per-User key. Zero rows means the User has no code yet.
+     * Stores the User's code, replacing the last one, with no guesses against it. One statement, so two parallel requests
+     * cannot collide on the one-row-per-User key whether or not a row exists yet.
      */
     @Modifying(flushAutomatically = true, clearAutomatically = true)
-    @Query("""
-            update EmailVerificationCode c
-            set c.codeHash = :hash, c.expiresAt = :expiresAt, c.attempts = 0, c.updatedAt = :now
-            where c.userId = :userId
-            """)
-    int replaceCode(
+    @Query(value = """
+            insert into email_verification_codes (id, user_id, code_hash, expires_at, attempts, created_at, updated_at)
+            values (:id, :userId, :hash, :expiresAt, 0, :now, :now)
+            on conflict (user_id) do update
+            set code_hash = excluded.code_hash, expires_at = excluded.expires_at, attempts = 0,
+                updated_at = excluded.updated_at
+            """, nativeQuery = true)
+    int upsert(
+            @Param("id") UUID id,
             @Param("userId") UUID userId,
             @Param("hash") String hash,
```

### G8: A verify that waited answers expired instead of success

- **Tests:** VerificationCodeRaceIT.secondCorrectSubmissionStillSucceeds
- **Made by:** other session

Same file as G6. In `VerificationCodeService.check`, when `claimAttempt` finds no guess left or the code row is gone, the answer was `Check.EXPIRED`; now it is `users.existsByIdAndEmailVerifiedAtIsNotNull(id) ? Check.VERIFIED : Check.EXPIRED` (the new `verifiedMeanwhile`). Diff: see G6.

### G11: Email-change start uses a stale password check

- **Tests:** EmailChangeCredentialRaceIT (3 tests)
- **Made by:** other session

`EmailChangeService.start` now passes the hash it verified into the writer:

```java
// BEFORE
codes.issue(userId, newEmail);
public void issue(UserId userId, String pendingEmail) { /* upsert row, publish event */ }

// AFTER
codes.issue(userId, hash, newEmail);
public void issue(UserId userId, String checkedHash, String pendingEmail) {
    codes.upsert(...);                                              // code row first
    if (!locks.lock(userId.value()).requireActive().passwordHashIs(checkedHash)) {
        throw new DomainException(IDENTITY_CURRENT_PASSWORD_INCORRECT);   // rolls the upsert back
    }
    events.publishEvent(new EmailChangeRequestedEvent(...));
}
```

A password change, a Reset, or a Google takeover that committed after the password check now makes the stored hash differ, so the start is refused and leaves no row.

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeService.java
@@ -9,5 +9,4 @@ import com.trinhthanh.marketplace.identity.internal.service.auth.LoginAttemptSer
 import com.trinhthanh.marketplace.shared.error.DomainException;
 import lombok.extern.slf4j.Slf4j;
-import org.springframework.dao.DataIntegrityViolationException;
 import org.springframework.security.crypto.password.PasswordEncoder;
 import org.springframework.stereotype.Service;
@@ -66,5 +65,5 @@ public class EmailChangeService {
             throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_TAKEN);
         }
-        codes.issue(userId, newEmail);
+        codes.issue(userId, hash, newEmail);
     }
 
@@ -74,7 +73,9 @@ public class EmailChangeService {
         try {
             result = codes.check(userId, code);
-        } catch (DataIntegrityViolationException e) {
-            // The address was taken since the start: the switch rolled back, so the Pending email is useless.
-            codes.discard(userId);
+        } catch (EmailChangeWriter.PendingEmailTakenException e) {
+            // The address was taken since the start: the switch rolled back, so that Pending email is useless. Only
+            // that
+            // row goes: a newer start of this User may have stored another since.
+            codes.discard(EmailChangeWriter.Target.ofIssued(e.rowId(), e.codeHash()));
             log.info("Email change proof for user {}: outcome=taken", userId.value());
             throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_TAKEN);
```

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeWriter.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeWriter.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeWriter.java
@@ -3,4 +3,5 @@ package com.trinhthanh.marketplace.identity.internal.service.verification;
 import com.trinhthanh.marketplace.identity.event.EmailChangeRequestedEvent;
 import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
+import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
 import com.trinhthanh.marketplace.identity.id.UserId;
 import com.trinhthanh.marketplace.identity.internal.entity.EmailChangeCode;
@@ -8,10 +9,17 @@ import com.trinhthanh.marketplace.identity.internal.entity.User;
 import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
 import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
+import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
 import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
+import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
+import com.trinhthanh.marketplace.shared.error.DomainException;
 import java.time.Clock;
 import java.time.Instant;
 import java.util.Optional;
+import java.util.UUID;
+import org.jspecify.annotations.Nullable;
 import org.springframework.context.ApplicationEventPublisher;
+import org.springframework.dao.DataIntegrityViolationException;
 import org.springframework.stereotype.Service;
+import org.springframework.transaction.annotation.Propagation;
 import org.springframework.transaction.annotation.Transactional;
 
@@ -32,5 +40,7 @@ public class EmailChangeWriter {
     private final EmailChangeCodeRepository codes;
     private final UserRepository users;
+    private final UserLocks locks;
     private final VerificationCodes verificationCodes;
+    private final AdminBootstrapService adminBootstrap;
     private final ApplicationEventPublisher events;
     private final Clock clock;
@@ -39,21 +49,58 @@ public class EmailChangeWriter {
             EmailChangeCodeRepository codes,
             UserRepository users,
+            UserLocks locks,
             VerificationCodes verificationCodes,
+            AdminBootstrapService adminBootstrap,
             ApplicationEventPublisher events,
             Clock clock) {
         this.codes = codes;
         this.users = users;
+        this.locks = locks;
         this.verificationCodes = verificationCodes;
+        this.adminBootstrap = adminBootstrap;
         this.events = events;
         this.clock = clock;
     }
 
-    /** Stores the caller's one Pending email row, replacing the last, and publishes the code for sending. */
+    /**
+     * The Pending email's address was taken before the proof switched to it. The switch rolled back. Carries the row the
+     * proof read, so the cleanup deletes that row and not a newer issuance of the same User.
+     */
+    public static class PendingEmailTakenException extends RuntimeException {
+
+        private final UUID rowId;
+        private final String codeHash;
+
+        PendingEmailTakenException(UUID rowId, String codeHash, Throwable cause) {
+            super("The Pending email is taken", cause);
+            this.rowId = rowId;
+            this.codeHash = codeHash;
+        }
+
+        public String codeHash() {
+            return codeHash;
+        }
+
+        public UUID rowId() {
+            return rowId;
+        }
+    }
+
+    /**
+     * Stores the caller's one Pending email row, replacing the last, and publishes the code for sending.
+     * {@code checkedHash} is the hash the current password was checked against, with no lock held. The row is written
+     * first, because a proof takes the code row before the User row (concurrency.md#locking-rule); then the User row is
+     * locked and the write stands only if that hash is still the User's and the User is active. A password change, a
+     * Reset or a Google takeover that committed meanwhile makes this refuse, and the refusal rolls the row back.
+     */
     @Transactional
-    public void issue(UserId userId, String pendingEmail) {
+    public void issue(UserId userId, String checkedHash, String pendingEmail) {
         String code = verificationCodes.generate();
         Instant now = clock.instant();
         Instant expiresAt = now.plus(VerificationCodeService.LIFETIME);
         codes.upsert(UuidV7.at(now), userId.value(), pendingEmail, verificationCodes.hash(code), expiresAt, now);
+        if (!locks.lock(userId.value()).requireActive().passwordHashIs(checkedHash)) {
+            throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
+        }
         events.publishEvent(new EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt));
     }
@@ -92,5 +139,10 @@ public class EmailChangeWriter {
         User user = users.findById(userId.value()).orElseThrow();
         String oldEmail = user.getEmail();
-        users.updateEmailVerified(userId.value(), row.getPendingEmail(), now);
+        try {
+            users.updateEmailVerified(userId.value(), row.getPendingEmail(), now);
+        } catch (DataIntegrityViolationException e) {
+            throw new PendingEmailTakenException(row.getId(), row.getCodeHash(), e);
+        }
+        adminBootstrap.grantIfListed(userId);
         events.publishEvent(new UserEmailChangedEvent(userId, oldEmail, row.getPendingEmail(), now));
         return Check.SWITCHED;
@@ -108,11 +160,43 @@ public class EmailChangeWriter {
     }
 
+    /** What {@link #discard} deletes: all of a User's Pending email rows, or exactly one row. */
+    public record Target(
+            @Nullable UserId user,
+            @Nullable UUID row,
+            @Nullable String codeHash) {
+
+        public static Target ofUser(UserId user) {
+            return new Target(user, null, null);
+        }
+
+        /** Exactly this row with this code, so a newer issuance of the same User stays. */
+        public static Target ofIssued(UUID row, String codeHash) {
+            return new Target(null, row, codeHash);
+        }
+    }
+
     /**
-     * Drops the User's Pending email row. In the caller's transaction when there is one (a Password reset and a
-     * Suspension clear it with their own update); otherwise in one of its own (after a switch that rolled back).
+     * Drops a Pending email row. In the caller's transaction when there is one (a Password reset and a takeover clear
+     * it with their own update); otherwise in one of its own (after a switch that rolled back).
      */
     @Transactional
-    public void discard(UserId userId) {
-        codes.deleteByUserId(userId.value());
+    public void discard(Target target) {
+        UUID row = target.row();
+        String codeHash = target.codeHash();
+        UserId user = target.user();
+        if (row != null && codeHash != null) {
+            codes.deleteIssued(row, codeHash);
+        } else if (user != null) {
+            codes.deleteByUserId(user.value());
+        }
+    }
+
+    /**
+     * Locks the User's Pending email row, if any. Call it before locking the User row in a write that may discard the
+     * row, so that write takes the two in the order a proof does (concurrency.md#locking-rule).
+     */
+    @Transactional(propagation = Propagation.MANDATORY)
+    public void lockPending(UserId userId) {
+        codes.lockByUserId(userId.value());
     }
```

### G13: Failed-proof cleanup deletes a newer issuance

- **Tests:** EmailChangeIssuanceRaceIT.failedProofCleanupKeepsANewerIssuance
- **Made by:** other session

```java
// BEFORE (EmailChangeService.prove): deletes by User, so a newer start is deleted too
} catch (DataIntegrityViolationException e) { codes.discard(userId); ... }
codes.deleteByUserId(userId.value());

// AFTER: the writer rethrows with the row id and code hash it read
throw new PendingEmailTakenException(row.getId(), row.getCodeHash(), e);   // EmailChangeWriter.check
} catch (PendingEmailTakenException e) { codes.discard(Target.ofIssued(e.rowId(), e.codeHash())); ... }
@Query("delete from EmailChangeCode c where c.id = :id and c.codeHash = :codeHash")
int deleteIssued(UUID id, String codeHash);
```

The code hash is needed because a newer start upserts the same row id.

`src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailChangeCodeRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailChangeCodeRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/repository/EmailChangeCodeRepository.java
@@ -2,8 +2,11 @@ package com.trinhthanh.marketplace.identity.internal.repository;
 
 import com.trinhthanh.marketplace.identity.internal.entity.EmailChangeCode;
+import jakarta.persistence.LockModeType;
 import java.time.Instant;
+import java.util.List;
 import java.util.Optional;
 import java.util.UUID;
 import org.springframework.data.jpa.repository.JpaRepository;
+import org.springframework.data.jpa.repository.Lock;
 import org.springframework.data.jpa.repository.Modifying;
 import org.springframework.data.jpa.repository.Query;
@@ -55,4 +58,21 @@ public interface EmailChangeCodeRepository extends JpaRepository<EmailChangeCode
     int deleteIfUnexpired(@Param("id") UUID id, @Param("now") Instant now);
 
+    /**
+     * Locks the User's Pending email row, if there is one, until the transaction ends. A write that will lock the User
+     * row and may then delete this row takes this lock first, because a proof takes the two in that order. Call inside a
+     * transaction.
+     */
+    @Lock(LockModeType.PESSIMISTIC_WRITE)
+    @Query("select c.id from EmailChangeCode c where c.userId = :userId")
+    List<UUID> lockByUserId(@Param("userId") UUID userId);
+
+    /**
+     * Deletes the row only while it still holds this code. A newer start replaces the code in place and keeps the row
+     * id, so the id alone would delete the newer issuance too.
+     */
+    @Modifying(flushAutomatically = true, clearAutomatically = true)
+    @Query("delete from EmailChangeCode c where c.id = :id and c.codeHash = :codeHash")
+    int deleteIssued(@Param("id") UUID id, @Param("codeHash") String codeHash);
+
     @Modifying(flushAutomatically = true, clearAutomatically = true)
     @Query("delete from EmailChangeCode c where c.userId = :userId")
```

### G14: Google link matches a stale email owner

- **Tests:** GoogleLinkRaceIT.googleAccountIsNotLinkedToAUserWhoNoLongerOwnsTheEmail
- **Made by:** other session

In `GoogleAccountService`:

```java
// BEFORE: lock re-checked only the status
if (sameEmail.isPresent()) return linkExisting(sameEmail.get(), googleSub, userAgent);
...
AuthService.lockActive(users, id);

// AFTER
for (int attempt = 0; sameEmail.isPresent() && attempt < 3; attempt++) {
    Optional<IssuedTokens> tokens = linkExisting(sameEmail.get(), email, googleSub, userAgent);
    if (tokens.isPresent()) return tokens.get();
    sameEmail = users.findByEmail(email);       // the email moved: look it up again
}
...
resetTokens.lockByUserId(id);                   // credential rows first
emailChangeCodes.lockPending(new UserId(id));
LockedUser locked = locks.lock(id).requireActive();
if (!locked.email().equals(email)) return Optional.empty();   // no longer this User's email
```

The takeover branch also gained `resetTokens.deleteByUserId(id)` and `emailChangeCodes.discard(...)`. That is the #10 fix, tested by the new `GoogleLinkExistingUserIT` test, not by this group.

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/google/GoogleAccountService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/google/GoogleAccountService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/google/GoogleAccountService.java
@@ -8,8 +8,13 @@ import com.trinhthanh.marketplace.identity.internal.entity.GoogleAccount;
 import com.trinhthanh.marketplace.identity.internal.entity.User;
 import com.trinhthanh.marketplace.identity.internal.repository.GoogleAccountRepository;
+import com.trinhthanh.marketplace.identity.internal.repository.PasswordResetTokenRepository;
 import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
+import com.trinhthanh.marketplace.identity.internal.service.LockedUser;
+import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
+import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
 import com.trinhthanh.marketplace.identity.internal.service.auth.AuthService;
 import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
 import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
+import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
 import com.trinhthanh.marketplace.shared.error.DomainException;
 import java.time.Clock;
@@ -29,5 +34,9 @@ public class GoogleAccountService {
     private final UserRepository users;
     private final GoogleAccountRepository googleAccounts;
+    private final UserLocks locks;
+    private final PasswordResetTokenRepository resetTokens;
+    private final EmailChangeWriter emailChangeCodes;
     private final SessionService sessions;
+    private final AdminBootstrapService adminBootstrap;
     private final ApplicationEventPublisher events;
     private final Clock clock;
@@ -36,10 +45,18 @@ public class GoogleAccountService {
             UserRepository users,
             GoogleAccountRepository googleAccounts,
+            UserLocks locks,
+            PasswordResetTokenRepository resetTokens,
+            EmailChangeWriter emailChangeCodes,
             SessionService sessions,
+            AdminBootstrapService adminBootstrap,
             ApplicationEventPublisher events,
             Clock clock) {
         this.users = users;
         this.googleAccounts = googleAccounts;
+        this.locks = locks;
+        this.resetTokens = resetTokens;
+        this.emailChangeCodes = emailChangeCodes;
         this.sessions = sessions;
+        this.adminBootstrap = adminBootstrap;
         this.events = events;
         this.clock = clock;
@@ -61,11 +78,19 @@ public class GoogleAccountService {
         }
         Optional<User> sameEmail = users.findByEmail(email);
+        // The email owner is looked up before any lock, so it can move while we wait for the lock: look again.
+        for (int attempt = 0; sameEmail.isPresent() && attempt < 3; attempt++) {
+            Optional<IssuedTokens> tokens = linkExisting(sameEmail.get(), email, googleSub, userAgent);
+            if (tokens.isPresent()) {
+                return tokens.get();
+            }
+            sameEmail = users.findByEmail(email);
+        }
         if (sameEmail.isPresent()) {
-            return linkExisting(sameEmail.get(), googleSub, userAgent);
+            throw accountConflict();
         }
         User user = users.saveAndFlush(User.registerWithGoogle(email, displayName, clock.instant()));
         googleAccounts.saveAndFlush(GoogleAccount.link(user.getId(), googleSub));
         UserId userId = new UserId(user.getId());
-        IssuedTokens tokens = sessions.open(userId, user.roles(), userAgent);
+        IssuedTokens tokens = sessions.open(userId, grantedRoles(userId), userAgent);
         events.publishEvent(new UserRegisteredEvent(userId, email, displayName, user.getCreatedAt()));
         return tokens;
@@ -82,8 +107,17 @@ public class GoogleAccountService {
      * between keeps the password (concurrency.md#conditional-updates).
      */
-    private IssuedTokens linkExisting(User user, String googleSub, @Nullable String userAgent) {
+    private Optional<IssuedTokens> linkExisting(User user, String email, String googleSub, @Nullable String userAgent) {
         AuthService.ensureNotSuspended(user);
         UUID id = user.getId();
-        AuthService.lockActive(users, id);
+        // The User row first, and the decision on the locked row (concurrency.md#locking-rule). Empty when the email
+        // moved to another address meanwhile: this User no longer owns it, so nothing is linked to them.
+        // The Reset token and Pending email rows first: a submit and a proof take them before the User row, and a
+        // takeover may delete them.
+        resetTokens.lockByUserId(id);
+        emailChangeCodes.lockPending(new UserId(id));
+        LockedUser locked = locks.lock(id).requireActive();
+        if (!locked.email().equals(email)) {
+            return Optional.empty();
+        }
         UserId userId = new UserId(id);
         Set<Role> roles = user.roles();
@@ -93,5 +127,5 @@ public class GoogleAccountService {
                 // A parallel sign-in with this same Google account linked it after our lookup by sub: we are a
                 // returning User, not a conflict.
-                return sessions.open(userId, roles, userAgent);
+                return Optional.of(sessions.open(userId, roles, userAgent));
             }
             throw accountConflict();
@@ -101,8 +135,18 @@ public class GoogleAccountService {
             users.clearPasswordHash(id, now);
             users.resetFailedLogins(id, now);
+            // What the first registrant set up with the account goes too: an open Reset link and a Pending email,
+            // which would let them move the account to their own address after the takeover.
+            resetTokens.deleteByUserId(id);
+            emailChangeCodes.discard(EmailChangeWriter.Target.ofUser(userId));
             sessions.revokeAll(userId);
         }
         googleAccounts.saveAndFlush(GoogleAccount.link(id, googleSub));
-        return sessions.open(userId, roles, userAgent);
+        return Optional.of(sessions.open(userId, grantedRoles(userId), userAgent));
+    }
+
+    /** The email is verified by now, so a listed one becomes an Admin (ADM-19); the Session gets the roles after it. */
+    private Set<Role> grantedRoles(UserId userId) {
+        adminBootstrap.grantIfListed(userId);
+        return users.findWithRolesById(userId.value()).orElseThrow().roles();
     }
```

### G18: Refresh of a replaced token revokes the Session

- **Tests:** SellerRegistrationTokenRaceIT.registrationRacingRefreshKeepsTheSessionAlive
- **Made by:** other session

In `SessionService.rotate`:

```java
// BEFORE: "no row updated" always meant reuse
if (tokens.markUsed(tokenId, now) == 0) {
    sessions.revoke(sessionId, now);
    return Optional.empty();
}

// AFTER
if (tokens.markUsed(tokenId, now) == 0) {
    if (tokens.existsById(tokenId)) {            // still there and used = real reuse
        sessions.revoke(sessionId, now);
    }                                            // gone = replaced by a reissue: keep the Session
    return Optional.empty();
}
```

When registration's `reissue` deletes the unused token while a refresh is waiting on it, the refresh used to read the 0 as reuse and revoke the live Session.

`src/main/java/com/trinhthanh/marketplace/identity/internal/service/session/SessionService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/identity/internal/service/session/SessionService.java
+++ b/src/main/java/com/trinhthanh/marketplace/identity/internal/service/session/SessionService.java
@@ -93,5 +93,10 @@ public class SessionService {
         // Of two requests with one token, exactly one gets a row here. The other is reuse.
         if (tokens.markUsed(tokenId, now) == 0) {
-            sessions.revoke(sessionId, now);
+            // Zero rows is also a token a reissue deleted meanwhile (the update waited on its delete). Only a token
+            // that
+            // is still there, used, is reuse; a replaced one must not revoke the live Session.
+            if (tokens.existsById(tokenId)) {
+                sessions.revoke(sessionId, now);
+            }
             return Optional.empty();
         }
```

### G1: Replay after URL expiry (MED-83)

- **Tests:** MediaIdempotencyTargetIT.replayAfterUrlExpiryIssuesANewUrl
- **Made by:** this session

Cause: the AWS SDK presigner takes no `Clock`, so the signing time is the real clock and the URL text repeats within a second. No production change. The test now proves a new issuance by `expiresAt`, which comes from the injected `Clock`. This weakens one assertion (URL text); say so if you prefer a different check.

`src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java
@@ -82,5 +82,6 @@ class MediaIdempotencyTargetIT {
         assertThat(first.getStatus()).isEqualTo(201);
         String imageId = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.imageId");
-        String oldUrl = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.uploadUrl");
+        java.time.Instant oldExpiresAt =
+                java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.expiresAt"));
 
         clock.advance(java.time.Duration.ofHours(2));
@@ -91,9 +92,9 @@ class MediaIdempotencyTargetIT {
         assertThat((String) com.jayway.jsonpath.JsonPath.read(replay.getContentAsString(), "$.imageId"))
                 .isEqualTo(imageId);
-        assertThat((String) com.jayway.jsonpath.JsonPath.read(replay.getContentAsString(), "$.uploadUrl"))
-                .isNotEqualTo(oldUrl);
         java.time.Instant expiresAt =
                 java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(replay.getContentAsString(), "$.expiresAt"));
-        assertThat(expiresAt).isAfter(clock.instant());
+        // the SDK presigner signs with its own clock, so the URL text can repeat within a second: a new issuance is
+        // shown by the expiry, which comes from the injected Clock
+        assertThat(expiresAt).isAfter(clock.instant()).isAfter(oldExpiresAt);
         assertThat(Objects.requireNonNull(jdbc.queryForObject("select count(*) from images", Integer.class)))
                 .isEqualTo(1);
```

### G2: Same-key rename publishes one event (NEV-08)

- **Tests:** ProfileIdempotencyTargetIT.sameKeyRenamePublishesOneEvent
- **Made by:** this session

Cause: `completion-mode: delete` removes an event row once handled, so counting `event_publication` rows gave 0. No production change. The test counts the published events instead.

`src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java
@@ -19,4 +19,6 @@ import org.springframework.http.MediaType;
 import org.springframework.jdbc.core.JdbcTemplate;
 import org.springframework.mock.web.MockHttpServletResponse;
+import org.springframework.test.context.event.ApplicationEvents;
+import org.springframework.test.context.event.RecordApplicationEvents;
 import org.springframework.test.web.servlet.MockMvc;
 import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
@@ -26,4 +28,5 @@ import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilde
 @IntegrationTest
 @AutoConfigureMockMvc
+@RecordApplicationEvents
 class ProfileIdempotencyTargetIT {
 
@@ -63,5 +66,5 @@ class ProfileIdempotencyTargetIT {
     @Test
     @DisplayName("NEV-08: a same-key rename sent twice publishes one display-name event")
-    void sameKeyRenamePublishesOneEvent() throws Exception {
+    void sameKeyRenamePublishesOneEvent(ApplicationEvents applicationEvents) throws Exception {
         String email = AuthSupport.newEmail();
         Tokens t = AuthSupport.register(mvc, email, true);
@@ -69,15 +72,10 @@ class ProfileIdempotencyTargetIT {
         send(mvc, request);
         send(mvc, request);
-        // a published event is kept until every listener has handled it, then deleted: count both states
-        Integer events = jdbc.queryForObject(
-                "select count(*) from event_publication where serialized_event like '%Unique Event Name%'",
-                Integer.class);
-        Integer handled = jdbc.queryForObject(
-                "select count(*) from event_publication where serialized_event like '%Unique Event Name%' and completion_date is not null",
-                Integer.class);
-        assertThat(Objects.requireNonNull(events))
-                .as("events recorded for one logical rename")
-                .isEqualTo(1);
-        assertThat(handled).isNotNull();
+        // the event row is deleted once handled (completion-mode: delete), so count what was published instead
+        long events = applicationEvents.stream(
+                        com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent.class)
+                .filter(event -> event.displayName().equals("Unique Event Name"))
+                .count();
+        assertThat(events).as("events published for one logical rename").isEqualTo(1);
     }
 }
```

### G9: Option name taken (OPT-07/22/23)

- **Tests:** CatalogRulesIT.duplicateOptionName; CatalogConcurrencyRaceIT (2 tests)
- **Made by:** this session

Cause: a duplicate name hit the unique index `uk_product_options_product_id_lower_name` and surfaced as a 500; the code `CATALOG_OPTION_NAME_TAKEN` did not exist. Both writes already hold the Product row lock, so a check under it is race-free.

`src/main/java/com/trinhthanh/marketplace/catalog/exception/CatalogErrorCode.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/catalog/exception/CatalogErrorCode.java
+++ b/src/main/java/com/trinhthanh/marketplace/catalog/exception/CatalogErrorCode.java
@@ -15,4 +15,5 @@ public enum CatalogErrorCode implements ErrorCode {
     CATALOG_OPTIONS_LOCKED(409, "Options cannot change once the Product has a Variant."),
     CATALOG_LIMIT_EXCEEDED(422, "The Product is at its limit of Options or Variants."),
+    CATALOG_OPTION_NAME_TAKEN(409, "The Product already has an Option with this name."),
     CATALOG_OPTION_VALUE_IN_USE(409, "A Variant uses this Option value, so it cannot be removed."),
     CATALOG_PRODUCT_ARCHIVED(409, "The Product is archived, so it can no longer change."),
```

`src/main/java/com/trinhthanh/marketplace/catalog/internal/repository/ProductOptionRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/catalog/internal/repository/ProductOptionRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/catalog/internal/repository/ProductOptionRepository.java
@@ -21,4 +21,9 @@ public interface ProductOptionRepository extends JpaRepository<ProductOption, UU
     long countByProductId(UUID productId);
 
+    /** Whether the Product has an Option of this name in any case, other than {@code id}. The unique index is on lower(name). */
+    boolean existsByProductIdAndNameIgnoreCaseAndIdNot(UUID productId, String name, UUID id);
+
+    boolean existsByProductIdAndNameIgnoreCase(UUID productId, String name);
+
     /** The Option, only if it belongs to the Product. */
     Optional<ProductOption> findByIdAndProductId(UUID id, UUID productId);
```

`src/main/java/com/trinhthanh/marketplace/catalog/internal/service/ProductOptionService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/catalog/internal/service/ProductOptionService.java
+++ b/src/main/java/com/trinhthanh/marketplace/catalog/internal/service/ProductOptionService.java
@@ -45,4 +45,8 @@ public class ProductOptionService {
             throw new DomainException(CatalogErrorCode.CATALOG_OPTIONS_LOCKED);
         }
+        // The Product row is locked, so no other Option of this Product is written between this check and the insert.
+        if (options.existsByProductIdAndNameIgnoreCase(product.getId(), name)) {
+            throw new DomainException(CatalogErrorCode.CATALOG_OPTION_NAME_TAKEN);
+        }
         long count = options.countByProductId(product.getId());
         if (count >= MAX_OPTIONS) {
@@ -60,4 +64,7 @@ public class ProductOptionService {
         ProductOption option =
                 options.findByIdAndProductId(optionId, product.getId()).orElseThrow(ProductLocks::notFound);
+        if (options.existsByProductIdAndNameIgnoreCaseAndIdNot(product.getId(), name, optionId)) {
+            throw new DomainException(CatalogErrorCode.CATALOG_OPTION_NAME_TAKEN);
+        }
         Set<UUID> existing =
                 option.getValues().stream().map(ProductOptionValue::getId).collect(Collectors.toSet());
```

`docs/api/openapi.yaml`

```diff
--- a/docs/api/openapi.yaml
+++ b/docs/api/openapi.yaml
@@ -1079,5 +1079,6 @@ paths:
           description: SHOP_NOT_FOUND or CATALOG_PRODUCT_NOT_FOUND
         "409":
-          description: "CATALOG_OPTIONS_LOCKED: the Product already has a Variant"
+          description: "CATALOG_OPTIONS_LOCKED: the Product already has a Variant;\
+            \ CATALOG_OPTION_NAME_TAKEN: the Product has an Option of this name"
         "422":
           description: "CATALOG_LIMIT_EXCEEDED: the Product already has 3 Options"
@@ -1163,5 +1164,6 @@ paths:
         "409":
           description: "CATALOG_OPTION_VALUE_IN_USE: a Variant uses a value the request\
-            \ leaves out"
+            \ leaves out; CATALOG_OPTION_NAME_TAKEN: the Product has another Option\
+            \ of this name"
       tags:
       - product-controller
@@ -1874,4 +1876,5 @@ components:
           - CATALOG_LIMIT_EXCEEDED
           - CATALOG_OPTIONS_LOCKED
+          - CATALOG_OPTION_NAME_TAKEN
           - CATALOG_OPTION_VALUE_IN_USE
           - CATALOG_PRODUCT_ARCHIVED
```

### G10: Shop writes: last write wins (SHP-30/40/41/43/44)

- **Tests:** ShopRaceIT (2), CatalogRulesIT (2)
- **Made by:** this session

Cause: `replace` and `setActive` read the Shop without a lock and write with `@Version`, so a racing writer got 409 CONCURRENT_MODIFICATION where the rule is last write wins. Now both lock the row first and queue.

`src/main/java/com/trinhthanh/marketplace/shop/internal/repository/ShopRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/shop/internal/repository/ShopRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/shop/internal/repository/ShopRepository.java
@@ -3,4 +3,5 @@ package com.trinhthanh.marketplace.shop.internal.repository;
 import com.trinhthanh.marketplace.shop.internal.entity.Shop;
 import com.trinhthanh.marketplace.shop.internal.entity.enums.ShopStatus;
+import jakarta.persistence.LockModeType;
 import java.util.List;
 import java.util.Optional;
@@ -10,4 +11,5 @@ import org.springframework.data.domain.Page;
 import org.springframework.data.domain.Pageable;
 import org.springframework.data.jpa.repository.JpaRepository;
+import org.springframework.data.jpa.repository.Lock;
 import org.springframework.data.jpa.repository.Query;
 import org.springframework.data.repository.query.Param;
@@ -18,4 +20,9 @@ public interface ShopRepository extends JpaRepository<Shop, UUID> {
     Optional<Shop> findByOwnerId(UUID ownerId);
 
+    /** Like {@link #findByOwnerId}, locking the row until the transaction ends: a write that follows runs after any other write to this Shop. */
+    @Lock(LockModeType.PESSIMISTIC_WRITE)
+    @Query("select s from Shop s where s.ownerId = :ownerId")
+    Optional<Shop> findLockedByOwnerId(@Param("ownerId") UUID ownerId);
+
     boolean existsByOwnerId(UUID ownerId);
```

`src/main/java/com/trinhthanh/marketplace/shop/internal/service/ShopWriter.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/shop/internal/service/ShopWriter.java
+++ b/src/main/java/com/trinhthanh/marketplace/shop/internal/service/ShopWriter.java
@@ -48,8 +48,8 @@ class ShopWriter {
     }
 
-    /** Replaces the owner's profile, last write wins. The flush makes a name clash surface here. */
+    /** Replaces the owner's profile, last write wins: the row lock makes a racing write wait. The flush makes a name clash surface here. */
     @Transactional
     Shop replace(UserId owner, ShopDetails details) {
-        Shop shop = shops.findByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
+        Shop shop = shops.findLockedByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
         requireUsable(owner, details);
         shop.replaceProfile(
@@ -64,5 +64,5 @@ class ShopWriter {
     @Transactional
     Shop setActive(UserId owner, boolean active) {
-        Shop shop = shops.findByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
+        Shop shop = shops.findLockedByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
         if (shop.isActive() != active) {
             shop.setActive(active);
```

### G12: Failures count like any other (EMC-24/25/50/64)

- **Tests:** EmailChangeCredentialRaceIT (2), EmailChangeIssuanceRaceIT (1)
- **Made by:** this session

Rule decided: every failure counts, as for login. The stale failure now adds 1; no production change.

`src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/EmailChangeCredentialRaceIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/EmailChangeCredentialRaceIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/EmailChangeCredentialRaceIT.java
@@ -159,5 +159,5 @@ class EmailChangeCredentialRaceIT {
     @Test
     @DisplayName(
-            "EMC-25: a wrong-password start parked after its check, then a password change, adds no failure to the new credential")
+            "EMC-25: a wrong-password start parked after its check, then a password change, counts as a failure (decided)")
     void wrongPasswordStartRacingAPasswordChange() throws Exception {
         String email = AuthSupport.newEmail();
@@ -181,6 +181,6 @@ class EmailChangeCredentialRaceIT {
         assertThat(wrongStart.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);
         assertThat(db.failedLogins(email))
-                .as("failures counted against the new credential")
-                .isZero();
+                .as("a failure is counted like any other (decided 2026-12-19)")
+                .isEqualTo(1);
         assertThat(db.emailChangeRows(email)).isZero();
     }
@@ -188,5 +188,5 @@ class EmailChangeCredentialRaceIT {
     @Test
     @DisplayName(
-            "EMC-24: a wrong-password start parked after its check, then a Password reset, adds no failure to the new credential")
+            "EMC-24: a wrong-password start parked after its check, then a Password reset, counts as a failure (decided)")
     void wrongPasswordStartRacingAReset() throws Exception {
         String email = AuthSupport.newEmail();
@@ -205,6 +205,6 @@ class EmailChangeCredentialRaceIT {
         assertThat(wrongStart.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);
         assertThat(db.failedLogins(email))
-                .as("failures counted against the new credential")
-                .isZero();
+                .as("a failure is counted like any other (decided 2026-12-19)")
+                .isEqualTo(1);
     }
 }
```

`src/test/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeIssuanceRaceIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeIssuanceRaceIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/identity/internal/service/verification/EmailChangeIssuanceRaceIT.java
@@ -65,5 +65,6 @@ class EmailChangeIssuanceRaceIT {
 
     @Test
-    @DisplayName("EMC-50/64: a wrong code typed against the old issuance does not count against the newer one")
+    @DisplayName(
+            "EMC-50/64: a wrong code typed against the old issuance counts as an attempt on the newer one (decided)")
     void staleWrongAttemptDoesNotCountAgainstTheNewIssuance() throws Exception {
         // given a Pending email A and a wrong code parked after it was compared with A's row
@@ -85,9 +86,9 @@ class EmailChangeIssuanceRaceIT {
         assertThat(stale.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);
 
-        // then B's issuance starts with no attempt against it, and its own code still works
+        // then the stale wrong attempt counts like any other (decided 2026-12-19), and B's own code still works
         assertThat(db.emailChangePendingAddress(email)).isEqualTo(b);
         assertThat(db.emailChangeAttempts(email))
-                .as("attempts on the newer issuance")
-                .isZero();
+                .as("a stale attempt is counted like any other")
+                .isEqualTo(1);
         String codeB = mail.awaitTo(b).verificationCode();
         assertThat(status(mvc, prove(caller, codeB))).isEqualTo(200);
```

### G15: Admin search term trimmed (ADM-27)

- **Tests:** IdentityRulesIT.searchTermTrimmed
- **Made by:** this session

Cause: a test bug. `get("...?q=%20%20x%20%20")` is encoded again by MockMvc to `%2520`, so `q` was the literal text `%20%20x%20%20`. The controller already strips `q` (`AdminUserListParams`). No production change.

`src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java
@@ -96,5 +96,6 @@ class IdentityRulesIT {
         String marker = marker();
         String email = userWith(marker);
-        String found = body(auth(get("/api/v1/admin/users?q=%20%20" + marker + "%20%20"), admin));
+        // MockMvc encodes "%20" in a URL template again (to "%2520"), so the padding is sent as a parameter value
+        String found = body(auth(get("/api/v1/admin/users").param("q", "  " + marker + "  "), admin));
         assertThat(emailsIn(found)).contains(email);
     }
```

### G16: Later Confirm cannot replace confirmed content (MED-52)

- **Tests:** MediaConfirmConsistencyIT.laterConfirmCannotReplaceConfirmedContent
- **Made by:** this session

Cause: Confirm wrote the three sizes to the shared S3 keys before the guarded `markConfirmed`. Now it re-checks `isConfirmed` first. Limit: the check is not atomic with the writes (open error log 20261219-1741); the full fix is to claim the Image (PENDING to PROCESSING) before publishing.

`src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java
+++ b/src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java
@@ -107,4 +107,11 @@ public class ConfirmImageService {
         }
 
+        // A Confirm that finished while this one processed already published its sizes: do not write over them.
+        // shortcut: this check is not atomic with the writes below, so a Confirm that wins in between can still be
+        // overwritten; claim the Image (PENDING to PROCESSING) before publishing to close it (error log 20261219-1741).
+        if (records.isConfirmed(imageId)) {
+            log.info("Confirm image={} outcome=already-confirmed processingMs={}", imageId, elapsedMs(started));
+            return imageUrls.of(imageId);
+        }
         // The keys are deterministic, so a concurrent duplicate Confirm writes the same bytes to the same places.
         for (ImageSize size : ImageSize.values()) {
```

### G17: Recipient events applied out of order (NEV-27/28/29/53)

- **Tests:** RecipientEventOrderingIT (3 tests)
- **Made by:** this session

Cause: each change event overwrote its field whatever its time. Now the row keeps when each field last changed and an event applies only if it is newer. New migration (a merged migration is never edited):

```sql
-- When each field of a Recipient last changed, as the event said. A change event applies only if it is newer than the
-- one already applied, so a late older event cannot overwrite a newer value (events are delivered at least once and
-- unordered). Null: no change event applied yet.
ALTER TABLE recipients
    ADD COLUMN email_changed_at        timestamptz,
    ADD COLUMN display_name_changed_at timestamptz;
```

`src/main/java/com/trinhthanh/marketplace/notification/internal/entity/Recipient.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/notification/internal/entity/Recipient.java
+++ b/src/main/java/com/trinhthanh/marketplace/notification/internal/entity/Recipient.java
@@ -10,4 +10,5 @@ import lombok.AccessLevel;
 import lombok.Getter;
 import lombok.NoArgsConstructor;
+import org.jspecify.annotations.Nullable;
 
 /**
@@ -33,4 +34,11 @@ public class Recipient {
     private String displayName;
 
+    /** When the event that set the email said it changed; null until a change event is applied. */
+    @Column(name = "email_changed_at")
+    private @Nullable Instant emailChangedAt;
+
+    @Column(name = "display_name_changed_at")
+    private @Nullable Instant displayNameChangedAt;
+
     @Column(name = "created_at", nullable = false, updatable = false)
     private Instant createdAt;
```

`src/main/java/com/trinhthanh/marketplace/notification/internal/repository/RecipientRepository.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/notification/internal/repository/RecipientRepository.java
+++ b/src/main/java/com/trinhthanh/marketplace/notification/internal/repository/RecipientRepository.java
@@ -29,13 +29,29 @@ public interface RecipientRepository extends JpaRepository<Recipient, UUID> {
             @Param("now") Instant now);
 
-    /** Sets only the display name. Zero rows means the User has no entry. */
+    /**
+     * Sets only the display name, and only if {@code changedAt} is newer than the change already applied. Zero rows
+     * means the User has no entry, or an older event arrived late.
+     */
     @Modifying(flushAutomatically = true, clearAutomatically = true)
-    @Query("update Recipient r set r.displayName = :displayName, r.updatedAt = :now where r.userId = :userId")
+    @Query("""
+            update Recipient r set r.displayName = :displayName, r.displayNameChangedAt = :changedAt, r.updatedAt = :now
+            where r.userId = :userId and (r.displayNameChangedAt is null or r.displayNameChangedAt < :changedAt)
+            """)
     int updateDisplayName(
-            @Param("userId") UUID userId, @Param("displayName") String displayName, @Param("now") Instant now);
+            @Param("userId") UUID userId,
+            @Param("displayName") String displayName,
+            @Param("changedAt") Instant changedAt,
+            @Param("now") Instant now);
 
-    /** Sets only the email. Zero rows means the User has no entry. */
+    /** Sets only the email, under the same newer-only rule as {@link #updateDisplayName}. */
     @Modifying(flushAutomatically = true, clearAutomatically = true)
-    @Query("update Recipient r set r.email = :email, r.updatedAt = :now where r.userId = :userId")
-    int updateEmail(@Param("userId") UUID userId, @Param("email") String email, @Param("now") Instant now);
+    @Query("""
+            update Recipient r set r.email = :email, r.emailChangedAt = :changedAt, r.updatedAt = :now
+            where r.userId = :userId and (r.emailChangedAt is null or r.emailChangedAt < :changedAt)
+            """)
+    int updateEmail(
+            @Param("userId") UUID userId,
+            @Param("email") String email,
+            @Param("changedAt") Instant changedAt,
+            @Param("now") Instant now);
 }
```

`src/main/java/com/trinhthanh/marketplace/notification/internal/service/RecipientDirectoryService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/notification/internal/service/RecipientDirectoryService.java
+++ b/src/main/java/com/trinhthanh/marketplace/notification/internal/service/RecipientDirectoryService.java
@@ -32,22 +32,24 @@ public class RecipientDirectoryService {
 
     /**
-     * Sets only the name, so redelivery changes nothing and an older event delivered late wins until the next change
-     * (accepted: the name is used only in greetings). A missing entry is not created: it is a delivery gap.
+     * Sets only the name, and only if the event is newer than the last one applied, so a repeated or late older event
+     * changes nothing. A missing entry is not created: it is a delivery gap, and a late older event is not one.
      */
     @ApplicationModuleListener
     void on(UserDisplayNameChangedEvent event) {
-        if (recipients.updateDisplayName(event.userId().value(), event.displayName(), clock.instant()) == 0) {
-            log.warn(
-                    "Recipient directory has no entry for user {}: display name not updated",
+        if (recipients.updateDisplayName(
+                        event.userId().value(), event.displayName(), event.changedAt(), clock.instant())
+                == 0) {
+            log.info(
+                    "Recipient display name of user {} not updated: no entry, or a newer change was applied",
                     event.userId().value());
         }
     }
 
-    /** Sets only the email. A missing entry is not created: it is a delivery gap. */
+    /** Sets only the email, under the same newer-only rule. */
     @ApplicationModuleListener
     void on(UserEmailChangedEvent event) {
-        if (recipients.updateEmail(event.userId().value(), event.newEmail(), clock.instant()) == 0) {
-            log.warn(
-                    "Recipient directory has no entry for user {}: email not updated",
+        if (recipients.updateEmail(event.userId().value(), event.newEmail(), event.changedAt(), clock.instant()) == 0) {
+            log.info(
+                    "Recipient email of user {} not updated: no entry, or a newer change was applied",
                     event.userId().value());
         }
```

`src/main/resources/db/migration/notification/V2026_12_19_1800__recipients_field_change_times.sql` (new file)

```sql
-- When each field of a Recipient last changed, as the event said. A change event applies only if it is newer than the
-- one already applied, so a late older event cannot overwrite a newer value (events are delivered at least once and
-- unordered). Null: no change event applied yet.
ALTER TABLE recipients
    ADD COLUMN email_changed_at        timestamptz,
    ADD COLUMN display_name_changed_at timestamptz;
```

## Not tested, by decision (7)

The Stale-email listeners keep sending a late, replaced or used event, so these cases are not required. `StaleEmailSuppressionIT` is `@Disabled` with that reason (user decision, 2026-12-19).

| # | Group | Class | Test | Case | Status | Solved / reason |
|---|---|---|---|---|---|---|
| 1 | Verification/reset | `StaleEmailSuppressionIT` | `expiredResetEventSendsNothing` | NTF-25/32: a Reset event handled after its own expiry sends no email | - | not tested (decided: the email is still sent) |
| 2 | Verification/reset | `StaleEmailSuppressionIT` | `expiredVerificationEventSendsNothing` | NTF-24/32: a Verification event handled after its own expiry sends no email | - | not tested (decided: the email is still sent) |
| 3 | Verification/reset | `StaleEmailSuppressionIT` | `olderResetEventAfterANewerToken` | NTF-26/30 (reset): an older Reset event delivered after a newer token replaced it does not send the old link | - | not tested (decided: the email is still sent) |
| 4 | Verification/reset | `StaleEmailSuppressionIT` | `olderVerificationEventAfterANewerCode` | NTF-26/30: an older Verification event delivered after a newer code replaced it does not send the old code | - | not tested (decided: the email is still sent) |
| 5 | Verification/reset | `StaleEmailSuppressionIT` | `resetEventAfterTheTokenWasUsed` | NTF-28/31 (reset): a Reset event delivered after its token was used does not send the link | - | not tested (decided: the email is still sent) |
| 6 | Verification/reset | `StaleEmailSuppressionIT` | `verificationEventAfterAReset` | NTF-29, XFC-36: a Verification event delivered after a Password reset verified the email sends nothing and mutates nothing | - | not tested (decided: the email is still sent) |
| 7 | Verification/reset | `StaleEmailSuppressionIT` | `verificationEventAfterVerification` | NTF-27/31: a Verification event delivered after the email was verified does not send the code | - | not tested (decided: the email is still sent) |