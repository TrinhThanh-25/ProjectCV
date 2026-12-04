# Error log

A permanent record of the errors met while developing this backend, so each one can be re-read in detail later: what happened, why, what risk it carried, how it was fixed, and the code before and after.

## Conventions

- One error per file: `docs/error-log/NNNN-<slug>.md`, numbered from `0001`, never reused.
- Copy [TEMPLATE.md](TEMPLATE.md) and fill every section. Write "n/a" rather than deleting a section.
- Get the date and time from the system clock (`Get-Date -Format "yyyy-MM-dd HH:mm"`), and the commits from `git log` (use the real short SHAs; if the fix is not committed yet, write `uncommitted` and fill the SHA in once it is).
- Capture the evidence (logs, failing test output, queries, responses) before fixing, while it can still be reproduced. Store bulky files in `docs/error-log/evidence/NNNN/`.
- Keep the exact error text and the real before/after code. Never paste secrets, tokens, or personal data.
- Add one row to the index below in the same change.
- Entries are history: do not rewrite an old entry. If the situation changes, append a `## Update <date>` section.

## Index

| No. | Date | Title | Module | Severity | Status |
|---|---|---|---|---|---|
| [0001](0001-session-cleanup-deletes-recently-revoked.md) | 2026-11-30 | Session cleanup job deleted recently revoked Sessions | user | high | resolved |
| [0002](0002-windows-loopback-breaks-integration-tests.md) | 2026-11-30 | Windows loopback failure breaks the full integration test run | platform | medium | open |
| [0003](0003-jwtkeyring-javadoc-missing-summary-breaks-build.md) | 2026-11-30 | JwtKeyRing Javadoc without a summary line fails the clean build | platform | medium | resolved |
| [0004](0004-lockout-counts-failures-during-the-lock.md) | 2026-11-30 | Login lockout counted failures that arrived during the lock | user | medium | resolved |
| [0005](0005-registry-it-expects-completed-publications-kept.md) | 2026-11-30 | Event registry test still expected completed publications to be kept | platform | medium | resolved |
| [0006](0006-linux-build-needs-jdk-25.md) | 2026-11-30 | Build fails on the Linux machine: JDK 21 cannot compile release 25 | platform | medium | workaround |
| [0007](0007-ci-dependency-review-forbidden.md) | 2026-12-01 | CI dependency review fails with 403: the repository's Dependency graph is off | ci | medium | resolved |
| [0008](0008-nullaway-rejects-nullable-results-in-new-tests.md) | 2026-11-30 | NullAway rejects nullable Spring results in two new tests | user, platform | low | resolved |
| [0009](0009-refresh-token-omitted-from-browser-body.md) | 2026-11-30 | `refreshToken` was left out of a browser's token response, against api.md | user | low | resolved |
| [0010](0010-scheduler-lock-config-in-repository-package.md) | 2026-11-30 | Scheduler lock `@Configuration` placed in `internal.repository` | platform | low | resolved |
| [0011](0011-mixed-commit-and-branch-history.md) | 2026-11-30 | Branch history mixed features: a docs commit changed runtime config, and the branch name broke git.md | repository | medium | resolved |
| [0012](0012-two-migrations-with-one-version.md) | 2026-12-01 | Two sessions created a Flyway migration with the same version | user | low | resolved |
| [0013](0013-mail-health-indicator-marks-app-down.md) | 2026-12-01 | Adding the mail starter made `/actuator/health` answer 503 | notification | medium | resolved |
| [0014](0014-new-verification-code-violates-one-row-per-user.md) | 2026-12-01 | Asking for a new Verification code failed with a duplicate key (500) | user | medium | resolved |
| [0015](0015-notification-service-depends-on-config.md) | 2026-12-01 | A notification service read `FrontendProperties` from `config` and broke the layer rule | notification | low | resolved |
| [0016](0016-test-contexts-exhaust-postgres-connections.md) | 2026-12-01 | Another cached test context exhausted Postgres connections and failed 78 tests | platform | medium | resolved |
| [0017](0017-bucket-provisioner-condition-ignored-dynamic-properties.md) | 2026-12-01 | The bucket provisioner never ran in tests: its condition ran before the dynamic properties existed | media | low | resolved |
| [0018](0018-media-integration-and-service-depended-on-config.md) | 2026-12-01 | Media's storage adapter and slot service read `MediaProperties` from `config` and broke the layer rule | media | low | resolved |
| [0019](0019-platform-flyway-history-gained-a-baseline-row.md) | 2026-12-01 | The platform Flyway history gained a baseline row once media had a migration | platform | low | resolved |
| [0020](0020-admin-bootstrap-startup-grant-had-no-transaction.md) | 2026-12-01 | The Admin bootstrap failed context start: the listener called its own `@Transactional` method | user | medium | resolved |
| [0021](0021-admin-user-list-crossed-layers.md) | 2026-12-01 | The Admin user list query crossed the repository/service/web layer rules | user | low | resolved |
| [0022](0022-google-link-concurrent-test-flaked-once-in-full-suite.md) | 2026-12-01 | `concurrentLinkingGivesOneLink` returned 409 once in a full run: a same-sub link was treated as a conflict | user | low | resolved |
| [0023](0023-google-sign-in-its-hit-the-per-ip-rate-limit.md) | 2026-12-01 | Google sign-in ITs got 429 once the per-IP limit existed without a test-profile override | user | low | resolved |
| [0024](0024-suspend-checks-not-admin-outside-its-update.md) | 2026-12-01 | Suspend checks "not an Admin" on the loaded User, so a parallel Bootstrap grant can leave a suspended ADMIN | user | medium | resolved |
| [0025](0025-password-reset-suspended-check-outside-its-updates.md) | 2026-12-01 | Password reset checks Suspension on the loaded User; its UPDATEs carry no status guard | user | low | resolved |
| [0026](0026-password-change-suspended-check-outside-its-update.md) | 2026-12-01 | Password change checks Suspension on the loaded User; its UPDATE carries no status guard | user | low | resolved |
| [0027](0027-admin-user-list-query-not-a-repository-fragment.md) | 2026-12-01 | `AdminUserListQuery` is a standalone bean without the `Repository` suffix, not a repository fragment | user | low | resolved |
| [0028](0028-admin-user-list-has-no-query-count-guard.md) | 2026-12-01 | The Admin user list has no N+1 guard that asserts its query count | user | low | resolved |
| [0029](0029-persistence-standard-says-user-disabled.md) | 2026-12-01 | persistence.md still names the user status `DISABLED`; the domain term is `SUSPENDED` | user | low | resolved |
| [0030](0030-user-detail-commit-without-openapi-regeneration.md) | 2026-12-01 | Ticket 04's commit shipped the user detail endpoint without regenerating the OpenAPI spec | user | low | resolved |
| [0031](0031-suspended-reset-request-timing-not-comparable.md) | 2026-12-01 | A Reset request for a suspended User returns early instead of doing comparable work | user | low | open |
| [0032](0032-password-reset-suspended-it-bypasses-http-and-event-capture.md) | 2026-12-01 | PasswordResetSuspendedIT arranges suspension through SQL and never captures the event of story 18 | user | low | resolved |
| [0033](0033-admin-suspension-it-reads-revoked-at-and-skips-lockout.md) | 2026-12-01 | AdminSuspensionIT proves revocation by reading `revoked_at` and never checks that reinstating leaves the lockout alone | user | low | resolved |
| [0034](0034-misplaced-javadoc-on-image-records.md) | 2026-12-01 | Doc comment of markConfirmed sat on the new isConfirmed method | media | low | resolved |
| [0035](0035-confirm-busy-outcome-not-logged.md) | 2026-12-01 | A Confirm turned away as busy logged no outcome | media | low | resolved |
| [0036](0036-cleanup-batch-transaction-on-a-repository-method.md) | 2026-12-01 | The cleanup batch's `@Transactional` sat on a repository method, and the storage-failure path was untested | media | low | resolved |
| [0037](0037-media-images-table-name-is-plural.md) | 2026-12-01 | The media table is named `images`, against the singular-table rule | media | medium | open |
| [0038](0038-cleanup-unit-test-mocks-module-internals.md) | 2026-12-01 | PendingImageCleanupServiceTest mocks media internals with Mockito | media | low | open |
| [0039](0039-image-usability-read-service-not-query-service.md) | 2026-12-01 | ImageUsabilityService is a read use case without the `*QueryService` suffix | media | low | open |
| [0040](0040-cleanup-vs-confirm-race-untested.md) | 2026-12-01 | The cleanup-job-vs-Confirm race and Confirm's `gone` path have no test | media | low | open |
| [0041](0041-cleanup-it-uses-raw-sql-fixtures.md) | 2026-12-01 | PendingImageCleanupIT builds Images with raw SQL instead of test-data builders | media | low | open |
| [0042](0042-architecture-shared-subpackage-list-misses-image.md) | 2026-12-01 | architecture.md's list of `shared` sub-packages omits the new `shared.image` | media | low | open |
| [0043](0043-media-spec-says-depends-only-on-shared.md) | 2026-12-01 | The media spec still says `media` depends only on `shared` after ADR-0033 | media | low | open |
| [0044](0044-concurrent-confirm-500-when-raw-object-deleted.md) | 2026-12-01 | A Confirm returns 500 when the raw upload is deleted between its size check and its read | media | medium | resolved |
| [0045](0045-pixel-bounds-not-tested-at-each-edge.md) | 2026-12-01 | The 50 MP limit and the accepted edge bounds have no test | media | low | open |
| [0046](0046-confirm-endpoint-has-no-401-test.md) | 2026-12-01 | The Confirm endpoint has no unauthenticated (401) test | media | low | open |
| [0047](0047-vips-processor-missing-srgb-and-first-frame-tests.md) | 2026-12-01 | VipsImageProcessorTest has no sRGB or animated-WebP first-frame test | media | low | open |
| [0048](0048-media-tickets-04-to-08-not-closed.md) | 2026-12-01 | Media tickets 04-08 still say `ready-for-agent` with unchecked boxes | media | low | open |
| [0049](0049-spotbugs-crlf-on-new-confirm-helper.md) | 2026-12-04 | SpotBugs failed the build on the log lines of the new Confirm helper `rawUploadMissing` | media | low | resolved |
| [0050](0050-shared-checkout-test-compile-broken-by-other-session.md) | 2026-12-04 | Test compilation broken in the shared checkout by another session's unfinished `SuspensionRaceIT` | user / workflow | low | workaround |
| [0051](0051-google-takeover-races-password-login-and-change.md) | 2026-12-01 | The unverified Google takeover can be raced by the first registrant's password login or change | user | high | resolved |
| [0052](0052-google-linking-fix-without-a-failing-test.md) | 2026-12-01 | The parallel-linking fix `7166071` shipped without a test that failed first | user | low | open |
| [0053](0053-google-rate-limit-missing-from-security-standard.md) | 2026-12-01 | security.md and ADR-0028 do not describe Google sign-in's per-IP-only rate limit | user | low | open |
| [0054](0054-google-story-9-deferral-not-recorded.md) | 2026-12-01 | Story 9 of Google sign-in has no test, and its deferral is not recorded | user | low | open |
| [0055](0055-google-key-outage-503-mapping-unconfirmed.md) | 2026-12-01 | The 503 for a Google key outage may cover too much and too little (unconfirmed) | user | low | open |
| [0056](0056-s3-image-storage-missing-optional-import.md) | 2026-12-04 | `S3ImageStorage` failed to compile after `read` began returning `Optional` | media | low | resolved |
| [0060](0060-fifth-wrong-verification-attempt-answered-invalid.md) | 2026-12-01 | The 5th wrong Verification code answered INVALID although no attempt remained | user | medium | resolved |
| [0061](0061-register-send-skipped-per-ip-limit.md) | 2026-12-01 | The Verification code sent at register did not count toward the per-IP send limit | user | low | resolved |
| [0062](0062-smtp-failure-cause-chain-logged-the-address.md) | 2026-12-01 | A failed SMTP send logged the recipient's address through the exception's cause | notification | medium | resolved |
| [0063](0063-no-log-capture-test-for-codes-and-tokens.md) | 2026-12-01 | No log-capture test proved that codes and tokens stay out of the logs | user | low | resolved |
| [0064](0064-code-and-token-cleanup-transaction-on-repositories.md) | 2026-12-01 | The code and token cleanup batches had @Transactional on repository methods | user | low | resolved |
| [0065](0065-verification-request-called-own-transactional-method.md) | 2026-12-01 | VerificationCodeService.request called its own @Transactional issue method | user | low | resolved |
| [0066](0066-reset-token-primary-key-was-uuid-v4.md) | 2026-12-01 | The Reset link row got a UUIDv4 primary key | user | low | resolved |
| [0067](0067-reset-email-listener-had-no-duplicate-delivery-test.md) | 2026-12-01 | The Reset link email listener had no test that delivers one event twice | notification | low | resolved |
| [0068](0068-publication-deletion-untested-for-user-events.md) | 2026-12-01 | Deleting a handled publication was untested for the verification and reset events | user | low | resolved |
| [0069](0069-recipient-primary-key-is-user-id.md) | 2026-12-01 | notification.recipient uses user_id as its primary key and has no id column | notification | low | open |
| [0070](0070-code-token-recipient-entities-lack-root-or-child-shape.md) | 2026-12-01 | Verification code, Reset link and Recipient have their own repositories but no aggregate-root columns | user, notification | low | open |
| [0071](0071-unknown-email-reset-request-timing-not-comparable.md) | 2026-12-01 | A Reset request for an unknown email returns early instead of doing comparable work | user | low | open |
| [0072](0072-movable-clock-commit-scoped-to-platform.md) | 2026-12-01 | The movable test clock commit used the platform scope for test-support code | repository | low | open |
| [0073](0073-make-default-is-put-not-post-action.md) | 2026-12-01 | Make-default was `PUT …/{id}/default`, not a `POST` action | user | medium | resolved |
| [0074](0074-address-openapi-statuses-not-regenerated.md) | 2026-12-01 | The committed OpenAPI spec showed 200 for address create and delete, and lagged the controller | user | medium | resolved |
| [0075](0075-address-edit-body-publishes-isdefault.md) | 2026-12-01 | The address edit body published an `isDefault` field the spec forbids | user | low | resolved |
| [0076](0076-one-default-violation-mapped-in-platform.md) | 2026-12-01 | `platform` mapped the address one-default index violation to `CONCURRENT_MODIFICATION` by matching its name | user | medium | resolved |
| [0077](0077-address-mapping-written-by-hand.md) | 2026-12-01 | Address entity-to-DTO mapping was written by hand instead of with MapStruct | user | low | resolved |
| [0078](0078-addresses-table-name-against-convention.md) | 2026-12-01 | `identity.addresses` was plural while persistence.md required singular table names | user | low | resolved |
| [0079](0079-address-cap-race-test-below-threshold.md) | 2026-12-01 | The address cap's concurrency test sent only 2 parallel creates | user | low | resolved |
| [0080](0080-address-hard-delete-not-checked-in-db.md) | 2026-12-01 | No test checked that a deleted Address's row is gone | user | low | resolved |
| [0081](0081-address-create-and-make-default-no-401-test.md) | 2026-12-01 | Address create and make-default had no unauthenticated (401) test | user | low | resolved |
| [0082](0082-plural-rename-missed-dynamic-sql.md) | 2026-12-04 | The plural table rename missed two table names built at run time | user | low | resolved |
