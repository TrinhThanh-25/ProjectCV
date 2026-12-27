# Overengineering audit: src/main and src/test

Date: 2026-12-19. Branch: `docs/idempotency-rules` at `adec77e`. Scope: overengineering only (delete, merge, inline,
abstractions with one caller). No bugs, security or load review. No code was changed.

**What this repo does:** A Spring Boot modular monolith (Spring Modulith) for a multi-vendor marketplace. Today it has
accounts and sign-in (`identity`), profiles and addresses (`user`), shops, catalog, stock, image upload (`media`) and
email (`notification`). `platform` and `shared` hold the plumbing. Size: 444 main files (15.3k lines), 238 test files
(35.2k lines).

**Load assumed:** none relevant. This audit is about how much code there is, not how it runs.

**How I ranked:** lines saved against risk. Risk means: what could break, and whether a test would catch it.
Line counts are estimates from `wc -l` and grep, not from a real diff.

**What I did not flag, on purpose:** code the standards require. Examples: the 131 `package-info.java` files
(`@NullMarked` and named interfaces), service input records like `ProductDetails` (a service may not depend on
`web.request`), `*Settings` value records (a service may not read `config`), `PostgresLockProvider` (rule 17 keeps
`DataSource` in `repository`), `*Service` + `*Writer` pairs (transactions.md). Changing those means changing a
standard first.

---

## Should fix

### 1. Tests re-declare helpers that `testsupport` already has (about -150 lines, risk: very low)

- **Where:** `count(String sql, …)` is re-declared in 11 test classes, `text(String sql, …)` in 4, `status(MockHttpServletRequestBuilder)`
  in 11, `isResetMail(CapturedMail)` in 5, and `async`/`await` thread-pool helpers in 4 race tests
  (`PasswordResetRaceIT`, `PasswordResetVerificationRaceIT`, `LoginCredentialRaceIT`, `VerificationCodeRaceIT`).
- **What this is:** Small private helpers to run a SQL count, read an HTTP status, spot a reset email, or run two
  requests at once.
- **Problem:** The same helpers already exist: `VerifyResetDb.count`, `VerifyResetSupport.status`,
  `VerifyResetSupport.isResetMail`, `RaceSupport.raceAll`. Each copy is the same three to eight lines. A change to
  one (for example a longer wait) must be made in up to 11 places.
- **Fix:** Delete the private copies and call the `testsupport` helpers. Move `count`/`text` to `IdentityDb` (106 users)
  so every test can reach them, and fold the rest of `VerifyResetDb` (108 lines, 14 users) into `IdentityDb` too.
  Keep the race tests' own pools only where they need a latch order that `raceAll` cannot express.
- **If we skip it:** Nothing breaks. The test tree stays larger and copies drift apart.

### 2. Three email listeners are one class written three times (about -55 lines, risk: low)

- **Where:** `notification/internal/service/VerificationEmailService.java` (41), `PasswordResetEmailService.java` (43),
  `EmailChangeEmailService.java` (64).
- **What this is:** Each class listens for one identity event and sends one email.
- **Problem:** Each has the same fields (`MailSender`, `MailTemplates`, `Clock`), the same constructor, the same
  Javadoc about at-least-once delivery, and the same four-line body: compute minutes, render template, send, log.
- **Fix:** One `AuthEmailService` with three `@ApplicationModuleListener void on(...)` methods. Rename the three
  `*EmailServiceIT` classes or leave them as they are; they test behaviour, not the class name.
- **Watch out:** Spring Modulith stores the listener's class and method name with each pending publication. The app
  is not deployed, so there are no pending rows to orphan. After the first deploy this merge costs a migration step.
- **If we skip it:** A fourth email adds a fourth copy.

### 3. `ResetTokens` and `RefreshTokens` are the same class (about -33 lines, risk: very low)

- **Where:** `identity/internal/service/reset/ResetTokens.java` (37), `identity/internal/service/session/RefreshTokens.java` (34).
- **What this is:** Make 32 random bytes as URL-safe base64, and hash a token with SHA-256 to hex.
- **Problem:** Both classes do exactly that, line for line. Only the comments differ.
- **Fix:** Keep one, for example `identity/internal/service/OpaqueTokens` with `generate()` and `hash(String)`, and
  delete the other. Neither has a unit test of its own today; the integration tests cover both through sign-in and
  password reset.
- **If we skip it:** A change to token length or hashing must be made twice, and someone will miss one.

### 4. Two public module APIs have no caller in production (about -100 lines, risk: low)

- **Where:**
  - `identity/api/IdentityApi.java` + `identity/internal/service/UserQueryService.java` (39 lines). Only
    `EmailVerificationIT` calls `isEmailVerified`.
  - `user/api/AddressApi.java` + `user/api/AddressCopy.java` + `user/internal/service/AddressLookupQueryService.java`
    (57 lines), plus `AddressApiIT`. No module calls `AddressApi`.
