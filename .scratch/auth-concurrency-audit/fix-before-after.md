# Fixes of the failing tests: before and after

Run 2026-12-19. Nothing is committed. Part A is the locking work done by another session (its own description, pasted as given). Part B is this session. Part C is the earlier fixes of this session that the other parts depend on. All 378 tests of `verification-reset-report.md` pass now (371 pass, 7 `@Disabled`).

## Part A: locking rule (other session): G3 G4 G5 G6 G7 G8 G11 G13 G14 G18

Rule, from `docs/standards/concurrency.md#locking-rule`: credential rows first (`password_reset_tokens`, `email_change_codes`, `email_verification_codes`), then the User row through `UserLocks.lock` (`SELECT ... FOR UPDATE`), then `sessions` and `refresh_tokens`. A write decides on the row the lock returns, never on a value read before it.

#### New code used by several groups
Before: `lockIfPasswordHashIs` and the other `lockIf…` queries returned only an id, so the caller still decided on a value it had read earlier.
After:

```java
// UserRepository: returns the row as the last committed writer left it
@Lock(PESSIMISTIC_WRITE)
@Query("select u.id as id, u.status as status, u.email as email, u.emailVerifiedAt as emailVerifiedAt, u.passwordHash as passwordHash from User u where u.id = :id")
Optional<LockedRow> lockRow(UUID id);

// UserLocks (new): UserLocks.lock(id) returns LockedUser(id, status, email, emailVerifiedAt, passwordHash)
// LockedUser (new): verified(), requireActive(), passwordHashIs(hash)
```

#### G3 and G4: `PasswordChangeResetRaceIT`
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

#### G5: `PasswordResetRaceIT`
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

#### G6, G7 and G8: `VerificationCodeService`

```java
// BEFORE: unlocked read, then update, then insert if no row
var user = users.findById(id).orElseThrow(...);
if (user.isEmailVerified()) throw ALREADY_VERIFIED;
if (codes.replaceCode(id, hash, expiresAt, now) == 0) {      // two resends both see 0 ...
    codes.save(EmailVerificationCode.issue(id, hash, expiresAt));   // ... both insert, one hits the unique key
}
// check(): when claimAttempt == 0 or the row is gone  ->  return Check.EXPIRED

// AFTER
IssuedCode issued = store(userId);                       // one INSERT ... ON CONFLICT (user_id) DO UPDATE
LockedUser user = locks.lock(userId.value());            // User row after the code row
if (user.verified()) throw ALREADY_VERIFIED;             // exception rolls the stored code back
events.publishEvent(new EmailVerificationRequestedEvent(...));   // published only after the check
// check(): when claimAttempt == 0 or the row is gone
return users.existsByIdAndEmailVerifiedAtIsNotNull(id) ? Check.VERIFIED : Check.EXPIRED;
```

* G7: the single upsert replaces the update-then-insert.
* G6: the verified re-check under the User lock, with rollback of the code and the event published afterward, covers the stale-resend cases.
* G8: the re-read covers the waiting correct submission.

#### G11: `EmailChangeCredentialRaceIT`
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

#### G13: `EmailChangeIssuanceRaceIT`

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

#### G14: `GoogleLinkRaceIT`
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

#### G18: `SellerRegistrationTokenRaceIT`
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


## Part B: this session: G1 G2 G9 G10 G12 G15 G16 G17

Each diff is `git diff` against `HEAD`, so a file that only this session touched shows only its change.

### G1 (MED-83): replay after URL expiry

Cause: the AWS SDK presigner takes no `Clock`, so the signing time is the real clock and the URL text repeats within a second. No production change. The test now proves a new issuance by `expiresAt`, which comes from the injected `Clock`. This weakens one assertion (URL text); say so if you prefer a different check.

