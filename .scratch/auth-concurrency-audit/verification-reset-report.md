# Email verification, Password reset and Notification: test audit report

Test-only. Tree under test: HEAD `aa4f66b` on `docs/idempotency-rules` (not the prompt's `f1e68f3` / `3136a9d`). Plan: `plan-verification-reset.md`. Nothing committed.

## A. Repository and scope

- **Production classes under test:** `EmailVerificationService`, `VerificationCodeService` (`request`, `check`, `storeAndPublish` = UPDATE then INSERT), `EmailVerificationCodeRepository`, `PasswordResetService`, `PasswordResetTokenService` (`issueFor`, `complete`), `PasswordResetTokenRepository`, `AccountService.register/signIn`, `LoginAttemptService.recordFailure`, `SessionService`, `SessionCleanupService`, `VerificationEmailService`, `PasswordResetEmailService`, `RecipientDirectoryService`.
- **Read first:** every test the plan lists, plus `AuthIdempotencyKeyContractIT`, `AuthTransactionIT`, `RegisterConcurrencyIT`, `SessionRaceIT`, previous `report.md` (D1–D5, not re-implemented).
- **Facts checked:** `markEmailVerified` is `where email_verified_at is null` (original timestamp preserved); both cleanup queries use `FOR UPDATE SKIP LOCKED`; `complete` locks token row then user row while `issueFor` locks user row then token row (the PRS-24 defect).
- **Limits:**
  - Docker/Postgres were real (Testcontainers). Only the `*IT` classes below were run, with `-Dtest=NONE -Dit.test=...`. **`./mvnw verify` and `./mvnw test` (unit and architecture tests) were NOT run**, so spotless, coverage and OpenAPI drift are unchecked. Test sources do compile under the project's `-Werror` NullAway/ErrorProne setup.
  - A repository spy (`@MockitoSpyBean` on a Spring Data repository) can only throw before the call: `callRealMethod()` fails ("abstract real method"). So pauses use concrete collaborators as seams: `VerificationCodes` (`generate`/`matches`), `AdminBootstrapService.grantIfListed`, `EmailChangeWriter.discard`, `EventPublicationRepository.create`, `TestClock.instant`, `MailSender`, `MailTemplates`, `SessionService`. Or a held JDBC transaction (`HeldRowLock`).
  - Rate-limit and idempotency "replay against exhausted quota" and the anonymous-scope rows are policy-open (section G).

## B. Coverage reconciliation

Classes besides the prompt's: `MISSING_TARGET_BEHAVIOUR` (Idempotency-Key header ignored; test fails today, not a defect against an approved contract), `POLICY_CONFLICT_WITH_ADR` (no test, rule quoted in G). "F" = test currently fails. "P" = passes (guard).

| IDs | Invariant | Previous coverage | Classification | Test (class#method) | Result |
|---|---|---|---|---|---|
| EVR-01,03,04,05 | Same-key resend replays; code not replaced; one mail | none | MISSING_TARGET_BEHAVIOUR | Idem#sameKeyResendReplaysTheFirstResult | P (was F) **SOLVED** |
| EVR-02,03 | Concurrent same-key resends = one op | none | MISSING_TARGET_BEHAVIOUR | Idem#concurrentSameKeyResendsAreOneOperation | P (was F) **SOLVED** |
| EVR-06 | Different keys independent | none | NEW_FEATURE_SPECIFIC | Idem#differentKeysAreIndependentResends | P |
| EVR-07 | Same key, two Users: no shared result | none | NEW_FEATURE_SPECIFIC | Idem#sameKeyFromAnotherUserIsItsOwnResend | P |
| EVR-08 | Replay does not overwrite newer code | none | MISSING_TARGET_BEHAVIOUR | Idem#replayDoesNotOverwriteANewerCode | P (was F) **SOLVED** |
| EVR-09 | Replay after verification makes no code | none | NEW_FEATURE_SPECIFIC | Idem#replayAfterVerificationGeneratesNoCode | P |
| EVR-10 | Replay does not extend expiry | none | MISSING_TARGET_BEHAVIOUR | Idem#replayDoesNotExtendTheExpiry | P (was F) **SOLVED** |
| EVR-11 | Rolled-back op not replayed as success | none | NEW_FEATURE_SPECIFIC | VTX#failedKeyedResendIsNotReplayedAsASuccess | P |
| EVR-12 | Replay needs authentication | none | NEW_FEATURE_SPECIFIC | Idem#replayCannotBypassAuthentication | P |
| EVS-01,02,03,08 | Same-key verify success replays; already-verified independent | `EmailVerificationIT.verifyingTwice` (EVS-02) | PARTIALLY_COVERED | Idem#sameKeySuccessfulVerifyReplays | P |
| EVS-04,09,10 | Same-key wrong code counts once, same answer | none | MISSING_TARGET_BEHAVIOUR | Idem#sequentialSameKeyWrongCodeCountsOnce (EVS-10 indistinguishable at the cap: folded here) | P (was F) **SOLVED** |
| EVS-05 | Concurrent same-key wrong code counts once | none | MISSING_TARGET_BEHAVIOUR | Idem#concurrentSameKeyWrongCodeCountsOnce | P (was F: 5 attempts) **SOLVED** |
| EVS-06 | Different keys count separately | none | NEW_FEATURE_SPECIFIC | Idem#differentKeysCountSeparately | P |
| EVS-07 | Same key other code: 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` | none | MISSING_TARGET_BEHAVIOUR | Idem#sameKeyDifferentCodeIsAMismatch | P (was F) **SOLVED** |
| EVS-11 | Old failed op retried after resend costs no attempt | none | MISSING_TARGET_BEHAVIOUR | Idem#oldFailedAttemptRetriedAfterAResendCountsNothing | P (was F) **SOLVED** |
| EVS-12 | Replay after reset: no mutation | none | NEW_FEATURE_SPECIFIC | Idem#replayAfterResetPerformsNoMutation | P |
| EVS-13 | Replay cannot restore expired code | none | NEW_FEATURE_SPECIFIC | Idem#replayCannotRestoreAnExpiredCode | P |
| EVS-14 | Replay isolated across Users | none | NEW_FEATURE_SPECIFIC | Idem#verifyReplayIsIsolatedAcrossUsers | P |
| EVS-15 | Rolled-back verify not a completed result | none | NEW_FEATURE_SPECIFIC | VTX#failedKeyedVerifyIsNotReplayedAsASuccess | P |
| PRR-01,02,03,07,08 | Same-key Reset request: one token, one mail, token kept | none | MISSING_TARGET_BEHAVIOUR | Idem#sameKeyResetRequestKeepsTheCommittedToken, #concurrentSameKeyResetRequestsAreOneOperation | P (was F, F) **SOLVED** |
| PRR-04,05 | Anonymous scope / fingerprint | none | POLICY_DECISION_REQUIRED | settled part: Idem#sameKeyForAnotherEmailLeavesTheFirstTokenAlone | P |
| PRR-06 | Different keys independent | none | NEW_FEATURE_SPECIFIC | Idem#differentKeysAreIndependentResetRequests | P |
| PRR-09 | Replay after consumption: no new token | none | MISSING_TARGET_BEHAVIOUR | Idem#replayAfterConsumptionMakesNoToken | P (was F) **SOLVED** |
| PRR-10 | Replay does not extend token expiry | none | MISSING_TARGET_BEHAVIOUR | Idem#replayDoesNotExtendTheTokenExpiry | P (was F) **SOLVED** |
| PRR-11 | Replay does not overwrite newer token | none | MISSING_TARGET_BEHAVIOUR | Idem#replayDoesNotOverwriteANewerToken | P (was F) **SOLVED** |
| PRR-12,13 | Unknown email silent; identical answers | `PasswordResetIT.noAccountEnumeration` | PARTIALLY_COVERED | Idem#unknownEmailStaysSilentAndIdentical | P |
| PRR-14 | Rolled-back request not replayed | none | NEW_FEATURE_SPECIFIC | VTX#failedKeyedResetRequestIsNotReplayedAsASuccess | P |
| PRS-01,02,03,08 | Same-key submit replays (204), one reset | none | MISSING_TARGET_BEHAVIOUR | Idem#sameKeyResetSubmitReplays, #concurrentSameKeyResetSubmitsAreOneOperation | P (was F, F (422s)) **SOLVED** |
| PRS-04,05,15 | Different payload under a key | none | POLICY_DECISION_REQUIRED | settled part: Idem#sameKeyWithAnotherTokenLeavesTheFirstPasswordAlone | P |
| PRS-06,07,16,17,18 | Different keys / many submits: one consumption | `PasswordResetTokenRaceIT.oneTokenSwitchesThePasswordOnce` | ALREADY_COVERED | reused, nothing added | P |
| PRS-09,10,11 | Replay does not revoke later Sessions, overwrite later password, clear later failures | none | NEW_FEATURE_SPECIFIC | Idem#replayAfterLaterChangesPerformsNoMutation | P |
| PRS-12 | Replay does not consume a newer token | none | NEW_FEATURE_SPECIFIC | Idem#replayDoesNotConsumeANewerToken | P |
| PRS-13,21 | Original verification time kept | none | NEW_FEATURE_SPECIFIC | PRVerif#repeatedResetsKeepTheFirstVerificationTime | P |
| PRS-14 | Rolled-back reset leaves token usable | none | NEW_FEATURE_SPECIFIC | VTX#failedKeyedResetSubmitIsNotReplayedAsASuccess, VTX reset rollbacks | P |
| EVR-13,15,16,18 | Concurrent resends, existing row: one row, current code is a mailed one | none | NEW_FEATURE_SPECIFIC | CodeRace#concurrentResendsLeaveOneCurrentCode | P |
| EVR-14 | Missing-row race | none | NEW_FEATURE_SPECIFIC | CodeRace#resendsOnAMissingRowBothSucceed | **F (500)** |
| EVR-17 | Different Users isolated | none | NEW_FEATURE_SPECIFIC | CodeRace#resendsOfDifferentUsersAreIsolated | P |
| EVR-19,20 | Replacing burned/expired code resets attempts | `VerificationCodeRulesIT.newCodeStartsWithFreshAttempts`, `expiredCodeCanBeReplaced` | ALREADY_COVERED | none | P |
| EVS-16 | Second correct submission gets already-verified success | none | NEW_FEATURE_SPECIFIC | CodeRace#secondCorrectSubmissionStillSucceeds | **F (422)** |
| EVS-17 | Attempts capped at 5 | `EmailVerificationIT.parallelGuessesAreCapped` | ALREADY_COVERED | none | P |
| EVS-18,19,20 | Correct vs final wrong, both orders | none | NEW_FEATURE_SPECIFIC | CodeRace#finalWrongAttemptBurnsTheCodeBeforeTheCorrectOne, #correctCodeCommitsBeforeTheFinalWrongAttempt | P, P |
| EVS-21 | Multiple verifications keep time | none | NEW_FEATURE_SPECIFIC | PRVerif#resetKeepsTheTimeOfAnEarlierVerification | P |
| EVS-22 | Different Users isolated | none | NEW_FEATURE_SPECIFIC | CodeRace#verificationsOfDifferentUsersAreIsolated | P |
| EVS-23 | Near expiry | `EmailVerificationIT.expiredCode` (past) | PARTIALLY_COVERED | CodeRace#codeWorksJustBeforeItExpires (exact-boundary instant: POLICY_DECISION_REQUIRED) | P |
| EVS-24,26 | Verification commits first; waiting resend refused | `VerificationCodeRulesIT.alreadyVerified` (sequential) | NEW_FEATURE_SPECIFIC | CodeRace#resendWaitingOnASuccessfulVerificationIsRefused | **F (202, new code)** |
| EVS-25,27 | Replacement first; waiting old code cannot verify | `onlyTheNewestCodeWorks` (sequential) | NEW_FEATURE_SPECIFIC | CodeRace#oldCodeWaitingOnAReplacementIsRefused | P |
| EVS-28,29 | Attempt racing replacement: new code starts at 0 | none | NEW_FEATURE_SPECIFIC | CodeRace#attemptRacingAReplacementDoesNotCorruptTheNewCode | P |
| EVS-30,32 | Resend racing correct verification | none | NEW_FEATURE_SPECIFIC | CodeRace#resendRacingACorrectVerificationLeavesNoLiveCode | **F (202, new code)** |
| EVS-31 | Many resends vs verification | none | folded into EVS-26/30 (same lock path) | none | n/a |
| PRR-15,17,19 | Concurrent upserts, no row; expiry of its own | none | NEW_FEATURE_SPECIFIC | PRRace#concurrentRequestsWithoutARowLeaveOneToken | P |
| PRR-16,17 | Concurrent replacements | none | NEW_FEATURE_SPECIFIC | PRRace#concurrentRequestsReplacingAnExistingToken | P |
| PRR-18 | Different Users isolated | none | NEW_FEATURE_SPECIFIC | PRRace#requestsOfDifferentUsersAreIsolated | P |
| PRS-19 | Different Users isolated | none | NEW_FEATURE_SPECIFIC | PRRace#resetsOfDifferentUsersAreIsolated | P |
| PRS-20 | Reset near expiry | `PasswordResetIT.tokenExpires`, `tokenWorksUntilItExpires` | ALREADY_COVERED | none | P |
| PRS-22,23 | Consumption before / replacement before | `onlyTheNewestLinkWorks` (sequential) | PARTIALLY_COVERED | see PRS-24 | |
| PRS-24 | Consumption vs replacement contend | none | NEW_FEATURE_SPECIFIC | PRRace#consumptionAndReplacementDoNotDeadlock | **F (deadlock, 500)** |
| PRS-25 | Replacement rolls back while submit waits | none | NEW_FEATURE_SPECIFIC | PRRace#rolledBackReplacementLeavesTheOldTokenUsable | P |
| PRS-26 | Consumption rolls back while replacement waits | none | NEW_FEATURE_SPECIFIC | PRRace#rolledBackConsumptionLeavesTheReplacementIntact | P |
| PRS-27 | Many replacements vs old-token submit | none | folded into PRS-24 (deterministic) | none | n/a |
| XFC-01,03,04 | Stale login after reset: 401, no Session | none | NEW_CROSS_FEATURE | LoginCred#loginVerifiedBeforeAResetOpensNoSession | P |
| XFC-02 | Login before reset is revoked | none | NEW_CROSS_FEATURE | LoginCred#loginBeforeAResetIsRevoked | P |
| XFC-05,13 (LCK-18) | Stale wrong password after reset leaves count | `LoginCredentialRaceIT` change-password variants (D3/D4) | PARTIALLY_COVERED (extended) | LoginCred#staleWrongPasswordDoesNotCountAgainstTheResetCredential, #staleWrongCurrentPasswordAfterAResetDoesNotCount | **F, F** |
| XFC-06,07,14 | Reset clears earlier failures/lock | `PasswordResetIT.resetLiftsTheLockout` (lock) | PARTIALLY_COVERED | LoginCred#resetClearsEarlierFailures | P |
| XFC-08 | Five stale failures cannot lock after reset | none | NEW_CROSS_FEATURE | LoginCred#staleFailuresAfterAResetDoNotEstablishALockout | **F (locked)** |
| XFC-09,10,21 | Login / registration / refresh replay after reset | none | POLICY_CONFLICT_WITH_ADR | none (section G) | |
| XFC-11,12,16 | Stale password change vs reset | none | NEW_CROSS_FEATURE | LoginCred#changeVerifiedBeforeAResetIsRefused (XFC-12 ordering and XFC-17: POLICY_DECISION_REQUIRED) | P |
| XFC-15 | Concurrent revocations | `SessionRaceIT.bulkRevocationsRacingEndConsistent` | ALREADY_COVERED | none | P |
| XFC-17 | Reset-link invalidation after password change | none | POLICY_DECISION_REQUIRED | none | |
| XFC-18 | Replay of password change | none | POLICY_CONFLICT_WITH_ADR (state actions take no key) | none | |
| XFC-19,20,22 | Refresh vs reset, either order | `SessionRaceIT` (refresh vs change) | NEW_CROSS_FEATURE | SessRace#refreshAndResetOnOneSessionEndRevoked, #replacementRefreshTokenDiesWithTheReset | P, P |
| XFC-23,24,25 | Reset vs logout / revoke-one / revoke-others | none | NEW_CROSS_FEATURE | SessRace#resetRacingEveryKindOfRevocation | P |
| XFC-26 | Reset vs Session cleanup | none | NEW_CROSS_FEATURE | SessRace#resetRacingSessionCleanup | P |
| XFC-27 | Session list after reset | none | NEW_CROSS_FEATURE | SessRace#sessionListAfterAResetReflectsTheRevocation | P |
| XFC-28 | Access token lives to expiry | `PasswordResetIT`, `SessionsIT` | ALREADY_COVERED | none | |
| XFC-29 | Replay revokes later Sessions | none | NEW_FEATURE_SPECIFIC | = PRS-09 test | P |
| XFC-30 | Verify then reset keeps timestamp | none | NEW_CROSS_FEATURE | PRVerif#resetKeepsTheTimeOfAnEarlierVerification | P |
| XFC-31,34 | Reset verifies first; later verify 204; resend 409 | `resetVerifiesTheEmail`, `verifyingTwice` | PARTIALLY_COVERED | PRVerif#verifyingAfterAResetSucceeds | P |
| XFC-32 | Wrong attempt vs reset | none | NEW_CROSS_FEATURE | PRVerif#wrongAttemptRacingAResetKeepsTheVerifiedState | P |
| XFC-33 | Resend before reset | none | NEW_CROSS_FEATURE | PRVerif#resendBeforeAResetStillVerifies | P |
| XFC-35 | Stale resend after reset | none | NEW_CROSS_FEATURE | PRVerif#staleResendAfterAResetIsRefused | **F (202, new code)** |
| XFC-36 | Verification listener after reset mutates nothing | none | NEW_CROSS_FEATURE | Stale#verificationEventAfterAReset (state half) | F (mail half) |
| XFC-37 | Verify replay after reset | none | = EVS-12 | | P |
| XFC-38 | Reset vs verify lose nothing | none | NEW_CROSS_FEATURE | PRVerif#resetAndVerificationRaceLoseNothing (4 rounds) | P |
| XFC-39,40 | Reset request vs uncommitted registration | none | NEW_CROSS_FEATURE | PRRace#resetRequestDuringRegistration | P |
| XFC-41,42 | Registration replay | none | POLICY_CONFLICT_WITH_ADR | none | |
| XFC-43 | Duplicate registration: one code, one mail | `RegisterConcurrencyIT` (accounts only) | PARTIALLY_COVERED | PRVerif#duplicateRegistrationsMakeOneInitialCode | P |
| XFC-44, VTX-01,02 | Registration rollback leaves nothing | `AuthTransactionIT.registrationFailureLeavesNothing` (not the code row) | PARTIALLY_COVERED | VTX#registrationFailingOnTheCodeLeavesNothing, #registrationFailingOnThePublicationLeavesNothing | P, P |
| NTF-01..12 | Logical event publication | `PasswordResetIT`, `VerificationEmailServiceIT`, `RegisterConcurrencyIT` (events), VTX rollbacks | PARTIALLY_COVERED | VTX publication-failure tests; unknown-email: Idem#unknownEmailStaysSilentAndIdentical | P |
| NTF-13..16 | Redelivery mutates nothing | `duplicateDeliveryRepeats*` (mail only) | PARTIALLY_COVERED | Redeliv#verificationRedeliveryMutatesNothing, #resetRedeliveryMutatesNothing | P, P |
| NTF-17,18 | SMTP failure before acceptance; recovery | `VerificationEmailServiceIT.failedSendIsRetried` | ALREADY_COVERED | none; VTX-19 adds API level | |
| NTF-19,20 | Accepted then failed: resent with same code | none | NEW_FEATURE_SPECIFIC | Redeliv#acceptedThenFailedSendIsRepeatedWithTheSameCode | P |
| NTF-21 | Permanent rejection | `VerificationAndResetLoggingIT` (failed send) | ALREADY_COVERED | none (retention policy open) | |
| NTF-22,23 | Template failure; listeners independent | none | NEW_FEATURE_SPECIFIC | Redeliv#templateFailureDoesNotStopTheOtherListeners | P |
| NTF-24,25,32 | Event past its own expiry sends nothing | none | NEW_FEATURE_SPECIFIC (required behaviour, plan §3) | Stale#expiredVerificationEventSendsNothing, #expiredResetEventSendsNothing | **F, F** |
| NTF-26,30 | Older event after a newer credential | none | NEW_FEATURE_SPECIFIC | Stale#olderVerificationEventAfterANewerCode, #olderResetEventAfterANewerToken | **F, F** |
| NTF-27,28,31 | Event after verification / token use | none | NEW_FEATURE_SPECIFIC | Stale#verificationEventAfterVerification, #resetEventAfterTheTokenWasUsed | **F, F** |
| NTF-29 | Verification event after reset verified | none | NEW_FEATURE_SPECIFIC | Stale#verificationEventAfterAReset | **F** |
| NTF-33 | Concurrent events, different Users | none | NEW_FEATURE_SPECIFIC | Redeliv#concurrentEventsDoNotMixRecipients | P |
| NTF-34..39 | Logs, deletion, plaintext payload | `VerificationAndResetLoggingIT`, `handledPublicationIsDeleted` | ALREADY_COVERED | none (failed-publication retention/sanitization: POLICY_DECISION_REQUIRED) | |
| RCP-01 | Duplicate delivery one entry | `RecipientDirectoryModuleIT.duplicateDeliveryLeavesOneEntry` | ALREADY_COVERED | none | P |
| RCP-02 | Concurrent duplicate delivery | none | NEW_FEATURE_SPECIFIC | RcpFail#concurrentDuplicateDeliveryLeavesOneEntry | P |
| RCP-03 | Different Users isolated | none | NEW_FEATURE_SPECIFIC | RcpFail#concurrentDifferentUsersStayIsolated | P |
| RCP-04..08, VTX-20 | Consumer failure: no partial state, retry, other listeners unaffected | none | NEW_FEATURE_SPECIFIC | RcpFail#failingConsumerLeavesNoPartialStateAndIsRetried | P |
| RCP-09,10,11 | Commit-then-completion failure; delayed redelivery; updated_at | `RecipientDirectoryModuleIT` (redelivery after changes) | ALREADY_COVERED / POLICY_DECISION_REQUIRED (updated_at) | none | |
| VTX-03,04 | Resend: replace/insert then publication fails | none | NEW_FEATURE_SPECIFIC | VTX#resendFailingOnThePublicationKeepsTheOldCode, #resendFailingAfterAnInsertLeavesNoRow | P, P |
| VTX-05,06,21 | Attempt claimed / code consumed then failure; retry | none | NEW_FEATURE_SPECIFIC | VTX#verificationFailingLateRollsBackTheAttempt, #verificationFailingOnTheVerifiedMarkRestoresTheCode | P, P |
| VTX-07 | Failure during commit | none | BLOCKED_BY_TEST_INFRASTRUCTURE | none (no seam below the transaction manager without replacing it) | |
| VTX-08,09 | Wrong code keeps its attempt; burn | `EmailVerificationIT` (via HTTP only) | PARTIALLY_COVERED | VTX#wrongCodeKeepsItsAttemptEvenThoughTheResponseIsAnError (DB assertion) | P |
| VTX-10,18 | Idempotency record persistence failure | none | MISSING_TARGET_BEHAVIOUR (no store, no seam) | none | **SOLVED** (`VerificationResetIdempotencyFailureIT`) |
| VTX-11,12 | Reset request replace/insert then failure | none | NEW_FEATURE_SPECIFIC | VTX#resetRequestFailingOnThePublicationKeepsTheOldToken, #resetRequestFailingAfterAnInsertLeavesNoToken | P, P |
| VTX-13..17,22 | Reset fails at each step: all rolled back, token usable | none | NEW_FEATURE_SPECIFIC | VTX#resetFailingOnThePasswordUpdate, #...OnTheFailureCounter, #...OnTheVerifiedMark, #...OnTheSessionRevocation | P x4 |
| VTX-19 | SMTP fails after producer committed | `failedSendIsRetried` (event level) | PARTIALLY_COVERED | VTX#smtpFailureAfterTheProducerCommitted | P |
| VCL-01,02,12 | Retention boundary, repeated runs | `SessionCleanupIT` (25h / 1h) | PARTIALLY_COVERED | Cleanup#retentionBoundaryAndRepeatedRuns | P |
| VCL-03,04,10 | Concurrent workers, multi-batch | `SessionCleanupConcurrencyIT` (Sessions only) | NEW_FEATURE_SPECIFIC | Cleanup#workersOverSeveralBatchesDeleteEachRowOnce | P |
| VCL-05,06,07 | SKIP LOCKED then pick-up | none | NEW_FEATURE_SPECIFIC | Cleanup#lockedRowsAreSkippedAndPickedUpLater | P |
| VCL-08,09,10,11 | Cleanup vs verify / resend / reset request / reset submit | none | NEW_FEATURE_SPECIFIC | Cleanup#cleanupRacingAVerification, #...AResend, #...AResetRequest, #...AResetSubmit | P x4 |
| VCL-13..18 | Batch failure rollback; incomplete publication; lock order with Session cleanup | XFC-26 for lock order | PARTIALLY_COVERED / POLICY_DECISION_REQUIRED | not implemented: a rollback of a single `delete` has no meaningful seam; credential row deleted while its publication is incomplete is a delivery policy | |
| VRT-01,02 | Register/resend share quota | `VerificationSendRateLimitIT` | ALREADY_COVERED | none | P |
| VRT-03,08,09 | Concurrent resends sharing an IP; limited ones change nothing | none | NEW_FEATURE_SPECIFIC | Rate#resendsSharingAnAddress | P |
| VRT-04 | One User, several addresses | none | NEW_FEATURE_SPECIFIC | Rate#resendsOfOneUserAcrossSessions | P |
| VRT-05 | Already-verified costs no allowance | none | NEW_FEATURE_SPECIFIC | Rate#alreadyVerifiedResendCostsNoAllowance | P |
| VRT-09,10 | Concurrent reset requests, normalised email | `PasswordResetRateLimitIT.requestPerEmail` (sequential) | PARTIALLY_COVERED | Rate#resetRequestsUnderTheEmailQuota | P |
| VRT-11,13 | Concurrent submits under IP quota; limited ones consume nothing | `submitPerIp` (sequential) | PARTIALLY_COVERED | Rate#resetSubmitsUnderTheAddressQuota | P |
| VRT-12 | Limited request replaces no token | none | NEW_FEATURE_SPECIFIC | Rate#limitedResetRequestReplacesNothing | P |
| VRT-16..18 | Same-key replay vs exhausted quota | none | POLICY_DECISION_REQUIRED | none | |

Short names: Idem = `VerificationResetIdempotencyIT`, CodeRace = `VerificationCodeRaceIT`, PRRace = `PasswordResetRaceIT`, PRVerif = `PasswordResetVerificationRaceIT`, SessRace = `PasswordResetSessionRaceIT`, LoginCred = `LoginCredentialRaceIT`, VTX = `VerificationResetTransactionIT`, Stale = `StaleEmailSuppressionIT`, Redeliv = `NotificationRedeliveryIT`, RcpFail = `RecipientDirectoryFailureIT`, Cleanup = `VerificationResetCleanupIT`, Rate = `VerificationResetRateLimitRaceIT`.

## C. Test changes (all under `src/test/`, all uncommitted)

New support: `testsupport/MethodGate.java` (pause or fail-once spy answer, wait-for-lock helper), `HeldRowLock.java` (a held JDBC transaction), `VerifyResetSupport.java`, `VerifyResetDb.java`.
New test classes: the 12 listed above (`identity/internal/service/verification/` x2, `identity/internal/service/session/` x1, `identity/internal/web/buyer/` x6, `notification/internal/service/` x3). `LoginCredentialRaceIT` (from the previous audit) extended with 7 reset cases and a `RecordingMailSender` constructor parameter. The two `service/verification` classes sit in the production package only because `VerificationCodes.generate/matches` are package-private.

## D. Execution results

All commands from the repo root with `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`.

| Command | Result |
|---|---|
| `./mvnw -o test-compile` (repeated while writing) | exit 0 at the end (earlier runs failed on NullAway / `-Werror` in my tests, fixed) |
| `./mvnw -o -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=<classes> verify`, in several batches while developing | exit 1 (expected: failing tests) |
| Final run, same form, with the 12 new/extended classes plus 19 existing related classes (list in the log) | **209 run, 35 failed, 0 errors, 0 skipped.** Exit 1 (failsafe verify). Every failure is in a new or extended test; every existing test passed |

Failures in the final run: Idempotency 15, `LoginCredentialRaceIT` 7 (4 are D1–D4 from the previous audit, 3 new), `StaleEmailSuppressionIT` 7, `VerificationCodeRaceIT` 4, `PasswordResetRaceIT` 1, `PasswordResetVerificationRaceIT` 1.
Not run: `./mvnw test` (unit/architecture tests), the rest of `./mvnw verify`, `spotless:apply`. During development the first runs of `VerificationCodeRaceIT` and `PasswordResetVerificationRaceIT` errored on a test-seam mistake (spying a repository), fixed before the final run. Three tests first timed out because resubmission needs the clock moved on; fixed the same way `VerificationEmailServiceIT` does.

**Re-run on the current tree (HEAD `f1baced`, uncommitted idempotency store from another session present):** `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./mvnw -o -q -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=<the 12 audit classes> verify` -> **123 run, 35 failed, 0 errors, 0 skipped**, exit 1. Identical failures to the table above (Idempotency 15, `LoginCredentialRaceIT` 7, `StaleEmailSuppressionIT` 7, `VerificationCodeRaceIT` 4, `PasswordResetRaceIT` 1, `PasswordResetVerificationRaceIT` 1). The new platform store exists (`IdempotencyStore`, `IdempotentRequestResolver`) but no identity controller uses `IdempotentRequest` yet, so the four endpoints still ignore the header and the 15 MISSING_TARGET tests still fail. Not run: `./mvnw test`, full `verify`, `spotless:apply`.

## E. Reproduced defects (against existing approved contracts)

All deterministic (parked transaction + real lock wait, or a held JDBC transaction).

| # | Severity | IDs | Test | Interleaving | Expected | Actual | Code |
|---|---|---|---|---|---|---|---|
| R1 | High | PRS-23/24 | `PasswordResetRaceIT#consumptionAndReplacementDoNotDeadlock` | A: reset submit parked after `consume` (token row deleted, uncommitted). B: reset request locks the User row, then waits on the token row. A resumes and needs the User row | A 204, B 202 | PostgreSQL `deadlock detected`; one of them 500 | `PasswordResetTokenService.complete` (token row, then user row) vs `issueFor` (user row via `lockIfActive`, then `upsert`); opposite lock order |
| R2 | High | EVS-26, XFC-35, EVS-30/32 | `CodeRace#resendWaitingOnASuccessfulVerificationIsRefused`, `#resendRacingACorrectVerificationLeavesNoLiveCode`, `PRVerif#staleResendAfterAResetIsRefused` | Resend reads "unverified", the email is then verified (by OTP or by reset), resend continues | 409, no new code, no email | 202; code row re-inserted (or overwritten) for a verified User and a new Verification email is published | `EmailVerificationService.requestCode` / `VerificationCodeService.request`: the verified check is a stale read; `replaceCode`/`save` carry no `email_verified_at is null` guard (ADR-0029) |
| R3 | Medium | EVS-16 | `CodeRace#secondCorrectSubmissionStillSucceeds` | Two correct submissions; the second waits on the code row while the first deletes it | both 204 (already-verified contract) | second gets 422 `IDENTITY_VERIFICATION_CODE_EXPIRED` | `VerificationCodeService.check`: verified shortcut is checked before `claimAttempt`, then 0 rows is read as expired |
| R4 | Medium | EVR-14 | `CodeRace#resendsOnAMissingRowBothSucceed` | No code row. Two resends' UPDATE touch 0 rows, a competing INSERT of the row commits | both 202, one row | both 500 (unique violation on `user_id`) | `VerificationCodeService.storeAndPublish` UPDATE-then-INSERT, no upsert |
| R5 | Medium | XFC-05/13, XFC-08 (same root as D3/D4) | `LoginCred#staleWrongPasswordDoesNotCountAgainstTheResetCredential`, `#staleWrongCurrentPasswordAfterAResetDoesNotCount`, `#staleFailuresAfterAResetDoNotEstablishALockout` | wrong password checked against the old hash, reset commits (count 0), failure recorded | count stays 0, no lock | count 1; five stale failures set `locked_until` on the reset credential | `AuthService.login` / `PasswordService.change` -> `LoginAttemptService.recordFailure` (no hash condition) |

Consequence summary: R2 can mail a code and keep a live code for an already verified User; R5 lets an attacker holding the old password list lock a User out right after a reset; R1 makes concurrent reset request/submit fail with 500.

## F. Missing target features (not defects)

**SOLVED 2026-12-17 for the duplicate-request tests** (all of `VerificationResetIdempotencyIT` and `VerificationResetIdempotencyFailureIT`, see section L). The text below is the state before.

15 tests in `VerificationResetIdempotencyIT` fail only because the `Idempotency-Key` header is ignored: EVR-01..05, 08, 10; EVS-04, 05, 07, 11; PRR-01..03, 07..11; PRS-01..03, 08. 14 more tests there pass today and guard behaviour the target must keep. Also MISSING_TARGET: VTX-10/18.
The 7 `StaleEmailSuppressionIT` tests are "required behaviour" per plan §3 (suppression), not an approved-contract defect; they fail because the listeners check nothing. The report on the fix commit must also state: the fix amends `docs/adr/draft-credential-endpoints-never-replay.md` (it lists every `/api/v1/auth/...` endpoint) and the "state actions take no key" / 2xx-only lines of `concurrency.md`; the stored request hash must be keyed (HMAC) because verify and reset-submit bodies hold secrets; the ADR text says `IDEMPOTENCY_KEY_REUSED` while this audit uses the prompt's `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`.

## G. Blocked and policy-dependent

- **BLOCKED_BY_TEST_INFRASTRUCTURE:** VTX-07 (failure during commit); VCL batch-failure rollback; two Spring contexts for ShedLock (already blocked in the previous audit).
- **MISSING_TARGET_BEHAVIOUR without a seam:** VTX-10/18.
- **POLICY_CONFLICT_WITH_ADR (no test):** XFC-09 login replay, XFC-10 and XFC-41/42 registration replay, XFC-21 refresh replay: draft ADR "credential endpoints never replay" (responses hold tokens). XFC-18 password-change replay: `concurrency.md` "state actions take no key".
- **POLICY_DECISION_REQUIRED:** anonymous scope and fingerprint (PRR-04/05, PRS-04/05/15: only "never changes another User's token or password" asserted); key TTL; mandatory vs optional header; replay against an exhausted quota (VRT-16..18); replay after the credential expired or was replaced (only "no mutation, no extended expiry" asserted); reset-link invalidation after a password change (XFC-17, XFC-12 order); physical deletion of the Verification code row after a reset (not asserted); exact expiry instant (`expires_at > now`); failed-publication retention and sanitization; Recipient `updated_at` on redelivery; OTP collisions across replacements.
- **Out of scope, future inventory:** Google sign-in, profile, avatar, email-change events. Suspension and email-change interactions inside `complete` (`emailChangeCodes.discard` lock order, suspended refusal rollback) were left to `PasswordResetSuspendedIT` and `EmailChange*RaceIT`; note R1's `discard` is exactly the hook the new test pauses on.

## H. Duplicate-test prevention

Reused as is: `PasswordResetTokenRaceIT` (PRS-06/07/16/17/18), `EmailVerificationIT.parallelGuessesAreCapped` (EVS-17), `VerificationCodeRulesIT` (EVR-19/20, EVS-24/25 sequential), `PasswordResetIT` (PRS-20, XFC-28, lockout), `VerificationAndResetLoggingIT` (NTF-34..38), `VerificationEmailServiceIT.failedSendIsRetried` (NTF-17/18), `RecipientDirectoryModuleIT` (RCP-01/09..11), `VerificationSendRateLimitIT`/`MinuteLimitIT`/`PasswordResetRateLimitIT` (VRT-01/02/06/07/14), `SessionCleanupIT` and `SessionCleanupConcurrencyIT`, `SessionRaceIT` (XFC-15, refresh vs change), `AuthTransactionIT`. Extended: `LoginCredentialRaceIT` (instead of a new lockout class). Previous defects D1–D5 not re-implemented. Folded (one test, several IDs): EVS-10, EVS-31, PRS-27, XFC-04, XFC-14, XFC-29, XFC-37.

## I. Production integrity

Update at re-run (HEAD `f1baced`): `git diff --stat` now lists tracked changes (docs/standards, spotbugs-exclude.xml, 4 platform config/error/security classes, spec/ticket) and untracked `platform/**/idempotency/` production files. These come from the separate idempotency-store work, not this audit; this audit wrote nothing outside `src/test/` and `.scratch/auth-concurrency-audit/`. Original check: no tracked file modified (`git diff --stat` was empty); the only untracked paths are `.scratch/auth-concurrency-audit/` (previous plan/report, the plan, this report) and files under `src/test/`, of which 9 are the previous audit's untracked files (one extended by this task: `LoginCredentialRaceIT`). No change under `src/main/`, migrations, config, OpenAPI, specs, ADRs, standards or `CONTEXT.md`. No test disabled, deleted or weakened. HEAD still `aa4f66b`; nothing committed or pushed; no error-log entries. `target/` build output only.


## J. Update 2026-12-17: decisions and tests added

The rows in B and G above that disagree with this section are superseded by it.

**Decisions taken by the user**
- VTX-07 removed from the audit.
- VTX-10/18: write the tests (they fail until the endpoints use the idempotency store).
- XFC-09/10/18/21/41/42: the ADR wins, no test (unchanged from G).
- XFC-12/17: a normal password change invalidates outstanding Reset links.
- Anonymous endpoints (Reset request, Reset submit): scope = key + operation, no IP. A server-issued anonymous identifier may replace it later. PRR-05: the email is normalised (strip, lower case) before it is compared.
- VRT-16..18 (replay vs exhausted quota): no tests.
- VCL: no stale-event / incomplete-publication test; only "a batch never deletes a live or retained row". Expired rows missed by one run are deleted by the next.
- Folded scenarios get their own tests.
- **Resolved (2026-12-17):** the plan wins for the two Password-reset endpoints: they replay, and the fix commit amends `docs/adr/draft-credential-endpoints-never-replay.md` (it lists every `/api/v1/auth/...` endpoint). Registration, login, refresh and Google sign-in still never replay (ADR wins, no test).

**Test changes** (all under `src/test/`)
- `VerifyResetSupport.keyed`: the label is now turned into a UUID (the store requires a UUID header; a label like `evr-1` would be a 400 once wired).
- `VerificationResetIdempotencyIT` +11 tests: PRR-04 (`sameKeyForAnotherEmailIsAMismatch`), PRR-05 (`sameKeyWithTheSameEmailInAnotherSpellingIsTheSameRequest`), PRS-04 (`sameKeyWithAnotherTokenIsAMismatch`), PRS-05 (`sameKeyWithAnotherPasswordIsAMismatch`), PRS-15 (`sameKeyOnAnotherOperationIsIndependent`), EVS-02 scope (`sameKeyOnResendAndVerifyAreIndependent`), EVS-10 (`retryingTheAttemptThatBurnedTheCodeRepeatsNothing`), XFC-29 (`replayedResetRevokesNoLaterSession`), XFC-37 (`verifyReplayAfterResetChangesNothing`). The old "settled part" tests for PRR-04/05 and PRS-04/05/15 stay.
- New `VerificationResetIdempotencyFailureIT` (spy on `IdempotencyKeyRepository.storeResponse`): VTX-10 `wrongCodeWhoseResultCannotBeStoredIsOneAttempt`, VTX-18 `resetWhoseResultCannotBeStoredRollsBack`. Both MISSING_TARGET_BEHAVIOUR.
- New `PasswordChangeResetRaceIT`: XFC-12/17 `resetLinkIsRefusedAfterAPasswordChange`, XFC-12/16 `changeRacingAResetSubmitHasOneWinner`, XFC-14 `resetClearsFailuresOfPasswordChange`.
- `LoginCredentialRaceIT` +1: XFC-04 `loginDuringAnUncommittedResetLeavesNoSession` (passes).
- `VerificationCodeRaceIT` +1: EVS-31 `manyResendsWaitingOnASuccessfulVerificationAreRefused` (two resends: the test pool has 4 connections).
- `PasswordResetRaceIT` +1: PRS-27 `manyReplacementsRacingAnOldTokenSubmit` (two requests, same reason).
- `VerificationResetCleanupIT` +1: `activeAndRetainedRowsSurviveEveryBatch` (passes).
- Javadoc of `VerificationResetTransactionIT` updated (VTX-07 dropped, VTX-10/18 moved).

**Run** (JDK 25, the 14 audit classes, same command form as D): **141 run, 46 failed, 0 errors, 0 skipped**, exit 1. Failures: Idempotency 20, `LoginCredentialRaceIT` 7, `StaleEmailSuppressionIT` 7, `VerificationCodeRaceIT` 5, `VerificationResetIdempotencyFailureIT` 2, `PasswordChangeResetRaceIT` 2, `PasswordResetRaceIT` 2, `PasswordResetVerificationRaceIT` 1. Spotless was applied to the test files only (`-DspotlessFiles`); `./mvnw test` and the full `verify` were not run.

**New failures and what they are**
- Missing target behaviour (header still ignored by these endpoints): the 5 new idempotency tests PRR-04, PRR-05, PRS-04, PRS-05, XFC-29, plus VTX-10 and VTX-18.
- Defect against the decided policy (new, R6): XFC-17 `resetLinkIsRefusedAfterAPasswordChange` (the link still works after a password change) and XFC-12/16 `changeRacingAResetSubmitHasOneWinner` (reset parked after consuming its link, a password change commits, then the reset overwrites it: both 204, lost update). Classes: `PasswordResetTokenService.complete`, `PasswordService.change`.
- Same defects as before, now also reached by more waiters: EVS-31 (R2: both waiting resends get 202), PRS-27 (R1: a request dies with 500 from the lock-order deadlock).
- Passing guards: EVS-02 scope, PRS-15, EVS-10 (retry of the burning attempt), XFC-37, XFC-04, XFC-14, the cleanup test.

**Error code (resolved):** `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` is the code the tests expect. The platform store currently throws `IDEMPOTENCY_KEY_REUSED` (`PlatformErrorCode`, ADR text), so the mismatch tests also fail until the code is renamed or added; the maintainer must align the store, the ADR and OpenAPI with it.

**Production integrity at this update:** the tracked modified files are the same ones as at the start of this session (docs/standards, spec/ticket, spotbugs-exclude.xml, four platform classes), none touched by this task; no commit, no push, no error-log entry.


## K. Full `./mvnw -o verify` (2026-12-17), every failing test

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./mvnw -o verify -Dmaven.test.failure.ignore=true` (failures ignored so the build reaches its end; exit 0 and BUILD SUCCESS only because of that flag). 41 min. Unit/architecture tests: 284 run, 1 failure. Integration tests: 736 run, 46 failures, 57 errors. 106 distinct failing tests: 46 in the audit classes, 60 elsewhere.

**Not a clean run.** Midway the Postgres Testcontainer stopped accepting connections (`Connection to localhost:34768 refused`, Hikari `total=0`). Every later test that needs the database errored with `Failed to obtain JDBC Connection` or could not start its context: 59 tests in K2 (test-infrastructure failure, not defects; not investigated further, re-run those classes alone for a real result). Coverage and OpenAPI drift were not evaluated as a gate because of the failure-ignore flag.

### K1. Audit tests that failed (46): the expected, valid regression tests
Reasons: sections E, F, J. All 46 are assertion failures, none infrastructure. This is the same 46 as the focused run in section J. Per class: Idempotency 20, `LoginCredentialRaceIT` 7, `StaleEmailSuppressionIT` 7, `VerificationCodeRaceIT` 5, `VerificationResetIdempotencyFailureIT` 2, `PasswordChangeResetRaceIT` 2, `PasswordResetRaceIT` 2, `PasswordResetVerificationRaceIT` 1.

| Class | Test | Kind | Message |
|---|---|---|---|
| `LoginCredentialRaceIT` | `changeVerifiedBeforeTheLockoutIsRefused` | failure |  expected: 423  but was: 204 |
| `LoginCredentialRaceIT` | `loginVerifiedBeforeTheLockoutDoesNotClearIt` | failure | [the lock was cleared by a login that started before it]  Expecting actual not to be null |
| `LoginCredentialRaceIT` | `staleFailuresAfterAResetDoNotEstablishALockout` | failure | [stale failures locked the reset credential]  expected: null  but was: 2026-11-29T10:30:30 |
| `LoginCredentialRaceIT` | `staleWrongCurrentPasswordAfterAResetDoesNotCount` | failure | [a stale failure counted against the reset credential]  expected: 0  but was: 1 |
| `LoginCredentialRaceIT` | `staleWrongCurrentPasswordDoesNotCountAgainstTheNewCredential` | failure | [a stale failure counted against the new credential]  expected: 0  but was: 1 |
| `LoginCredentialRaceIT` | `staleWrongPasswordDoesNotCountAgainstTheNewCredential` | failure | [a failure on the old hash counted against the new credential]  expected: 0  but was: 1 |
| `LoginCredentialRaceIT` | `staleWrongPasswordDoesNotCountAgainstTheResetCredential` | failure | [a failure on the old hash counted against the reset credential]  expected: 0  but was: 1 |
| `PasswordChangeResetRaceIT` | `changeRacingAResetSubmitHasOneWinner` | failure | [reset 204, change 204: both succeeded or both failed]  Expecting value to be true but was |
| `PasswordChangeResetRaceIT` | `resetLinkIsRefusedAfterAPasswordChange` | failure |  expected: 422  but was: 204 |
| `PasswordResetRaceIT` | `consumptionAndReplacementDoNotDeadlock` | failure | [the request]  expected: 202  but was: 500 |
| `PasswordResetRaceIT` | `manyReplacementsRacingAnOldTokenSubmit` | failure | [a request]  expected: 202  but was: 500 |
| `PasswordResetVerificationRaceIT` | `staleResendAfterAResetIsRefused` | failure |  expected: 409  but was: 202 |
| `StaleEmailSuppressionIT` | `expiredResetEventSendsNothing` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `expiredVerificationEventSendsNothing` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `olderResetEventAfterANewerToken` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `olderVerificationEventAfterANewerCode` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `resetEventAfterTheTokenWasUsed` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `verificationEventAfterAReset` | failure | A mail that must not be sent was sent |
| `StaleEmailSuppressionIT` | `verificationEventAfterVerification` | failure | A mail that must not be sent was sent |
| `VerificationCodeRaceIT` | `manyResendsWaitingOnASuccessfulVerificationAreRefused` | failure |  expected: 409  but was: 500 |
| `VerificationCodeRaceIT` | `resendRacingACorrectVerificationLeavesNoLiveCode` | failure |  expected: 409  but was: 202 |
| `VerificationCodeRaceIT` | `resendWaitingOnASuccessfulVerificationIsRefused` | failure |  expected: 409  but was: 202 |
| `VerificationCodeRaceIT` | `resendsOnAMissingRowBothSucceed` | failure |  expected: 202  but was: 500 |
| `VerificationCodeRaceIT` | `secondCorrectSubmissionStillSucceeds` | failure |  expected: 204  but was: 422 |
| `VerificationResetIdempotencyFailureIT` | `resetWhoseResultCannotBeStoredRollsBack` | failure |  Expecting actual:   204 to be greater than or equal to:   500 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyFailureIT` | `wrongCodeWhoseResultCannotBeStoredIsOneAttempt` | failure | [a result that could not be recorded]  Expecting actual:   422 to be greater than or equal **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `concurrentSameKeyResendsAreOneOperation` | failure | Expected exactly 2 of the Verification code emails to the address to be sent, and no more **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `concurrentSameKeyResetRequestsAreOneOperation` | failure | Expected exactly 1 of the Reset link emails to the address to be sent, and no more **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `concurrentSameKeyResetSubmitsAreOneOperation` | failure |  Expecting all elements of:   [422, 204, 422, 422, 422, 422] to satisfy given requirements **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `concurrentSameKeyWrongCodeCountsOnce` | failure |  expected: 1  but was: 5 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `oldFailedAttemptRetriedAfterAResendCountsNothing` | failure |  expected: 0  but was: 1 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayAfterConsumptionMakesNoToken` | failure |  expected: 0  but was: 1 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayDoesNotExtendTheExpiry` | failure |  expected: 2026-11-29T10:20:30Z  but was: 2026-11-29T10:26:30Z **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayDoesNotExtendTheTokenExpiry` | failure |  expected: 2026-11-29T10:45:30Z  but was: 2026-11-29T10:55:30Z **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayDoesNotOverwriteANewerCode` | failure |  expected: "07064124c8aa7ac1b229cb8bbb9d650f9f1a6a9a5eb1caf6dc536d3a16d18944"  but was: "8 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayDoesNotOverwriteANewerToken` | failure |  expected: "b7bd6c34cc0495fc2eb996ba4058e71c9be8134be35e26a0f79bf4fdbfbb29bb"  but was: "d **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `replayedResetRevokesNoLaterSession` | failure |  expected: 204  but was: 422 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyDifferentCodeIsAMismatch` | failure |  expected: "IDEMPOTENCY_KEY_PAYLOAD_MISMATCH"  but was: "IDENTITY_VERIFICATION_CODE_INVALI **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyForAnotherEmailIsAMismatch` | failure |  expected: 422  but was: 202 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyResendReplaysTheFirstResult` | failure |  expected: "498d572b6d4078f8f9d5d9fca557acfdf0b69913c3aa823544b28bf8860e8c97"  but was: "5 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyResetRequestKeepsTheCommittedToken` | failure |  expected: "32a1ed683c50f06473793f33d70f4c7ddc3e9a215afb9dadf502c772024297db"  but was: "e **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyResetSubmitReplays` | failure |  expected: 204  but was: 422 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyWithAnotherPasswordIsAMismatch` | failure |  expected: "IDEMPOTENCY_KEY_PAYLOAD_MISMATCH"  but was: "IDENTITY_RESET_TOKEN_INVALID" **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyWithAnotherTokenIsAMismatch` | failure |  expected: 422  but was: 204 **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sameKeyWithTheSameEmailInAnotherSpellingIsTheSameRequest` | failure |  expected: "d781955e0a10156edf1261e03265d3cf221df8906c03795a031ad573fc968fdb"  but was: "c **SOLVED 2026-12-17** |
| `VerificationResetIdempotencyIT` | `sequentialSameKeyWrongCodeCountsOnce` | failure |  expected: 1  but was: 2 **SOLVED 2026-12-17** |

### K2. Other failures (60): not from this audit
- `BucketLifecycleRaceTest` (unit test from the previous audit): a purge splits a rate-limit bucket so keys exceed capacity (expected 0, was 25). A reproduced race of the previous audit, not new.
- The rest: the database container was gone, or a context could not start.

| Class | Test | Kind | Message |
|---|---|---|---|
| `BucketLifecycleRaceTest` | `purgeRacingFirstConsumptionNeverDoublesTheQuota` | failure | [keys granted more than their capacity of 1 because a purge split the bucket]  expected: 0 |
| `ConfirmFailuresIT` | `anotherUsersImageIsNotFound` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `confirmBeforeUpload` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `sizeMismatchIsRejected` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `textFileIsRejected` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `tooNarrowIsRejected` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `tooWideIsRejected` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `undecodableIsRejected` | error | Failed to obtain JDBC Connection |
| `ConfirmFailuresIT` | `unknownImageIsNotFound` | error | Failed to obtain JDBC Connection |
| `ConfirmImageIT` | `confirmLogsNoPresignedUrl(CapturedOutput)` | error | Failed to obtain JDBC Connection |
| `ConfirmImageIT` | `confirmRecordsUpdatedBy` | error | Failed to obtain JDBC Connection |
| `ConfirmImageIT` | `confirmServesEveryUrl` | error | Failed to obtain JDBC Connection |
| `ConfirmImageIT` | `initializationError` | error |  |
| `ConfirmImageIT` | `pendingKeysAreNotPublic` | error | Failed to obtain JDBC Connection |
| `ConfirmImageIT` | `rotatesAndStripsMetadata` | error | Failed to obtain JDBC Connection |
| `ConfirmRaceIT` | `anotherConfirmFinishedFirst` | error | Failed to resolve parameter [org.springframework.test.web.servlet.MockMvc mvc] in construc |
| `ConfirmRaceIT` | `cleanupJobWonWhileWaiting` | error | Failed to resolve parameter [org.springframework.test.web.servlet.MockMvc mvc] in construc |
| `DatabaseCleanupIT` | `flywayHistoryIsKept` | error | Failed to obtain JDBC Connection |
| `DatabaseCleanupIT` | `storedRowIsVisible` | error | Failed to obtain JDBC Connection |
| `DatabaseCleanupIT` | `tablesAreEmptyBetweenTests` | error | Failed to obtain JDBC Connection |
| `EmailChangeCodeMailModuleIT` | `codeListenerDeliveredTwice(Scenario)` | error | Could not open JPA EntityManager for transaction |
| `MediaApiIT` | `emptyPasses` | error | Failed to obtain JDBC Connection |
| `MediaApiIT` | `foreignRefused` | error | Failed to obtain JDBC Connection |
| `MediaApiIT` | `mixRefused` | error | Failed to obtain JDBC Connection |
| `MediaApiIT` | `ownConfirmedPass` | error | Failed to obtain JDBC Connection |
| `MediaApiIT` | `pendingRefused` | error | Failed to obtain JDBC Connection |
| `MediaApiIT` | `unknownRefused` | error | Failed to obtain JDBC Connection |
| `PasswordResetEmailServiceIT` | `duplicateDeliveryRepeatsTheSameLink` | error | Failed to obtain JDBC Connection |
| `PasswordResetEmailServiceIT` | `handledPublicationIsDeleted` | error | Failed to obtain JDBC Connection |
| `RecipientDirectoryIT` | `registrationLeadsToADirectoryEntry` | error | Failed to obtain JDBC Connection |
| `RepeatConfirmIT` | `concurrentConfirms` | error | Failed to obtain JDBC Connection |
| `RepeatConfirmIT` | `sequentialConfirms` | error | Failed to obtain JDBC Connection |
| `SlotRateLimitIT` | `rateLimit` | error | Failed to resolve parameter [org.springframework.test.web.servlet.MockMvc mvc] in construc |
| `SlotRateLimitIT` | `rateLimitIsPerUser` | error | Failed to resolve parameter [org.springframework.test.web.servlet.MockMvc mvc] in construc |
| `TestClockIT` | `advanceMovesApplicationTime` | error | Failed to obtain JDBC Connection |
| `TestClockIT` | `clockIsResetBetweenTests` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `initializationError` | error |  |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[1]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[2]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[3]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[4]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[5]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[6]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[7]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[8]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `invalidRequestsAreRefused(String)[9]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `nonNumericSizeIsMalformed` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `pendingObjectsAreNotPubliclyReadable` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `putWithAnotherLengthIsRefused` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `putWithAnotherTypeIsRefused` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `putWithTheReturnedHeadersLandsInStorage` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `slotRequestAnswersWithTheUploadDetails` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `slotRequestLogsNoPresignedUrl(CapturedOutput)` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `unauthenticatedIsRefused` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `validRequestsPass(String)[1]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `validRequestsPass(String)[2]` | error | Failed to obtain JDBC Connection |
| `UploadSlotIT` | `validRequestsPass(String)[3]` | error | Failed to obtain JDBC Connection |
| `VerificationEmailServiceIT` | `duplicateDeliveryRepeatsTheSameCode` | error | Failed to obtain JDBC Connection |
| `VerificationEmailServiceIT` | `failedSendIsRetried` | error | Failed to obtain JDBC Connection |
| `VerificationEmailServiceIT` | `handledPublicationIsDeleted` | error | Failed to obtain JDBC Connection |

### K3. Re-run of the infrastructure failures (2026-12-17)

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./mvnw -o -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=<the 13 classes of K2 except BucketLifecycleRaceTest> verify` (`ConfirmFailuresIT, ConfirmImageIT, ConfirmRaceIT, DatabaseCleanupIT, EmailChangeCodeMailModuleIT, MediaApiIT, PasswordResetEmailServiceIT, RecipientDirectoryIT, RepeatConfirmIT, SlotRateLimitIT, TestClockIT, UploadSlotIT, VerificationEmailServiceIT`). Exit 0: **57 run, 0 failures, 0 errors, 0 skipped.** All K2 database errors were the container outage of the full run, not defects. The only real failure outside the audit in the full run is `BucketLifecycleRaceTest` (previous audit, not re-run).


## L. Duplicate-request tests solved (2026-12-17)

**Status: SOLVED.** `VerificationResetIdempotencyIT` (39 tests) and `VerificationResetIdempotencyFailureIT` (2 tests) pass: 41 run, 0 failed. Other failures in this report (race, suppression, lockout, lock-order) are not part of this fix and stay open.

What was done:
- The four endpoints take an optional `Idempotency-Key` and call `IdempotencyApi.execute` in one transaction: `POST /me/email-verification/code`, `POST /me/email-verification`, `POST /auth/password-reset/request`, `POST /auth/password-reset`. `EmailVerificationService` and `PasswordResetService` own the transaction for the keyed path only; the unkeyed path is unchanged.
- Verify stores its outcome (`VERIFIED` / `WRONG` / `EXPIRED`), so a retried wrong code gets the same 422 and counts no second guess (EVS-04/05/09/10/11). Resend stores the expiry only, never the code. Reset request and submit store `true`, never the link or the password.
- Scope is `IdempotencyApi.scope(user, operation)`, so one key on two operations is two requests (EVS-02, PRS-15); the anonymous Reset endpoints use the operation alone. The Reset request is compared by its normalised email (PRR-05).
- Error code renamed `IDEMPOTENCY_KEY_REUSED` -> `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` (code, tests, standards, OpenAPI, spec). `IdempotentRequest` may be `@Nullable` (header optional, shown as `required: false`).
- VTX-10/18 pass without a special case: the result is stored in the same transaction as the work, so a failed store rolls both back.
- ADR `draft-credential-endpoints-never-replay` and `concurrency.md` / `api.md` amended as section F asked.

Left open: the stored `request_hash` is plain SHA-256 (not HMAC) of method, path and body. For verify it covers a 6-digit code, so a leaked `idempotency_keys` row within its 24 hours could reveal it. Needs a server secret in `platform`; not done here. The keyed Reset submit hashes the password inside the transaction.


## M. Re-run of the 14 audit classes (2026-12-17, after the idempotency fix)

Command: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./mvnw -o -q -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=<the 14 classes> verify`. **141 run, 24 failed, 0 errors, 0 skipped** (section J: 46 failed). The 22 that went green are the idempotency tests of section L. `Idempotency` and `IdempotencyFailure` are now 39/39 and 2/2.

| Class | Run | Failed | Open failures (all assertion failures, none infrastructure) |
|---|---|---|---|
| `VerificationResetIdempotencyIT` | 39 | 0 | **SOLVED** |
| `VerificationResetIdempotencyFailureIT` | 2 | 0 | **SOLVED** |
| `LoginCredentialRaceIT` | 15 | 7 | R5 / D1-D4: `changeVerifiedBeforeTheLockoutIsRefused`, `loginVerifiedBeforeTheLockoutDoesNotClearIt`, `staleFailuresAfterAResetDoNotEstablishALockout`, `staleWrongCurrentPasswordAfterAResetDoesNotCount`, `staleWrongCurrentPasswordDoesNotCountAgainstTheNewCredential`, `staleWrongPasswordDoesNotCountAgainstTheNewCredential`, `staleWrongPasswordDoesNotCountAgainstTheResetCredential` |
| `StaleEmailSuppressionIT` | 7 | 7 | listeners suppress nothing (section F) |
| `VerificationCodeRaceIT` | 13 | 5 | R2/R3/R4: `manyResendsWaitingOnASuccessfulVerificationAreRefused`, `resendRacingACorrectVerificationLeavesNoLiveCode`, `resendWaitingOnASuccessfulVerificationIsRefused`, `resendsOnAMissingRowBothSucceed`, `secondCorrectSubmissionStillSucceeds` |
| `PasswordChangeResetRaceIT` | 3 | 2 | R6: `changeRacingAResetSubmitHasOneWinner`, `resetLinkIsRefusedAfterAPasswordChange` |
| `PasswordResetRaceIT` | 9 | 2 | R1: `consumptionAndReplacementDoNotDeadlock`, `manyReplacementsRacingAnOldTokenSubmit` |
| `PasswordResetVerificationRaceIT` | 8 | 1 | R2: `staleResendAfterAResetIsRefused` |
| `PasswordResetSessionRaceIT`, `VerificationResetTransactionIT`, `NotificationRedeliveryIT`, `RecipientDirectoryFailureIT`, `VerificationResetCleanupIT`, `VerificationResetRateLimitRaceIT` | 5+18+5+3+8+6 | 0 | pass |

Not run: `./mvnw test` and full `verify` for this table (`./mvnw test` was run separately: only the known flaky `BucketLifecycleRaceTest` errored).

## L. Update 2026-12-18: the two completion-failure tests

New test seam `testsupport/FailCompletion` (a spy on `EventPublicationRepository` that throws, before the real call, when a publication's completion is registered for an event that mentions one address; every other call and publication runs for real).

- **RCP-09** `RecipientDirectoryFailureIT#failedCompletionIsSafeUnderRedelivery`: the completion of a `UserRegisteredEvent` cannot be recorded; the publication stays pending; after the failure is gone and it is redelivered, the directory has exactly one entry with the registered name. **Passes.**
- **NTF-19/20** `NotificationRedeliveryIT#sentButNotCompletedIsRepeatedWithTheSameCode`: registration's Verification email goes out, its completion cannot be recorded; after redelivery a second email with the same code arrives, the code hash is unchanged and nothing is pending. **Passes.** (ADR-0026 accepts the repeated email.)

**Finding on the premise of RCP-09:** the completion is registered inside the listener's own transaction (Modulith `@ApplicationModuleListener`), so a failed completion rolls the listener's database work back with it: "work committed, completion failed" cannot be produced for a database-only listener. The test therefore asserts only what is observable (pending publication, one correct entry after redelivery) and does not assert whether the entry exists in between. For the email listener the external send is not rolled back, which is why NTF-19/20 repeats the email.

Run (`-Dit.test=NotificationRedeliveryIT,RecipientDirectoryFailureIT`, JDK 25): 10 run, 0 failures. Spotless applied to the three touched files only. Tracked changes in the tree are not from this task (git shows 5 modified tracked files now; none under `src/test/`).


## M. Pass/fail of the catalog-and-stock audit's tests (run 2026-12-18)

These tests were written by the other audit (`.scratch/catalog-stock-audit/`, notes in its `report.md` and `inventory.md`); I did not write or edit them. I ran the 37 new classes once, together, to record a fresh result: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./mvnw -o -Dtest=NONE -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=<37 classes> verify`, exit 1 (failures). **219 run: 161 pass, 56 fail, 2 error, 0 skipped.** The 9 `*IdempotencyTargetIT` classes are 43 tests, 9 pass (controls: different keys stay independent) and 34 fail by design (no `Idempotency-Key` support outside the four identity endpoints, root cause RC-IDEM). The other 28 classes fail 24 tests, each a reproduced defect or an unresolved policy in that audit's report (root causes RC1..RC9 there).

**Two results to check, both in the tests, not in production:**
- `CatalogConcurrencyRaceIT#optionCreatesOfOneName` ERROR is a `ConcurrentModificationException` thrown by MockMvc (`AbstractMockHttpServletRequestBuilder.postProcessRequest`) because one request builder is shared by the racing threads (`RaceSupport.raceAll(n, task)` runs the same task, and the task reuses one builder). Its other report (OPT-22: 500 from the unique index) did not run to its assertion in this run. Fix the test by building the request inside the task; I did not change it.
- `EmailChangeIdempotencyTargetIT#concurrentSameKeyStarts` ERROR is a 10 s await timeout (no key support, so the target never holds).

### M1. Per class

| Class | Tests | Pass | Fail/Error |
|---|---|---|---|
| `AddressIdempotencyTargetIT` | 6 | 0 | 6 |
| `AddressRaceIT` | 11 | 11 | 0 |
| `AdminBootstrapRaceIT` | 5 | 5 | 0 |
| `AdminGrantPolicyIT` | 3 | 0 | 3 |
| `AuditEventsAndRulesIT` | 7 | 7 | 0 |
| `AvatarIdempotencyTargetIT` | 2 | 1 | 1 |
| `CatalogConcurrencyRaceIT` | 25 | 23 | 2 |
| `CatalogInvariantIT` | 13 | 13 | 0 |
| `CatalogRulesIT` | 15 | 12 | 3 |
| `EmailChangeCredentialRaceIT` | 5 | 0 | 5 |
| `EmailChangeDirectoryIT` | 3 | 3 | 0 |
| `EmailChangeFaultIT` | 5 | 5 | 0 |
| `EmailChangeIdempotencyTargetIT` | 7 | 1 | 6 |
| `EmailChangeIssuanceRaceIT` | 2 | 0 | 2 |
| `EmailChangeProofRaceIT` | 2 | 2 | 0 |
| `EmailChangeRacesIT` | 4 | 4 | 0 |
| `GoogleLinkRaceIT` | 1 | 0 | 1 |
| `GoogleRacesIT` | 6 | 6 | 0 |
| `IdentityRulesIT` | 14 | 13 | 1 |
| `MediaConfirmConsistencyIT` | 3 | 2 | 1 |
| `MediaIdempotencyTargetIT` | 3 | 1 | 2 |
| `MediaRulesIT` | 6 | 6 | 0 |
| `MediaStorageFaultIT` | 8 | 8 | 0 |
| `OptionIdempotencyTargetIT` | 4 | 0 | 4 |
| `PendingImageCleanupRulesIT` | 5 | 5 | 0 |
| `ProductIdempotencyTargetIT` | 9 | 3 | 6 |
| `ProductPublishRaceIT` | 5 | 5 | 0 |
| `ProfileAvatarRaceIT` | 7 | 7 | 0 |
| `ProfileIdempotencyTargetIT` | 2 | 0 | 2 |
| `RecipientEventOrderingIT` | 3 | 0 | 3 |
| `SellerRegistrationRollbackIT` | 1 | 1 | 0 |
| `SellerRegistrationTokenRaceIT` | 6 | 5 | 1 |
| `ShopIdempotencyTargetIT` | 3 | 0 | 3 |
| `ShopRaceIT` | 4 | 2 | 2 |
| `StockReservedRaceIT` | 2 | 2 | 0 |
| `VariantIdempotencyTargetIT` | 7 | 3 | 4 |
| `VariantStockConsistencyIT` | 5 | 5 | 0 |

### M2. Per test

| Class | Test | Result | Message |
|---|---|---|---|
| `AddressIdempotencyTargetIT` | `concurrentSameKeyCreates` | FAIL |  expected: 1  but was: 2 |
| `AddressIdempotencyTargetIT` | `createReplayedAfterTheAddressWasDeleted` | FAIL |  expected: "201 {"id":"01a28973-2670-724e-9272-708d0506dbf2","recipientName":"An","phone":"090123456 |
| `AddressIdempotencyTargetIT` | `makeDefaultReplayedAfterANewerDefault` | FAIL |  expected: "01a28973-270d-79cd-9fbf-b377f83df1eb"  but was: "01a28973-2705-7edf-a9d5-742371dfcbf3" |
| `AddressIdempotencyTargetIT` | `sameKeyCreate` | FAIL |  expected: "201 {"id":"01a28973-2798-7807-a8f8-bd89e1922539","recipientName":"An","phone":"090123456 |
| `AddressIdempotencyTargetIT` | `sameKeyDelete` | FAIL |  Expecting actual:   [204, 404] to contain exactly (and in same order):   [204, 204] but some elemen |
| `AddressIdempotencyTargetIT` | `updateReplayedAfterANewerUpdate` | FAIL |  expected: "Newer"  but was: "First" |
| `AddressRaceIT` | `deleteDefaultRacingCreate` | PASS |  |
| `AddressRaceIT` | `deleteDefaultRacingDeleteOther` | PASS |  |
| `AddressRaceIT` | `failureWhileCreatingADefault` | PASS |  |
| `AddressRaceIT` | `failureWhileDeletingTheDefault` | PASS |  |
| `AddressRaceIT` | `failureWhileMakingDefault` | PASS |  |
| `AddressRaceIT` | `makeDefaultRacingDelete` | PASS |  |
| `AddressRaceIT` | `severalDefaultCreates` | PASS |  |
| `AddressRaceIT` | `twoDeletes` | PASS |  |
| `AddressRaceIT` | `twoFirstCreates` | PASS |  |
| `AddressRaceIT` | `updateRacingDelete` | PASS |  |
| `AddressRaceIT` | `updateRacingMakeDefault` | PASS |  |
| `AdminBootstrapRaceIT` | `grantRacingPasswordReset` | PASS |  |
| `AdminBootstrapRaceIT` | `grantRacingRefresh` | PASS |  |
| `AdminBootstrapRaceIT` | `grantRacingVerification` | PASS |  |
| `AdminBootstrapRaceIT` | `otherRolesKept` | PASS |  |
| `AdminBootstrapRaceIT` | `startupGrantsAndLeavesTheOldToken` | PASS |  |
| `AdminGrantPolicyIT` | `emailChangeProofGrantsAdmin` | FAIL |  Expecting actual:   ["BUYER"] to contain exactly in any order:   ["BUYER", "ADMIN"] but could not f |
| `AdminGrantPolicyIT` | `googleSignInGrantsAdmin` | FAIL |  Expecting actual:   ["BUYER"] to contain exactly in any order:   ["BUYER", "ADMIN"] but could not f |
| `AdminGrantPolicyIT` | `suspendedUserCannotRegisterAsSeller` | FAIL |  Expecting actual:   200 to be in:   [401, 403]  |
| `AuditEventsAndRulesIT` | `identityEventsCarryTheRightData` | PASS |  |
| `AuditEventsAndRulesIT` | `pendingImageIsNotAnAvatar` | PASS |  |
| `AuditEventsAndRulesIT` | `registrationKeepsRolesAndOldClaims` | PASS |  |
| `AuditEventsAndRulesIT` | `registrationRacingAnEmailChange` | PASS |  |
| `AuditEventsAndRulesIT` | `rejectedRenamePublishesNothing` | PASS |  |
| `AuditEventsAndRulesIT` | `rejectedTokensCreateNothing` | PASS |  |
| `AuditEventsAndRulesIT` | `repeatedTakeover` | PASS |  |
| `AvatarIdempotencyTargetIT` | `assignmentReplayedAfterANewerOne` | FAIL |  expected: 01a28973-5994-772c-8e70-fec73a89c9da  but was: 01a28973-595b-7d1c-bcd9-915a1d8a4b84 |
| `AvatarIdempotencyTargetIT` | `sameKeyAssignment` | PASS |  |
| `CatalogConcurrencyRaceIT` | `concurrentOptionReplacements` | PASS |  |
| `CatalogConcurrencyRaceIT` | `concurrentReplacements` | PASS |  |
| `CatalogConcurrencyRaceIT` | `concurrentVariantUpdates` | PASS |  |
| `CatalogConcurrencyRaceIT` | `failedMultiValueReplacementChangesNothing` | PASS |  |
| `CatalogConcurrencyRaceIT` | `faultDuringCombinedUpdate` | PASS |  |
| `CatalogConcurrencyRaceIT` | `faultDuringVariantDelete` | PASS |  |
| `CatalogConcurrencyRaceIT` | `hideRacingArchive` | PASS |  |
| `CatalogConcurrencyRaceIT` | `optionCreatesAtTheLimit` | PASS |  |
| `CatalogConcurrencyRaceIT` | `optionCreatesOfOneName` | ERROR | java.util.ConcurrentModificationException |
| `CatalogConcurrencyRaceIT` | `optionDeleteRacingVariantCreate` | PASS |  |
| `CatalogConcurrencyRaceIT` | `optionRacingArchive` | PASS |  |
| `CatalogConcurrencyRaceIT` | `optionRenameRacingPublish` | PASS |  |
| `CatalogConcurrencyRaceIT` | `publishRacingArchive` | PASS |  |
| `CatalogConcurrencyRaceIT` | `publishRacingHide` | PASS |  |
| `CatalogConcurrencyRaceIT` | `renamingTwoOptionsToOneName` | FAIL |  Expecting all elements of:   ["500 INTERNAL_ERROR"] to satisfy given requirements, but these elemen |
| `CatalogConcurrencyRaceIT` | `replacementRacingArchive` | PASS |  |
| `CatalogConcurrencyRaceIT` | `replacementRacingPublish` | PASS |  |
| `CatalogConcurrencyRaceIT` | `stockUpdateRacingPublish` | PASS |  |
| `CatalogConcurrencyRaceIT` | `stockUpdateRacingVariantDelete` | PASS |  |
| `CatalogConcurrencyRaceIT` | `twoVariantsToOneSku` | PASS |  |
| `CatalogConcurrencyRaceIT` | `valueRemovalRacingVariantCreate` | PASS |  |
| `CatalogConcurrencyRaceIT` | `valueRemovalRacingVariantDelete` | PASS |  |
| `CatalogConcurrencyRaceIT` | `variantCreateRacingPublish` | PASS |  |
| `CatalogConcurrencyRaceIT` | `variantDeleteRacingArchive` | PASS |  |
| `CatalogConcurrencyRaceIT` | `variantUpdateRacingArchive` | PASS |  |
| `CatalogInvariantIT` | `archiveFromActiveAndFromHidden` | PASS |  |
| `CatalogInvariantIT` | `archiveRacingOptionWrites` | PASS |  |
| `CatalogInvariantIT` | `concurrentProductCreations` | PASS |  |
| `CatalogInvariantIT` | `differentCombinationsBothCreate` | PASS |  |
| `CatalogInvariantIT` | `failedPublishDoesNotSetFirstPublishedAt` | PASS |  |
| `CatalogInvariantIT` | `onHandBoundaries` | PASS |  |
| `CatalogInvariantIT` | `productCreateRollsBack` | PASS |  |
| `CatalogInvariantIT` | `sameTransitionRaces` | PASS |  |
| `CatalogInvariantIT` | `setOnHandOfAnUnknownVariant` | PASS |  |
| `CatalogInvariantIT` | `unknownVariant` | PASS |  |
| `CatalogInvariantIT` | `unrelatedStockUpdates` | PASS |  |
| `CatalogInvariantIT` | `valueAddsNearTheLimit` | PASS |  |
| `CatalogInvariantIT` | `zeroStockStillPublishes` | PASS |  |
| `CatalogRulesIT` | `combinationRules` | PASS |  |
| `CatalogRulesIT` | `concurrentDeactivations` | FAIL |  Expecting actual:   [409, 200] to contain exactly (and in same order):   [200, 200] but some elemen |
| `CatalogRulesIT` | `concurrentReactivations` | FAIL |  Expecting actual:   [409, 200] to contain exactly (and in same order):   [200, 200] but some elemen |
| `CatalogRulesIT` | `createRacingRenameToTheSameName` | PASS |  |
| `CatalogRulesIT` | `duplicateOptionName` | FAIL |  expected: 409  but was: 500 |
| `CatalogRulesIT` | `leafHasEmptyChildren` | PASS |  |
| `CatalogRulesIT` | `optionNamesTrimmed` | PASS |  |
| `CatalogRulesIT` | `optionOfAnotherProduct` | PASS |  |
| `CatalogRulesIT` | `productBelongsToTheCallersShop` | PASS |  |
| `CatalogRulesIT` | `replacementRacingOtherWrites` | PASS |  |
| `CatalogRulesIT` | `reservedNeverNegative` | PASS |  |
| `CatalogRulesIT` | `shopNameAndDescriptionNormalised` | PASS |  |
| `CatalogRulesIT` | `skuStaysTakenAfterArchive` | PASS |  |
| `CatalogRulesIT` | `skuTrimmed` | PASS |  |
| `CatalogRulesIT` | `variantImageIndependentOfProductImages` | PASS |  |
| `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAGoogleTakeoverLeavesNoPendingEmail` | FAIL | [the start that verified a replaced credential]  Expecting actual:   202 not to be equal to:   202  |
| `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAPasswordChangeIsRefused` | FAIL | [the start that verified a replaced credential]  Expecting actual:   202 not to be equal to:   202  |
| `EmailChangeCredentialRaceIT` | `startVerifiedBeforeAResetLeavesNoPendingEmail` | FAIL | [the start that verified a replaced credential]  Expecting actual:   202 not to be equal to:   202  |
| `EmailChangeCredentialRaceIT` | `wrongPasswordStartRacingAPasswordChange` | FAIL | [failures counted against the new credential]  expected: 0  but was: 1 |
| `EmailChangeCredentialRaceIT` | `wrongPasswordStartRacingAReset` | FAIL | [failures counted against the new credential]  expected: 0  but was: 1 |
| `EmailChangeDirectoryIT` | `refusedChangeLeavesTheDirectoryAlone` | PASS |  |
| `EmailChangeDirectoryIT` | `refusedStartSendsNoMail` | PASS |  |
| `EmailChangeDirectoryIT` | `successfulChangeReachesTheDirectoryAndLaterMail` | PASS |  |
| `EmailChangeFaultIT` | `faultDuringIssuance` | PASS |  |
| `EmailChangeFaultIT` | `faultDuringTheAttemptUpdate` | PASS |  |
| `EmailChangeFaultIT` | `faultDuringTheEmailUpdate` | PASS |  |
| `EmailChangeFaultIT` | `faultRemovingThePendingRow` | PASS |  |
| `EmailChangeFaultIT` | `uniqueViolationAtTheUpdate` | PASS |  |
| `EmailChangeIdempotencyTargetIT` | `concurrentSameKeyProofs` | PASS |  |
| `EmailChangeIdempotencyTargetIT` | `concurrentSameKeyStarts` | ERROR | Condition with Lambda expression in com.trinhthanh.marketplace.idempotencytarget.EmailChangeIdempote |
| `EmailChangeIdempotencyTargetIT` | `sameKeyProof` | FAIL |  expected: "200 {"id":"01a28973-2912-7008-b4d0-f0c723186428","email":"user-8ec4b489-c026-4cfd-977c-f |
| `EmailChangeIdempotencyTargetIT` | `sameKeyStart` | FAIL | [the stored code]  expected: "d172469ce40893ee7b063c2acc76c7751e343092c344c6f4856aa025b553abf9"  but |
| `EmailChangeIdempotencyTargetIT` | `startReplayedAfterANewerStart` | FAIL |  expected: "user-2dce3bed-1db0-4ea2-b2f0-b2b283d7e2ac@example.com"  but was: "user-09f663d2-5283-461 |
| `EmailChangeIdempotencyTargetIT` | `wrongCodeReplay` | FAIL | [attempts counted]  expected: 1  but was: 2 |
| `EmailChangeIdempotencyTargetIT` | `wrongPasswordReplay` | FAIL | [failed attempts counted]  expected: 1  but was: 2 |
| `EmailChangeIssuanceRaceIT` | `failedProofCleanupKeepsANewerIssuance` | FAIL | [rows after the cleanup]  expected: 1  but was: 0 |
| `EmailChangeIssuanceRaceIT` | `staleWrongAttemptDoesNotCountAgainstTheNewIssuance` | FAIL | [attempts on the newer issuance]  expected: 0  but was: 1 |
| `EmailChangeProofRaceIT` | `correctProofRacingAWrongProof` | PASS |  |
| `EmailChangeProofRaceIT` | `startRacingAProof` | PASS |  |
| `EmailChangeRacesIT` | `cleanupRacingANewIssuance` | PASS |  |
| `EmailChangeRacesIT` | `proofRacingAnotherUsersStart` | PASS |  |
| `EmailChangeRacesIT` | `proofRacingCleanup` | PASS |  |
| `EmailChangeRacesIT` | `proofRacingRegistration` | PASS |  |
| `GoogleLinkRaceIT` | `googleAccountIsNotLinkedToAUserWhoNoLongerOwnsTheEmail` | FAIL | [Google accounts linked to the User that moved to F]  expected: 0  but was: 1 |
| `GoogleRacesIT` | `googleRacingEmailChangeProof` | PASS |  |
| `GoogleRacesIT` | `googleRacingEmailVerification` | PASS |  |
| `GoogleRacesIT` | `googleRacingPasswordReset` | PASS |  |
| `GoogleRacesIT` | `googleRacingRefresh` | PASS |  |
| `GoogleRacesIT` | `googleRacingRegistration` | PASS |  |
| `GoogleRacesIT` | `oneSubjectForTwoUsers` | PASS |  |
| `IdentityRulesIT` | `concurrentMakeDefaultOfOne` | PASS |  |
| `IdentityRulesIT` | `concurrentUpdatesAreWholeRowLastWriteWins` | PASS |  |
| `IdentityRulesIT` | `differentUsersAreIsolated` | PASS |  |
| `IdentityRulesIT` | `googleUserGetsNoVerificationMail` | PASS |  |
| `IdentityRulesIT` | `invalidDisplayNames` | PASS |  |
| `IdentityRulesIT` | `malformedUserId` | PASS |  |
| `IdentityRulesIT` | `missingAndMalformedCodes` | PASS |  |
| `IdentityRulesIT` | `multiRoleUserListedOnceWithoutSecrets` | PASS |  |
| `IdentityRulesIT` | `noSecretsInTheProfile` | PASS |  |
| `IdentityRulesIT` | `reassignAndMalformed` | PASS |  |
| `IdentityRulesIT` | `removeAbsentAvatar` | PASS |  |
| `IdentityRulesIT` | `repeatedStartLastCodeWins` | PASS |  |
| `IdentityRulesIT` | `searchTermTrimmed` | FAIL |  Expecting JSONArray:   [] to contain:   ["u-mkc32fee84875e-40940f56-b2a8-4c96-b8ef-78742bbe7112@exa |
| `IdentityRulesIT` | `targetNormalised` | PASS |  |
| `MediaConfirmConsistencyIT` | `laterConfirmCannotReplaceConfirmedContent` | FAIL | [confirmed full size width]  expected: 400  but was: 300 |
| `MediaConfirmConsistencyIT` | `replacedRawUploadGivesOneConsistentSource` | PASS |  |
| `MediaConfirmConsistencyIT` | `stagingObjectDeletedDuringConfirm` | PASS |  |
| `MediaIdempotencyTargetIT` | `replayAfterUrlExpiryIssuesANewUrl` | FAIL |  expected: "01a28973-5ad6-7dbb-ac85-3189c11d2f02"  but was: "01a28973-5b02-7459-8338-d5231543202a" |
| `MediaIdempotencyTargetIT` | `sameKeyConfirm` | PASS |  |
| `MediaIdempotencyTargetIT` | `sameKeySlotRequest` | FAIL |  expected: "201 {"imageId":"01a28973-5a92-7e78-ac50-e62c2c3285d0","uploadUrl":"http://localhost:3304 |
| `MediaRulesIT` | `concurrentConfirmsOfDifferentImages` | PASS |  |
| `MediaRulesIT` | `confirmAfterUrlExpiry` | PASS |  |
| `MediaRulesIT` | `malformedImageId` | PASS |  |
| `MediaRulesIT` | `pendingCapIsPerUser` | PASS |  |
| `MediaRulesIT` | `presignedUrlIsBoundToItsKey` | PASS |  |
| `MediaRulesIT` | `slotRow` | PASS |  |
| `MediaStorageFaultIT` | `cleanupAfterConfirmKeepsTheImage` | PASS |  |
| `MediaStorageFaultIT` | `faultAfterAllOutputsBeforeTheUpdate` | PASS |  |
| `MediaStorageFaultIT` | `faultBeforeTheFirstOutput` | PASS |  |
| `MediaStorageFaultIT` | `faultBetweenOutputs` | PASS |  |
| `MediaStorageFaultIT` | `faultDeletingTheStagingObject` | PASS |  |
| `MediaStorageFaultIT` | `faultDuringTheRowUpdate` | PASS |  |
| `MediaStorageFaultIT` | `retryAfterALostResponse` | PASS |  |
| `MediaStorageFaultIT` | `storageUnavailableDuringConfirm` | PASS |  |
| `OptionIdempotencyTargetIT` | `concurrentSameKeyCreates` | FAIL |  Expecting ArrayList:   [201, 500] to contain only:   [201] but the following element(s) were unexpe |
| `OptionIdempotencyTargetIT` | `replacementReplayedAfterANewerChange` | FAIL |  expected: "200 {"id":"01a28973-49b8-794d-9da0-993c01a919bd","name":"First","values":[{"id":"01a2897 |
| `OptionIdempotencyTargetIT` | `sameKeyCreate` | FAIL |  expected: "201 {"id":"01a28973-47f2-7bd9-a743-329374747b62","name":"Size","values":[{"id":"01a28973 |
| `OptionIdempotencyTargetIT` | `sameKeyReplacement` | FAIL |  expected: "200 {"id":"01a28973-4886-7d56-bf80-da9c908ce09f","name":"Sizes","values":[{"id":"01a2897 |
| `PendingImageCleanupRulesIT` | `concurrentRuns` | PASS |  |
| `PendingImageCleanupRulesIT` | `exactlyAtTheBoundaryIsKept` | PASS |  |
| `PendingImageCleanupRulesIT` | `missingRawObject` | PASS |  |
| `PendingImageCleanupRulesIT` | `repeatedRunChangesNothing` | PASS |  |
| `PendingImageCleanupRulesIT` | `uploadAfterCleanup` | PASS |  |
| `ProductIdempotencyTargetIT` | `concurrentSameKeyCreates` | FAIL |  expected: 1  but was: 2 |
| `ProductIdempotencyTargetIT` | `concurrentSameKeyPublishes` | PASS |  |
| `ProductIdempotencyTargetIT` | `hideReplayedAfterAPublish` | FAIL |  expected: "ACTIVE"  but was: "HIDDEN" |
| `ProductIdempotencyTargetIT` | `publishReplayedAfterAHide` | FAIL |  expected: "HIDDEN"  but was: "ACTIVE" |
| `ProductIdempotencyTargetIT` | `publishReplayedAfterAnArchive` | FAIL |  expected: "200 {"id":"01a28973-5678-7bbb-9581-112dec78aed3","name":"Áo","description":null,"categor |
| `ProductIdempotencyTargetIT` | `replacementReplayedAfterALaterEdit` | FAIL |  expected: "Later"  but was: "First" |
| `ProductIdempotencyTargetIT` | `sameKeyCreate` | FAIL |  expected: "201 {"id":"01a28973-532f-7828-942c-bcdab225ebc1","name":"Áo","description":null,"categor |
| `ProductIdempotencyTargetIT` | `sameKeyPublish` | PASS |  |
| `ProductIdempotencyTargetIT` | `sameKeyReplacement` | PASS |  |
| `ProductPublishRaceIT` | `imageRemovalAfterAPublishCommittedIsRefused` | PASS |  |
| `ProductPublishRaceIT` | `publishAfterTheFinalVariantWasDeletedIsRefused` | PASS |  |
| `ProductPublishRaceIT` | `publishAfterTheLastImageWasRemovedIsRefused` | PASS |  |
| `ProductPublishRaceIT` | `publishRacingShopDeactivationLeavesACoherentState` | PASS |  |
| `ProductPublishRaceIT` | `variantDeleteAfterAPublishCommittedIsRefused` | PASS |  |
| `ProfileAvatarRaceIT` | `assignmentRacingRemoval` | PASS |  |
| `ProfileAvatarRaceIT` | `concurrentRenames` | PASS |  |
| `ProfileAvatarRaceIT` | `failedAvatarAssignmentChangesNothing` | PASS |  |
| `ProfileAvatarRaceIT` | `failedRenameChangesNothing` | PASS |  |
| `ProfileAvatarRaceIT` | `renameRacingAvatar` | PASS |  |
| `ProfileAvatarRaceIT` | `renameRacingEmailChangeProof` | PASS |  |
| `ProfileAvatarRaceIT` | `twoAvatars` | PASS |  |
| `ProfileIdempotencyTargetIT` | `renameReplayedAfterANewerRename` | FAIL |  expected: "Newer Name"  but was: "First Name" |
| `ProfileIdempotencyTargetIT` | `sameKeyRenamePublishesOneEvent` | FAIL | [events recorded for one logical rename]  expected: 1  but was: 0 |
| `RecipientEventOrderingIT` | `mixedNameAndEmailEventsOutOfOrder(Scenario)` | FAIL |  [List check single element] (1 failure) -- failure 1 -- Expecting map:   {"display_name"="Newest Na |
| `RecipientEventOrderingIT` | `olderEmailChangeDeliveredLateKeepsTheNewerEmail(Scenario)` | FAIL |  [List check single element] (1 failure) -- failure 1 -- Expecting map:   {"display_name"="An Nguyen |
| `RecipientEventOrderingIT` | `severalRapidEmailChangesOutOfOrder(Scenario)` | FAIL |  [List check single element] (1 failure) -- failure 1 -- Expecting map:   {"display_name"="An Nguyen |
| `SellerRegistrationRollbackIT` | `faultAfterTheRoleInsert` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `oneRegistrationLeavesOneUsableToken` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `registrationRacingAnAdminGrant` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `registrationRacingLogoutLeavesNoUsableToken` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `registrationRacingPasswordChange` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `registrationRacingPasswordReset` | PASS |  |
| `SellerRegistrationTokenRaceIT` | `registrationRacingRefreshKeepsTheSessionAlive` | FAIL | [a stale token must not trigger a false Reuse revocation (refresh answered 401)]  expected: null  bu |
| `ShopIdempotencyTargetIT` | `deactivationReplayedAfterAReactivation` | FAIL |  expected: "ACTIVE"  but was: "INACTIVE" |
| `ShopIdempotencyTargetIT` | `replacementReplayedAfterANewerOne` | FAIL |  expected: "Newer Name"  but was: "First Name" |
| `ShopIdempotencyTargetIT` | `sameKeyCreation` | FAIL |  expected: "201 {"id":"01a28973-580b-7a5f-9525-7a7d19b0b51c","name":"Keyed Shop","slug":"keyed-shop" |
| `ShopRaceIT` | `concurrentReplacementsAreLastWriteWins` | FAIL |  Expecting actual:   ["200", "409 CONCURRENT_MODIFICATION"] to contain exactly (and in same order):  |
| `ShopRaceIT` | `deactivationRacingReactivation` | PASS |  |
| `ShopRaceIT` | `publishRacingReactivation` | PASS |  |
| `ShopRaceIT` | `updateRacingDeactivation` | FAIL |  Expecting actual:   ["200", "409 CONCURRENT_MODIFICATION"] to contain exactly (and in same order):  |
| `StockReservedRaceIT` | `setAboveTheNewReservedUsesTheCurrentReserved` | PASS |  |
| `StockReservedRaceIT` | `setBelowTheNewReservedIsRefused` | PASS |  |
| `VariantIdempotencyTargetIT` | `concurrentSameKeyStockUpdates` | PASS |  |
| `VariantIdempotencyTargetIT` | `sameKeyCreate` | FAIL |  expected: "201 {"id":"01a28973-4dbb-7434-a9a7-0f92b9ae53fd","optionValueIds":[],"sku":"SKU-K","pric |
| `VariantIdempotencyTargetIT` | `sameKeyDelete` | FAIL |  expected: 204  but was: 404 |
| `VariantIdempotencyTargetIT` | `sameKeyStockUpdate` | PASS |  |
| `VariantIdempotencyTargetIT` | `sameKeyUpdate` | PASS |  |
| `VariantIdempotencyTargetIT` | `stockUpdateReplayedAfterANewerOne` | FAIL |  expected: 9  but was: 5 |
| `VariantIdempotencyTargetIT` | `updateReplayedAfterANewerOne` | FAIL |  expected: "SKU-NEWER"  but was: "SKU-FIRST" |
| `VariantStockConsistencyIT` | `faultAfterStockCreationLeavesNeither` | PASS |  |
| `VariantStockConsistencyIT` | `faultAfterStockDeletionKeepsVariantAndStock` | PASS |  |
| `VariantStockConsistencyIT` | `faultBeforeStockCreationLeavesNeither` | PASS |  |
| `VariantStockConsistencyIT` | `faultDuringStockInsertLeavesNeither` | PASS |  |
| `VariantStockConsistencyIT` | `refusedStockUpdateKeepsTheOldVariantFields` | PASS |  |

Not mine, not changed: the working tree also has `src/test/resources/application-test.yml` modified (five admin emails added by that audit) and `docs/standards/concurrency.md`, `.scratch/idempotency-keys/spec.md` modified by the user.


## N. Idempotency target tests of other features (2026-12-18)

**Status: 36 of 38 `*IdempotencyTargetIT` tests SOLVED**, run with the 14 target classes: Address 6/6, Avatar 2/2, EmailChange 7/7, Option 4/4, Product 9/9, Shop 3/3, Variant 7/7, Media 2/3, Profile 1/2.

How: an `@Idempotent` controller method takes an optional `Idempotency-Key`. `IdempotentExecutionFilter` (platform) runs after authentication, runs the request in one transaction with its key row, and stores the status and body; a retry gets them back and the work does not run. Scope is the caller plus method and path. A 2xx is kept; any other outcome rolls back with its key row. Email change (`@Idempotent(refusals = true)`) also keeps a counted 4xx (not 429), so a retried wrong password or code counts once. The media slot is service-level: `UploadSlotService` stores the slot and, once its URL has expired, re-presigns for the same image. Annotated: product, option, variant, address, shop, profile and avatar writes, the slot request, and both email-change endpoints. OpenAPI shows the header as optional.

Still failing (not fixed):
- `MediaIdempotencyTargetIT.replayAfterUrlExpiryIssuesANewUrl` (MED-83): the S3 SDK signs with the real clock, and the test clock jump does not change the signing second, so a replay within the same wall-clock second gets an identical URL. The service does re-presign; the test depends on wall time. Fix needs the presigner to take the application `Clock`.
- `ProfileIdempotencyTargetIT.sameKeyRenamePublishesOneEvent` (NEV-08): `completion-mode: delete` removes handled events, so the test counts 0 even for one event. Test or config, not idempotency.

Other failures in the same run are race defects of other audits, unrelated to keys: `EmailChangeIssuanceRaceIT` 2, `EmailChangeCredentialRaceIT` 5, `SellerRegistrationTokenRaceIT` 1, `ShopRaceIT` 2 (409 `CONCURRENT_MODIFICATION`), and `EmailChangeCodeMailModuleIT` (parameter resolution error, not run). 363 ran, 12 failed, 1 error. `./mvnw test` and the full `verify` were not run for this change.

Open: a stored slot keeps the presigned URL (a 15-minute credential) in `idempotency_keys.response` for up to 24 hours; the decided policy replays it while live.
