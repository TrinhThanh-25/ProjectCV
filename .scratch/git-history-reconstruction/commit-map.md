# Commit map: original to reconstructed

Every commit of `08db8f2..3179a57` (138) is listed once. "reconstructed" means the commit contributed hunks or files to the reconstructed commit(s) named in the last column (its short SHA is also in that commit's `Reconstructed-from:` footer). "folded" means its change was absorbed into a commit whose footer does not list it by SHA. "dropped merge" means a merge commit whose resolution is part of the final content. "not committed" is the standards-review material the user chose not to commit.

The old SHAs inside the error-log entries (for example "fixed in `ea36b1d`") are unchanged, by decision D2: this table resolves them, and so do the backup tag `backup/feat-accounts-and-auth-20261205` and the bundle.

Totals: dropped merge 6, folded 32, not committed 3, reconstructed 97 (sum 138).

| Original | Date | Subject | Disposition | Reconstructed commit(s) |
|---|---|---|---|---|
| `3179a57` | 2026-12-05 | docs: record the resolution status of the tests, build and CI review | not committed | its only content is `.scratch/standards-review/**`, which the user decided not to commit (kept untracked on disk and in the backup) |
| `81f3745` | 2026-12-05 | Merge the tests, build and CI review fixes | dropped merge |  |
| `17eea47` | 2026-12-05 | docs(platform): log errors from the tests, build and CI review | reconstructed | `9be881f` docs(user): log the historical addresses errors, `33263e8` docs(media): log the historical media-upload errors, `4a8bfd7` docs(user): log the historical google-sign-in errors, `3e7962e` docs(user): log the historical admin-user-management errors, `8d85b05` docs(user): log the historical email-verification and reset errors, `30dc340` docs(user): log the historical accounts-and-auth errors, `391cf9b` docs: log the historical foundation and repository errors |
| `9e1b76d` | 2026-12-05 | test: give every test given, when and then sections and one behaviour | reconstructed | `39373a1` test(platform): add the shared integration-test support |
| `06a22e5` | 2026-12-05 | test(media): replace the mocked cleanup test, move MediaApiIT and fix test clocks | reconstructed | `88b6f70` feat(media): discard unconfirmed Images after 24 hours, `247801f` feat(media): add MediaApi.requireUsable, `39373a1` test(platform): add the shared integration-test support |
| `bd5537a` | 2026-12-05 | test(user): guard the Address, Session and Admin detail reads against N+1 | reconstructed | `7bef34b` feat(user): show one User's detail to an Admin, `ea47d55` feat(user): sign out and list Sessions, `39373a1` test(platform): add the shared integration-test support |
| `1a4c413` | 2026-12-05 | test(user): run the race tests on the shared start barrier | reconstructed | `39373a1` test(platform): add the shared integration-test support |
| `4bc2f1e` | 2026-12-05 | test(platform): truncate every table before each integration test | reconstructed | `39373a1` test(platform): add the shared integration-test support |
| `fa750bc` | 2026-12-05 | ci(build): fix the drift check, nightly PIT targets and the coverage and OpenAPI standard tags | reconstructed | `ef38d1a` build: adopt the quality-gate stack, `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones, `d913273` docs: adopt the engineering standards |
| `c050dc7` | 2026-12-05 | Merge the user-module review fixes | dropped merge |  |
| `86d53f4` | 2026-12-05 | Merge PR #8: fix the platform, media and notification review findings | dropped merge |  |
| `fc97f54` | 2026-12-05 | chore: apply the Phase 4 code changes from the standards review | reconstructed | `8bc617a` feat(user): sign in with a Google ID token, `cfd6cd8` feat(platform): add the authentication plumbing, `ef38d1a` build: adopt the quality-gate stack |
| `113b22f` | 2026-12-05 | docs(platform): move the traceId rule to Planned and document the issuer and the Google limit | reconstructed | `d913273` docs: adopt the engineering standards |
| `50b5ac9` | 2026-12-05 | refactor(notification): depend on the user events named interface only | reconstructed | `b4b6f7b` feat(notification): keep a Recipient directory of registered Users |
| `63ddfdd` | 2026-12-05 | fix(platform): require the access-token issuer under prod and check it in every profile | reconstructed | `cfd6cd8` feat(platform): add the authentication plumbing |
| `d7a7185` | 2026-12-05 | fix(media): create an upload slot without a Location header and record who confirmed | reconstructed | `e176919` feat(media): request an upload slot and PUT to it |
| `fb860ef` | 2026-12-05 | docs(specs): fix the specs and tickets review findings | reconstructed | `cc9a345` docs(user): initialize the profile-and-avatar specification and tickets, `9106d7a` feat(user): reset a password with a Reset link, `498bd12` docs(user): initialize the email-verification-and-reset specification and tickets, `1d36d98` docs(user): initialize the accounts-and-auth specification and tickets, `f6c5821` docs: initialize the engineering-foundation plan and tickets |
| `30a7261` | 2026-12-05 | docs(user): record the resolution status of the user-module review | not committed | its only content is `.scratch/standards-review/**`, which the user decided not to commit (kept untracked on disk and in the backup) |
| `33b85cf` | 2026-12-05 | refactor(user): split the service package by feature | reconstructed | `bf75ced` feat(user): register a User |
| `8b6634e` | 2026-12-05 | refactor(user): map responses with from factories, rename the lookup service and document the 202 and credential-row rules | reconstructed | `a415847` feat(user): choose the Default address, `c5eeae4` feat(user): save and list a User's Addresses, `498bd12` docs(user): initialize the email-verification-and-reset specification and tickets, `bf75ced` feat(user): register a User, `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones |
| `7f8fb33` | 2026-12-05 | fix(user): create an Address without a Location header | reconstructed | `488d424` feat(user): cap a User at 10 Addresses, `8e80387` feat(user): read, edit and delete an Address, `c5eeae4` feat(user): save and list a User's Addresses |
| `6b07a57` | 2026-12-05 | fix(user): guard sign-in and Reset link issue against a concurrent Suspension | reconstructed | `8bc617a` feat(user): sign in with a Google ID token, `ea414ae` feat(user): refuse Password reset for a suspended User, `a80fb7b` feat(user): suspend and reinstate a User |
| `d01d4da` | 2026-12-05 | fix(user): suppress the RestTemplate removal warning so the build compiles | reconstructed | `8bc617a` feat(user): sign in with a Google ID token |
| `c923275` | 2026-12-05 | chore: snapshot the uncommitted Phase 4 working tree as the review baseline | reconstructed | `39373a1` test(platform): add the shared integration-test support, `80dfa86` build: generate the error-log index, `ef38d1a` build: adopt the quality-gate stack |
| `fe7c987` | 2026-12-05 | docs: record the standards review answers and its Phase 4 code list | not committed | its only content is `.scratch/standards-review/**`, which the user decided not to commit (kept untracked on disk and in the backup) |
| `5475949` | 2026-12-05 | docs: regenerate CLAUDE.md and the PR checklist from the standards review | reconstructed | `d913273` docs: adopt the engineering standards |
| `8639c43` | 2026-12-05 | docs: require the marketplace property prefix and plan SES and the demo profile | folded | `d913273` docs: adopt the engineering standards |
| `fc47447` | 2026-12-05 | docs: name branches by commit type and allow feature integration branches | folded | `d913273` docs: adopt the engineering standards |
| `251a6f0` | 2026-12-05 | docs: add the Lombok allow list, Optional, Javadoc and log rules | folded | `d913273` docs: adopt the engineering standards |
| `cb547fa` | 2026-12-05 | docs: freeze a spec once its last ticket closes | folded | `d913273` docs: adopt the engineering standards |
| `de67a7c` | 2026-12-05 | docs: describe full-context ITs and require AssertJ and Awaitility | folded | `d913273` docs: adopt the engineering standards |
| `4d18e27` | 2026-12-05 | docs: enforce optimistic-lock 409s and narrow SKIP LOCKED | folded | `d913273` docs: adopt the engineering standards |
| `d768bd0` | 2026-12-05 | docs: ban slow CPU work in transactions and document email listeners | folded | `d913273` docs: adopt the engineering standards |
| `90721fa` | 2026-12-05 | docs: add the password policy and move operator SQL to a runbook | reconstructed | `c05572b` feat(user): grant ADMIN to verified Users on the configured list |
| `40a3855` | 2026-12-05 | docs: freeze migrations on shared branches and plan expand/contract | folded | `d913273` docs: adopt the engineering standards |
| `21b09e3` | 2026-12-05 | docs: add status-code, PUT and auth-prefix rules to api.md | folded | `d913273` docs: adopt the engineering standards |
| `6c567ed` | 2026-12-05 | docs: name writers, views and properties and freeze merged event records | folded | `d913273` docs: adopt the engineering standards |
| `4b1082b` | 2026-12-05 | docs: define shop suspension, order confirmation, vouchers and order item | folded | `d913273` docs: adopt the engineering standards |
| `cbd0065` | 2026-12-05 | docs: resolve OD-08, OD-09 and OD-10 | folded | `d913273` docs: adopt the engineering standards |
| `61f26fe` | 2026-12-05 | docs: require all three ADR criteria and log only verified review findings | reconstructed | `fa60c13` docs: add the ticket-review skill |
| `4588958` | 2026-12-04 | docs: log the seven defects from the foundation standards review | reconstructed | `391cf9b` docs: log the historical foundation and repository errors |
| `73b31cb` | 2026-12-04 | docs: fix the defects the standards review found | folded | `d913273` docs: adopt the engineering standards |
| `b2babdd` | 2026-12-04 | docs: keep the JSON body limit in security.md only | folded | `d913273` docs: adopt the engineering standards |
| `e283a5e` | 2026-12-04 | docs: switch the error log to timestamped names and a short review template | reconstructed | `80dfa86` build: generate the error-log index |
| `af444d9` | 2026-12-04 | docs: correct CLAUDE.md's tag line and consolidate Done means | folded | `d913273` docs: adopt the engineering standards |
| `8b1697b` | 2026-12-04 | docs: give open decisions stable OD IDs and move business rules to specs | folded | `d913273` docs: adopt the engineering standards |
| `fd9281e` | 2026-12-04 | docs: require a requirements-to-tests table and guarded writes in tickets | folded | `d913273` docs: adopt the engineering standards |
| `1eb471c` | 2026-12-04 | docs: add worktrees and ADR numbering at merge to git.md | folded | `d913273` docs: adopt the engineering standards |
| `f067dbf` | 2026-12-04 | docs: describe the actual CI state in delivery.md | folded | `d913273` docs: adopt the engineering standards |
| `231a409` | 2026-12-04 | docs: drop the code count and the IllegalArgumentException backstop from api.md | folded | `d913273` docs: adopt the engineering standards |
| `6dc866b` | 2026-12-04 | docs: retag security.md and add PII and outbound-timeout rules | folded | `d913273` docs: adopt the engineering standards |
| `e7a9483` | 2026-12-04 | docs: define merged, audit columns and heavy reads in persistence.md | folded | `d913273` docs: adopt the engineering standards |
| `9c65be4` | 2026-12-04 | docs: move unbuilt concurrency rules under Planned | folded | `d913273` docs: adopt the engineering standards |
| `f4575c2` | 2026-12-04 | docs: drop MapStruct and SonarQube from code-quality.md | folded | `d913273` docs: adopt the engineering standards |
| `08e9c63` | 2026-12-04 | docs: define contended write paths and the race test in testing.md | folded | `d913273` docs: adopt the engineering standards |
| `59e511a` | 2026-12-04 | docs: document the orchestrator/writer pattern in transactions.md | folded | `d913273` docs: adopt the engineering standards |
| `744339f` | 2026-12-04 | docs: align architecture.md with the foundation decisions | reconstructed | `d913273` docs: adopt the engineering standards |
| `856517b` | 2026-12-04 | docs: amend ADRs 0005, 0006, 0009, 0019, 0020, 0022 and mark amended-by links | reconstructed | `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones |
| `27de0a8` | 2026-12-04 | docs: add ADRs for module edges, the quality-gate stack and DTO mapping | reconstructed | `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones |
| `04ea7bf` | 2026-12-04 | docs: add ADR-0036 documentation governance | reconstructed | `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones |
| `e4af8c0` | 2026-12-04 | docs: record phase 1 findings and phase 2 decisions | reconstructed | `f6c5821` docs: initialize the engineering-foundation plan and tickets |
| `4f31ce5` | 2026-12-04 | Merge branch 'feat/accounts-and-auth' into fix/email-verification-review | dropped merge |  |
| `630b8a4` | 2026-12-04 | Merge feat/accounts-and-auth into fix/addresses-review | dropped merge |  |
| `dbc71d7` | 2026-12-04 | Merge branch 'feat/accounts-and-auth' into fix/email-verification-review | dropped merge |  |
| `89ec9a1` | 2026-12-04 | docs(user): log errors 0073-0082 from the addresses review | folded | `9be881f` docs(user): log the historical addresses errors |
| `7003373` | 2026-12-04 | fix(user): bring the addresses feature in line with its review | reconstructed | `8e97531` feat(user): look up an Address for checkout, `a415847` feat(user): choose the Default address |
| `50ce3aa` | 2026-12-04 | refactor: name tables in the plural (ADR-0034) | reconstructed | `a415847` feat(user): choose the Default address, `c5eeae4` feat(user): save and list a User's Addresses, `1cd2908` feat(user): send a Verification code at register and verify it, `bf75ced` feat(user): register a User, `cb11b8b` docs: add the cross-cutting ADRs and amend the accepted ones |
| `2d76615` | 2026-12-04 | fix(user): answer EXPIRED on the 5th wrong code and count the register send per IP | reconstructed | `b1ca6cc` feat(user): clean up expired Verification codes and Reset links daily, `9106d7a` feat(user): reset a password with a Reset link, `7d71689` feat(user): ask for a new Verification code within the send limits, `1cd2908` feat(user): send a Verification code at register and verify it |
| `40c5a99` | 2026-12-04 | fix(notification): keep addresses out of failed-send logs | reconstructed | `b4b6f7b` feat(notification): keep a Recipient directory of registered Users, `1cd2908` feat(user): send a Verification code at register and verify it |
| `4a1e42c` | 2026-12-04 | fix(user): guard suspension races and close admin review findings | reconstructed | `91fc83a` feat(user): list and search Users for an Admin, `a80fb7b` feat(user): suspend and reinstate a User, `3297ac8` docs(user): initialize the admin-user-management specification and tickets |
| `10c276a` | 2026-12-04 | docs(user): log errors 0052-0055 | folded | `4a8bfd7` docs(user): log the historical google-sign-in errors |
| `fc89c35` | 2026-12-04 | fix(user): lock the User so the Google takeover cannot be raced | reconstructed | `5e316aa` feat(user): link a Google sign-in to the User with the same email |
| `2a5e467` | 2026-12-04 | fix(media): a Confirm whose raw upload vanished while it waited answers 200 or 404 | reconstructed | `135c384` feat(media): repeat and concurrent Confirm, and the processing cap |
| `f5f5244` | 2026-12-01 | docs: make code reviews log errors and add the ticket-review skill | reconstructed | `fa60c13` docs: add the ticket-review skill, `d913273` docs: adopt the engineering standards |
| `db0dfa8` | 2026-12-01 | docs(media): log errors 0037-0048 | folded | `33263e8` docs(media): log the historical media-upload errors |
| `c3fd6e5` | 2026-12-01 | docs(user): log errors 0024-0033 | folded | `3e7962e` docs(user): log the historical admin-user-management errors |
| `9ccc2bb` | 2026-12-01 | docs(user): add the profile-and-avatar spec and tickets | reconstructed | `cc9a345` docs(user): initialize the profile-and-avatar specification and tickets |
| `3bb875e` | 2026-12-01 | feat(media): rate-limit upload slots and cap PENDING Images | reconstructed | `21e5477` feat(media): rate-limit upload slots and cap PENDING Images |
| `7a8570f` | 2026-12-01 | feat(media): discard unconfirmed Images after 24 hours | reconstructed | `88b6f70` feat(media): discard unconfirmed Images after 24 hours |
| `079bb09` | 2026-12-01 | feat(media): repeat and concurrent Confirm, and the processing cap | reconstructed | `135c384` feat(media): repeat and concurrent Confirm, and the processing cap |
| `a1d4a26` | 2026-12-01 | feat(media): add MediaApi.requireUsable | reconstructed | `247801f` feat(media): add MediaApi.requireUsable |
| `3e7753f` | 2026-12-01 | test(media): cover Confirm failures and another User's Image | reconstructed | `b649c9f` test(media): cover Confirm failures and another User's Image |
| `65c8954` | 2026-12-01 | feat(user): refuse Password reset for a suspended User | reconstructed | `ea414ae` feat(user): refuse Password reset for a suspended User |
| `3d88148` | 2026-12-01 | docs(user): log error 0023 | folded | `4a8bfd7` docs(user): log the historical google-sign-in errors |
| `7166071` | 2026-12-01 | fix(user): a parallel sign-in of the same Google account is not a conflict | reconstructed | `5e316aa` feat(user): link a Google sign-in to the User with the same email |
| `a8ab301` | 2026-12-01 | feat(user): rate-limit Google sign-in per IP | reconstructed | `173eb1e` feat(user): rate-limit Google sign-in and answer a key outage |
| `802c073` | 2026-12-01 | feat(user): show one User's detail to an Admin | reconstructed | `7bef34b` feat(user): show one User's detail to an Admin |
| `2f9a2b3` | 2026-12-01 | feat(media): confirm an Image and serve its public URLs | reconstructed | `ba4cecc` feat(media): confirm an Image and serve its public URLs |
| `a6fecea` | 2026-12-01 | feat(user): look up an address for checkout | reconstructed | `8e97531` feat(user): look up an Address for checkout, `a415847` feat(user): choose the Default address |
| `c5dd206` | 2026-12-01 | feat(user): choose the default address | reconstructed | `a415847` feat(user): choose the Default address |
| `e15ecee` | 2026-12-01 | feat(user): list and search Users for an Admin | reconstructed | `91fc83a` feat(user): list and search Users for an Admin |
| `6865be9` | 2026-12-01 | test(user): cover Google-only Users changing and resetting a password | reconstructed | `5fdfec0` test(user): cover Google-only Users changing and resetting a password |
| `a1d5f5e` | 2026-12-01 | feat(user): link a Google sign-in to the User with the same email | reconstructed | `5e316aa` feat(user): link a Google sign-in to the User with the same email |
| `36cf272` | 2026-12-01 | feat(user): sign in with a Google ID token | reconstructed | `8bc617a` feat(user): sign in with a Google ID token |
| `333f3d5` | 2026-12-01 | fix(media): a sizeBytes beyond the int range is VALIDATION_FAILED | reconstructed | `e176919` feat(media): request an upload slot and PUT to it |
| `5bfa8b7` | 2026-12-01 | feat(user): grant ADMIN to verified Users on the configured list | reconstructed | `c05572b` feat(user): grant ADMIN to verified Users on the configured list |
| `348ea77` | 2026-12-01 | feat(media): request an upload slot and PUT to it | reconstructed | `e176919` feat(media): request an upload slot and PUT to it |
| `e27a986` | 2026-12-01 | feat(user): cap a User at 10 addresses | reconstructed | `488d424` feat(user): cap a User at 10 Addresses |
| `c9785df` | 2026-12-01 | feat(user): clean up expired Verification codes and Reset tokens daily | reconstructed | `b1ca6cc` feat(user): clean up expired Verification codes and Reset links daily |
| `8dec544` | 2026-12-01 | feat(notification): keep a Recipient directory of registered Users | reconstructed | `b4b6f7b` feat(notification): keep a Recipient directory of registered Users |
| `9f0709d` | 2026-12-01 | feat(media): process images with libvips through vips-ffm | reconstructed | `846dbe3` feat(media): process images with libvips through vips-ffm |
| `f2e1bfc` | 2026-12-01 | feat(user): reset a password with a Reset link | reconstructed | `9106d7a` feat(user): reset a password with a Reset link |
| `d6ae9e1` | 2026-12-01 | docs(media): add the media upload spec, ADR-0030 and tickets | reconstructed | `ce9e655` docs(media): initialize the media-upload specification and tickets |
| `046f6e1` | 2026-12-01 | fix(user): document 202 and 204 in OpenAPI, test a never-sent code | reconstructed | `7d71689` feat(user): ask for a new Verification code within the send limits |
| `302698f` | 2026-12-01 | feat(user): ask for a new Verification code, with send limits | reconstructed | `7d71689` feat(user): ask for a new Verification code within the send limits |
| `e047bcb` | 2026-12-01 | feat(user): send a Verification code at register and verify it | reconstructed | `1cd2908` feat(user): send a Verification code at register and verify it |
| `fbc8b86` | 2026-12-01 | feat(user): read, edit and delete an address | reconstructed | `8e80387` feat(user): read, edit and delete an Address |
| `149c0be` | 2026-12-01 | feat(user): suspend and reinstate a User | reconstructed | `a80fb7b` feat(user): suspend and reinstate a User |
| `d286d1e` | 2026-12-01 | test(platform): add a movable test clock and Awaitility | reconstructed | `39373a1` test(platform): add the shared integration-test support |
| `9ff2c5e` | 2026-12-01 | feat(user): save and list addresses | reconstructed | `c5eeae4` feat(user): save and list a User's Addresses |
| `1091f81` | 2026-12-01 | docs: resolve error 0007 | reconstructed | `391cf9b` docs: log the historical foundation and repository errors |
| `d90683f` | 2026-12-01 | docs: log errors 0006 to 0011 | reconstructed | `9be881f` docs(user): log the historical addresses errors, `33263e8` docs(media): log the historical media-upload errors, `4a8bfd7` docs(user): log the historical google-sign-in errors, `3e7962e` docs(user): log the historical admin-user-management errors, `8d85b05` docs(user): log the historical email-verification and reset errors, `30dc340` docs(user): log the historical accounts-and-auth errors, `391cf9b` docs: log the historical foundation and repository errors, `80dfa86` build: generate the error-log index |
| `4a5b912` | 2026-11-30 | docs(user): add the admin user management spec and tickets | reconstructed | `3297ac8` docs(user): initialize the admin-user-management specification and tickets |
| `f463732` | 2026-11-30 | docs(user): add the Google sign-in spec and tickets | reconstructed | `9d06176` docs(user): initialize the google-sign-in specification and tickets |
| `62aedbd` | 2026-11-30 | fix(platform): expect completed event publications to be deleted | reconstructed | `946461f` feat(platform): delete completed event publications |
| `816e506` | 2026-11-30 | feat(platform): delete completed event publications | reconstructed | `946461f` feat(platform): delete completed event publications |
| `f2b5fc3` | 2026-11-30 | docs(user): add the email verification and reset spec and tickets | reconstructed | `498bd12` docs(user): initialize the email-verification-and-reset specification and tickets |
| `b34743c` | 2026-11-30 | docs(user): add the addresses spec and tickets | reconstructed | `6c2bc14` docs(user): initialize the addresses specification and tickets |
| `143460b` | 2026-11-30 | docs(user): point error log entries at the rewritten commits | reconstructed | `9be881f` docs(user): log the historical addresses errors, `33263e8` docs(media): log the historical media-upload errors, `4a8bfd7` docs(user): log the historical google-sign-in errors, `3e7962e` docs(user): log the historical admin-user-management errors, `8d85b05` docs(user): log the historical email-verification and reset errors, `30dc340` docs(user): log the historical accounts-and-auth errors |
| `8e30aed` | 2026-11-30 | refactor(user): tidy the auth services after review | folded | the accounts-and-auth feature commits (the tidy-up is part of the final code of `AuthService`, `AccountService`, `AuthRateLimit`, `LoginAttemptService`, `PasswordService`, `SessionService` and `AuthController`, so it was not a separate commit) |
| `a8c17ee` | 2026-11-30 | refactor(platform): build RATE_LIMITED from its code alone | reconstructed | `349747e` feat(user): rate-limit the auth endpoints |
| `e9aabf1` | 2026-11-30 | refactor(shared): let DomainException default its detail to the code's description | reconstructed | `cfd6cd8` feat(platform): add the authentication plumbing |
| `67d72ae` | 2026-11-30 | refactor(platform): move the scheduler lock configuration to config | reconstructed | `cfd6cd8` feat(platform): add the authentication plumbing |
| `f82d298` | 2026-11-30 | fix(user): serialise a browser's refreshToken as null | reconstructed | `cf0dde1` feat(user): sign in with email and password |
| `87729a2` | 2026-11-30 | docs(standards): require conditional updates to carry their guard | reconstructed | `d913273` docs: adopt the engineering standards |
| `e6e6833` | 2026-11-30 | fix(user): stop counting failed logins while the account is locked | reconstructed | `9ab2b42` feat(user): lock an account after repeated failed logins |
| `f919b52` | 2026-11-30 | docs(standards): add spec structure and test integrity rules | reconstructed | `d913273` docs: adopt the engineering standards |
| `53f3e89` | 2026-11-30 | docs(platform): update error 0002 after reboot | reconstructed | `391cf9b` docs: log the historical foundation and repository errors |
| `efc8057` | 2026-11-30 | docs(platform): update error 0002 with loopback diagnosis | reconstructed | `391cf9b` docs: log the historical foundation and repository errors |
| `ca51b72` | 2026-11-30 | docs: add the error log rule to CLAUDE.md | reconstructed | `d913273` docs: adopt the engineering standards |
| `5f497c7` | 2026-11-30 | fix(platform): add summary line to JwtKeyRing Javadoc | reconstructed | `cfd6cd8` feat(platform): add the authentication plumbing |
| `8fa2878` | 2026-11-30 | test(user): cover login session fields and identical 401 bodies | reconstructed | `cf0dde1` feat(user): sign in with email and password |
| `ea36b1d` | 2026-11-30 | fix(user): keep recently revoked Sessions past expiry in cleanup | reconstructed | `f6c340f` feat(user): clean up expired Sessions daily |
| `e78f257` | 2026-11-30 | test(user): point SessionsIT at issue 05 after renumbering | reconstructed | `ea47d55` feat(user): sign out and list Sessions |
| `f5dbb14` | 2026-11-30 | test(user): cover register limits, race, and signed-in caller | reconstructed | `bf75ced` feat(user): register a User |
| `1de4089` | 2026-11-30 | test(platform): cover the remaining auth plumbing test criteria | reconstructed | `cfd6cd8` feat(platform): add the authentication plumbing |
| `75a68e9` | 2026-11-30 | docs(user): renumber the accounts-and-auth tickets and update the spec | reconstructed | `1d36d98` docs(user): initialize the accounts-and-auth specification and tickets |
| `b5322e5` | 2026-11-30 | feat(user): add accounts and auth | reconstructed | `f6c340f` feat(user): clean up expired Sessions daily, `349747e` feat(user): rate-limit the auth endpoints, `85bf9d8` feat(user): change a password, `9ab2b42` feat(user): lock an account after repeated failed logins, `ea47d55` feat(user): sign out and list Sessions, `ec2b8a7` feat(user): rotate Refresh tokens and detect reuse, `cf0dde1` feat(user): sign in with email and password, `bf75ced` feat(user): register a User, `cfd6cd8` feat(platform): add the authentication plumbing, `1d36d98` docs(user): initialize the accounts-and-auth specification and tickets |