- **What this is:** Interfaces for the planned `order` module (checkout needs a verified email and an address copy).
- **Problem:** `order` does not exist yet. Today this is code, a named interface and a test that serve nobody.
  `AddressLookupQueryService` even carries a comment explaining why it is not merged with `AddressQueryService`.
- **Fix:** Delete both APIs, their implementations, the `api` named-interface entries that only they use, and
  `AddressApiIT`. In `EmailVerificationIT`, read `email_verified_at` through `IdentityDb.emailVerified` instead.
  Re-add each API in the commit that builds `order`; each is under 40 lines.
- **If we skip it:** Little harm. But each refactor of `identity` or `user` must keep code alive that nothing runs.
- **Ask first:** ADR-0022 and the module table name these edges as planned. Deleting them is fine by the standards
  (planned design binds nothing), but confirm you want the API to wait for `order`.

### 5. Three one-implementation interfaces with no test double (about -60 lines, risk: low)

- **Where:** `identity/internal/security/AccessToken.java` (27, only `JwtAccessTokenIssuer`),
  `media/internal/integration/ImageProcessor.java` (23, only `VipsImageProcessor`),
  `notification/internal/integration/MailSender.java` (14, only `SmtpMailSender`).
- **What this is:** Interfaces in front of the JWT issuer, the libvips image processor and the SMTP sender.
- **Problem:** Each has one implementation, and no test swaps it: tests use the real issuer, the real libvips, and
  `RecordingMailSender`, which extends Spring's `JavaMailSenderImpl`, not `MailSender`. The interface is a second
  file to read and keep in step.
- **Fix:** Delete the interface, inject the class. `MailConfiguration.mailSender` returns `SmtpMailSender`. The
  layering rules still hold: `service` may depend on `integration` and `security` classes directly.
- **Keep:** `GoogleIdTokenVerifier` (`GoogleKeysUnavailableIT` replaces it) and `ImageStorage`
  (`PendingImageCleanupIT.FailingImageStorage` implements it). Those interfaces have a real second user.
- **If we skip it:** Nothing breaks.

### 6. Two services take the same User row lock (about -15 lines, risk: low to medium)

- **Where:** `identity/internal/service/UserLocks.java` (`lockRow`) and `identity/internal/service/UserLockService.java`
  (`lockById`, behind `UserLockApi`). Also `UserRepository.lockById`.
- **What this is:** Both lock the `users` row `FOR UPDATE` inside the caller's transaction, `MANDATORY` propagation,
  and throw `IDENTITY_USER_NOT_FOUND` when the row is missing.
- **Problem:** Two beans and two queries for one lock. concurrency.md already says `lockById` is "not yet on
  `UserLocks`", so the standards want them joined.
- **Fix:** `UserLockService.lockUser` calls `userLocks.lock(userId.value())` and returns. Then delete
  `UserRepository.lockById` (no other caller). Run `AddressRaceIT` and `AddressDefaultIT` before and after.
- **If we skip it:** A future fix to the lock (timeout, lock mode) lands in one path and not the other.

### 7. Media has three small beans that each wrap one short transaction (about -35 lines, risk: low)

- **Where:** `media/internal/service/ImageRecords.java` (61), `PendingImageService.java` (35),
  `StaleImageBatches.java` (29).
- **What this is:** Short database steps in their own transaction, so no S3 call runs inside one. They are separate
  beans because a class calling its own `@Transactional` method skips the proxy.
- **Problem:** That reason needs one extra bean, not three. `ImageRecords` already exists for exactly this job
  ("the short database steps … each in its own transaction"). `StaleImageBatches.deleteBatch` is one repository call.
- **Fix:** Move `register(...)` and `deleteBatch(...)` into `ImageRecords`, then delete the two classes.
  `UploadSlotService` and `PendingImageCleanupService` inject `ImageRecords` instead. Neither caller is
  `ImageRecords` itself, so there is no self-invocation.
- **If we skip it:** Nothing breaks.

### 8. Two exception classes that differ only in their message (about -25 lines, risk: very low)

- **Where:** `platform/internal/error/HeaderParameterException.java` and `PageParameterException.java` (20 lines each),
  plus two handlers in `ProblemDetailsAdvice` (lines 52-63).
- **What this is:** Both carry a list of `FieldViolation` and become a 400 `VALIDATION_FAILED` with `errors[]`.
- **Problem:** Same fields, same constructor shape, same response. Only the `super(...)` string differs.
- **Fix:** One `ParameterException(String message, List<FieldViolation> violations)` and one `@ExceptionHandler`.
- **If we skip it:** A third kind of bad parameter (for example a cursor) adds a third copy.