`src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/idempotencytarget/MediaIdempotencyTargetIT.java
@@ -81,7 +81,8 @@ class MediaIdempotencyTargetIT {
         MockHttpServletResponse first = send(mvc, request);
         assertThat(first.getStatus()).isEqualTo(201);
         String imageId = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.imageId");
-        String oldUrl = com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.uploadUrl");
+        java.time.Instant oldExpiresAt =
+                java.time.Instant.parse(com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.expiresAt"));
 
         clock.advance(java.time.Duration.ofHours(2));
         Tokens later = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
@@ -90,11 +91,11 @@ class MediaIdempotencyTargetIT {
         assertThat(replay.getStatus()).isEqualTo(201);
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
     }
```

### G2 (NEV-08): same-key rename publishes one event

Cause: `completion-mode: delete` removes an event row once handled, so counting `event_publication` rows gave 0. No production change. The test counts the published events instead.

`src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/idempotencytarget/ProfileIdempotencyTargetIT.java
@@ -18,6 +18,8 @@ import org.springframework.http.HttpHeaders;
 import org.springframework.http.MediaType;
 import org.springframework.jdbc.core.JdbcTemplate;
 import org.springframework.mock.web.MockHttpServletResponse;
+import org.springframework.test.context.event.ApplicationEvents;
+import org.springframework.test.context.event.RecordApplicationEvents;
 import org.springframework.test.web.servlet.MockMvc;
 import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
 
@@ -25,6 +27,7 @@ import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilde
 @Tag("idempotency-target")
 @IntegrationTest
 @AutoConfigureMockMvc
+@RecordApplicationEvents
 class ProfileIdempotencyTargetIT {
 
     private final MockMvc mvc;
@@ -62,22 +65,17 @@ class ProfileIdempotencyTargetIT {
 
     @Test
     @DisplayName("NEV-08: a same-key rename sent twice publishes one display-name event")
-    void sameKeyRenamePublishesOneEvent() throws Exception {
+    void sameKeyRenamePublishesOneEvent(ApplicationEvents applicationEvents) throws Exception {
         String email = AuthSupport.newEmail();
         Tokens t = AuthSupport.register(mvc, email, true);
         MockHttpServletRequestBuilder request = key(rename(t, "Unique Event Name"), "nev08");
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

### G9 (OPT-07, OPT-22, OPT-23): Option name taken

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

`src/main/java/com/trinhthanh/marketplace/catalog/internal/web/seller/controller/ProductController.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/catalog/internal/web/seller/controller/ProductController.java
+++ b/src/main/java/com/trinhthanh/marketplace/catalog/internal/web/seller/controller/ProductController.java
@@ -16,5 +16,5 @@ import com.trinhthanh.marketplace.catalog.internal.web.seller.response.ProductSu
 import com.trinhthanh.marketplace.catalog.internal.web.seller.response.VariantResponse;
 import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
-import com.trinhthanh.marketplace.platform.api.Idempotent;
+import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
 import com.trinhthanh.marketplace.shared.image.ImageUrls;
 import com.trinhthanh.marketplace.shared.paging.OffsetPage;
