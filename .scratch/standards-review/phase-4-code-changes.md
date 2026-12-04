# Phase 4: code changes from the standards re-review

Source: the answers in [decisions.md](decisions.md), applied to the docs on `docs/engineering-foundation`. These are code changes the regenerated standards imply. They join the engineering-foundation Phase 4 list (`.scratch/engineering-foundation/map.md`).

| # | Change | Rule | Where |
|---|---|---|---|
| 1 | Rename `media.*` to `marketplace.media.*` and `user.admin.*` to `marketplace.admin.*` (or another name under `marketplace.`), in the `*Properties` classes, `application*.yml`, `.env.example`, tests, `architecture.md` (`media.public-base-url`), `security.md` and `docs/runbooks/admin.md` (`user.admin.bootstrap-emails`) | delivery.md, DE-02 | `MediaProperties`, `AdminBootstrapProperties` |
| 2 | Replace `Thread.sleep(50)` with Awaitility, or with a controllable `Clock` | testing.md, TE-05 | `Bucket4jRateLimiterTest:67` |
| 3 | Replace Hamcrest matchers inside `MockMvc` `andExpect` with AssertJ (`MockMvcTester`, or `andReturn()` plus AssertJ) | testing.md, TE-05 | `SecurityFilterChainIT`, `RefreshIT`, `AdminSuspensionIT`, `RegisterAndLoginIT`, `GoogleSignInIT` |
| 4 | Optional: an ArchUnit rule that bans Lombok annotations outside the allow list, and `Optional` fields and parameters | code-quality.md, CQ-01, CQ-03 | `ArchitectureRulesTest` |
| 5 | Optional: an ArchUnit rule that bans `Instant.now()`, `LocalDateTime.now()` and similar calls without a `Clock` in production code | CLAUDE.md agent rules, code-quality.md | `ArchitectureRulesTest` |
| 6 | When the first production deploy is built: configure Amazon SES SMTP credentials in SSM | delivery.md Planned, OD-08 | deploy workflow |

Checked and needing no change:
- Every foreign-key column already has an index, or a primary key or unique constraint that covers it (PE-06).
- Every `varchar(n)` column already matches its request DTO's `@Size(max)` (PE-07).
- Entities already use only `@Getter`, `@NoArgsConstructor(PROTECTED)` and the `NullAway.Init` suppression (PE-05, CQ-01).
- No log line carries an email address (SE-04).
- Optimistic-lock conflicts already return 409 `CONCURRENT_MODIFICATION` and are tested (CC-02).
- Neither scheduled job claims rows one by one, so neither needs `SKIP LOCKED` (CC-01).
- The email listeners match the documented transaction exception (TX-03).