---

## Nice to have

### 9. Dead method: `CurrentUserApi.hasRole` (about -15 lines, risk: very low)

- **Where:** `identity/api/CurrentUserApi.java`, its implementation in
  `identity/internal/security/SecurityContextCurrentUser.java`, and two tests (`CurrentUserApiTest`,
  `SecurityContextCurrentUserTest`).
- **Problem:** No production code calls it. The `hasRole("ADMIN")` hits in `AudienceSecurityConfiguration` are Spring
  Security's own DSL, not this method. Only tests keep it alive.
- **Fix:** Delete the method, its implementation and the two test cases that cover only it. `roles()` stays.

### 10. Dead query: `UserRepository.lockIfPasswordHashIs` (-12 lines, risk: very low)

- **Where:** `identity/internal/repository/UserRepository.java:139-147`.
- **Problem:** No caller in main or test. `lockIfActiveWithPasswordHash` replaced it (error log
  `20261205-0950-sign-in-and-reset-link-outlive-a-suspension.md`). Only the error log mentions it, as history.
- **Fix:** Delete the method and its Javadoc.

### 11. Keyset paging has no endpoint yet (about -60 lines, risk: medium)

- **Where:** `shared/paging/KeysetPage.java` (17), `shared/paging/KeysetPageRequest.java` (19), the keyset branch of
  `platform/internal/paging/PagingArgumentResolver.java`, the `/api/v1/me/keyset-page` probe in
  `testsupport/ProbeController.java`, and the keyset cases in `KeysetPagingTest` and the paging ITs.
- **What this is:** `?cursor=…&size=20` paging, for buyer feeds.
- **Problem:** No controller takes a `KeysetPageRequest` or returns a `KeysetPage`. Every paged endpoint today uses
  offset paging. The code is tested only through a test-only probe.
- **Fix:** Delete it now and build it with the first buyer feed (`storefront`), when the cursor format is known.
- **Why medium:** api.md states keyset paging as the rule for buyer feeds, so the shape is decided. If you want the
  rule to have code behind it from day one, keep this and skip the finding.

### 12. The same "which constraint failed" loop is written twice (about -8 lines, risk: very low)

- **Where:** `shop/internal/service/ShopService.java:86-92` and `catalog/internal/service/VariantService.java:49-61`.
- **What this is:** Walk the exception cause chain to find Hibernate's `ConstraintViolationException` and compare its
  constraint name.
- **Fix:** One static helper, for example `shared/error/Constraints.violated(Throwable, String)`, used by both. Do this
  when a third caller appears if you prefer; two copies is the edge.

### 13. `ProductService` re-writes `ProductLocks.lock` inline (about -4 lines, risk: very low)

- **Where:** `catalog/internal/service/ProductService.java:70-72` (`replace`) and `:84-87` (`publish`).
- **Problem:** Both lines do `shops.sellerShop(caller)` then `requireNotArchived(products.lockByIdAndShopId(...))`,
  which is exactly `ProductLocks.lock(caller, productId)`. `ProductOptionService` and `VariantWriter` already use it.
- **Fix:** Inject `ProductLocks` and call `locks.lock(caller, productId)`. `publish` still needs the shop for its own
  check; read it once as it does now.

---

## Looked at and kept

- **Two idempotency paths.** The `@Idempotent` filter (`IdempotentExecutionFilter`, used by catalog, shop, user and
  email change) and the programmatic `IdempotencyApi.execute` with an `IdempotentRequest` parameter (used by email
  verification, password reset and the media upload slot). They do the same job, but the programmatic one exists for
  real reasons the filter cannot meet today: anonymous scope by operation, comparing the normalised email, and a
  fresh presigned URL on replay. concurrency.md specifies both. Merging them is a design change, not a deletion. If
  you want it, make it a decision in `decisions.md`, not a cleanup ticket.
- **All other `*Api` interfaces** have at least one caller in another module.
- **`GoogleIdTokenVerifier`, `ImageStorage`:** one production class each, but tests swap them.
- **Service input records** (`ProductDetails`, `VariantDetails`, `OptionValueEdit`, `AddressDetails`, `ShopDetails`)
  and settings records: required by the layering rules.

---

**Verdict:** Healthy for its size. No large dead subsystem. Fix 1-3 first: they save the most lines and need no
design decision.

**Lean: -570 lines possible (about -340 main, -230 test), -0 dependencies.**

**Not checked:** bugs, security and load (out of scope). I did not read every class body: I found candidates by
reference counts (grep for each class and method name across `src/main` and `src/test`), then read the candidates.
I did not read `architecture/` tests, the `idempotencytarget` tests in detail, `platform/internal/openapi`, or the
JSON and config classes. Line savings are estimates, and no build was run.