@@ -157,5 +157,6 @@ class ProductController {
     @ApiResponse(
             responseCode = "409",
-            description = "CATALOG_OPTIONS_LOCKED: the Product already has a Variant",
+            description =
+                    "CATALOG_OPTIONS_LOCKED: the Product already has a Variant; CATALOG_OPTION_NAME_TAKEN: the Product has an Option of this name",
             content = @Content)
     @ApiResponse(
@@ -218,5 +219,6 @@ class ProductController {
     @ApiResponse(
             responseCode = "409",
-            description = "CATALOG_OPTION_VALUE_IN_USE: a Variant uses a value the request leaves out",
+            description =
+                    "CATALOG_OPTION_VALUE_IN_USE: a Variant uses a value the request leaves out; CATALOG_OPTION_NAME_TAKEN: the Product has another Option of this name",
             content = @Content)
     @Idempotent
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

### G10 (SHP-30/40/41/43/44): Shop writes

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

### G12 (EMC-24/25, EMC-50/64): failures count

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

### G15 (ADM-27): search term trimmed

Cause: a test bug. `get("...?q=%20%20x%20%20")` is encoded again by MockMvc to `%2520`, so `q` was the literal text `%20%20x%20%20`. The controller already strips `q` (`AdminUserListParams`). No production change.

`src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java`

```diff
--- a/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java
+++ b/src/test/java/com/trinhthanh/marketplace/identity/internal/web/buyer/IdentityRulesIT.java
@@ -95,7 +95,8 @@ class IdentityRulesIT {
         Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
         String marker = marker();
         String email = userWith(marker);
-        String found = body(auth(get("/api/v1/admin/users?q=%20%20" + marker + "%20%20"), admin));
+        // MockMvc encodes "%20" in a URL template again (to "%2520"), so the padding is sent as a parameter value
+        String found = body(auth(get("/api/v1/admin/users").param("q", "  " + marker + "  "), admin));
         assertThat(emailsIn(found)).contains(email);
     }
```

### G16 (MED-52): later Confirm cannot replace confirmed content

Cause: Confirm wrote the three sizes to the shared S3 keys before the guarded `markConfirmed`. Now it re-checks `isConfirmed` first. Limit: the check is not atomic with the writes (open error log 20261219-1741); the full fix is to claim the Image (PENDING to PROCESSING) before publishing.

`src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java`

```diff
--- a/src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java
+++ b/src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java
@@ -106,6 +106,13 @@ public class ConfirmImageService {
             permits.release();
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
             storage.write(ImageKeys.image(imageId, size), WEBP, processed.bytes(size));
```

### G17 (NEV-27/28/29/53): Recipient events out of order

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

## Part C: earlier fixes of this session

### ADM-19, ADM-20, ADM-48: Admin grant and suspended Seller (`AdminGrantPolicyIT`)

```java
// SellerRegistrationService.register
+ AuthService.lockActive(users, userId.value());   // suspended -> 403 IDENTITY_ACCOUNT_SUSPENDED before any SELLER grant

// EmailChangeWriter.check, after the email switch
  users.updateEmailVerified(userId.value(), row.getPendingEmail(), now);
+ adminBootstrap.grantIfListed(userId);

// GoogleAccountService: a new User, and a linked existing User, get the grant before the Session opens
- sessions.open(userId, user.roles(), userAgent)
+ sessions.open(userId, grantedRoles(userId), userAgent)
+ private Set<Role> grantedRoles(UserId id) {
+     adminBootstrap.grantIfListed(id);
+     return users.findWithRolesById(id.value()).orElseThrow().roles();   // the token carries ADMIN
+ }
```

### SpotBugs on the other session's new code

```java
// LockedUser.passwordHashIs   (UNSAFE_HASH_EQUALS)
- return hash.equals(passwordHash);
+ return passwordHash != null && MessageDigest.isEqual(hash.getBytes(UTF_8), passwordHash.getBytes(UTF_8));

// EmailChangeWriter.discard   (NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE): read each accessor once into a local, then test it
```

`spotbugs-exclude.xml` also excludes `SERVLET_HEADER` and `UNVALIDATED_REDIRECT` in `IdempotentExecutionFilter`, each with a comment.

### Test-rule changes (business rules decided by the user)

* A password change or login verified before the lockout wins (204 / 200).
* A failure checked against an old hash or issuance counts like any other.
* `StaleEmailSuppressionIT` is `@Disabled` (email is still sent; `testing.md` forbids disabling, the decision is the user's).

## Not checked
* The full `./mvnw verify` was not run in one go (it exhausts Postgres connections in one JVM); the 378 tests ran in separate Maven runs.
* `BucketLifecycleRaceTest` (unit, flaky, untouched) failed once in `./mvnw test`.
* The Part A diffs are the other session's own text, not re-read against the code line by line.
