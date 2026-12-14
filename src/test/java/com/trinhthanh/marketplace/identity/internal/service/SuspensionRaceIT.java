package com.trinhthanh.marketplace.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserService;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A Suspension racing the writes it must stop (errors 0024 to 0026). Each test holds one side's transaction open, runs
 * the other side, and only then commits the first. The second side must either wait for the first and see its result,
 * or finish without breaking the rule. The interleaving is forced, so the outcome does not depend on luck.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SuspensionRaceIT {

    private static final String REASON = "Selling counterfeit goods";
    private static final String NEW_PASSWORD = "a brand new passphrase";
    /** How long the held transaction waits for the other side before it commits anyway. */
    private static final long HOLD_SECONDS = 2;

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final AdminUserService adminUsers;
    private final AdminBootstrapService bootstrap;
    private final TransactionTemplate transaction;
    private final IdentityDb db;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    SuspensionRaceIT(
            MockMvc mvc,
            RecordingMailSender mail,
            AdminUserService adminUsers,
            AdminBootstrapService bootstrap,
            PlatformTransactionManager transactions,
            JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.adminUsers = adminUsers;
        this.bootstrap = bootstrap;
        this.transaction = new TransactionTemplate(transactions);
        this.db = new IdentityDb(jdbc);
    }

    @AfterEach
    void stopPool() {
        pool.shutdownNow();
    }

    /**
     * Runs {@code held} in a transaction that stays open until {@code other} has finished (or {@link #HOLD_SECONDS}
     * have passed, if {@code other} waits on it), then commits. Returns what {@code other} returned.
     */
    private <T> Future<T> race(Runnable held, Callable<T> other) throws Exception {
        CountDownLatch heldDone = new CountDownLatch(1);
        CountDownLatch otherDone = new CountDownLatch(1);
        Future<?> first = pool.submit(() -> transaction.executeWithoutResult(status -> {
            held.run();
            heldDone.countDown();
            try {
                otherDone.await(HOLD_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        assertThat(heldDone.await(10, TimeUnit.SECONDS)).isTrue();
        Future<T> second = pool.submit(() -> {
            try {
                return other.call();
            } finally {
                otherDone.countDown();
            }
        });
        first.get(30, TimeUnit.SECONDS);
        try {
            second.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException ignored) {
            // The caller reads the outcome from the returned future.
        }
        return second;
    }

    private static UserId idOf(IdentityDb db, String email) {
        return new UserId(UUID.fromString(db.userId(email)));
    }

    private static UserId anAdmin() {
        return new UserId(UUID.randomUUID());
    }

    private static IdentityErrorCode codeOf(Future<?> outcome) {
        try {
            outcome.get();
            throw new AssertionError("Expected a DomainException, but the call succeeded");
        } catch (ExecutionException e) {
            if (!(e.getCause() instanceof DomainException domain)) {
                throw new AssertionError("Expected a DomainException", e.getCause());
            }
            return (IdentityErrorCode) domain.code();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("A suspend that runs while a Bootstrap grant is uncommitted waits for it and refuses the new Admin")
    void suspendWaitsForAnOpenGrant() throws Exception {
        // given a listed, verified User
        String email = "bootstrap-race-grant-first@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        UserId target = idOf(db, email);

        // when the grant is held open while an Admin suspends the User
        Future<Void> suspend = race(() -> bootstrap.grantIfListed(target), () -> {
            adminUsers.suspend(anAdmin(), target, REASON);
            return null;
        });

        // then there is no suspended Admin: the suspend saw the role and was refused
        assertThat(codeOf(suspend)).isEqualTo(IdentityErrorCode.IDENTITY_ADMIN_NOT_SUSPENDABLE);
        assertThat(db.accountStatus(email)).isEqualTo("ACTIVE");
        assertThat(db.roles(email)).contains("ADMIN");
    }

    @Test
    @DisplayName("A Bootstrap grant that runs while a suspend is uncommitted waits for it and grants nothing")
    void grantWaitsForAnOpenSuspend() throws Exception {
        // given a listed, verified User
        String email = "bootstrap-race-suspend-first@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        UserId target = idOf(db, email);

        // when the suspend is held open while the grant runs
        Future<Void> grant = race(() -> adminUsers.suspend(anAdmin(), target, REASON), () -> {
            bootstrap.grantIfListed(target);
            return null;
        });

        // then there is no suspended Admin: the grant saw the Suspension and skipped the User
        assertThat(grant.get()).isNull();
        assertThat(db.accountStatus(email)).isEqualTo("SUSPENDED");
        assertThat(db.roles(email)).containsExactly("BUYER");
    }

    @Test
    @DisplayName("A Password reset that runs while a suspend is uncommitted is refused and changes nothing")
    void resetWaitsForAnOpenSuspend() throws Exception {
        // given a User with a Reset link
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        mvc.perform(AuthSupport.resetRequest(email));
        String token = mail.awaitTo(
                        email, (CapturedMail m) -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();
        UserId target = idOf(db, email);

        // when the suspend is held open while the link is used
        Future<Integer> reset = race(
                () -> adminUsers.suspend(anAdmin(), target, REASON),
                () -> mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        // then the reset was refused, and the password, the lockout and the email are as they were
        assertThat(reset.get()).isEqualTo(403);
        assertThat(db.emailVerified(email)).isFalse();
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(403);
    }

    @Test
    @DisplayName("A password change that runs while a suspend is uncommitted is refused and changes nothing")
    void changeWaitsForAnOpenSuspend() throws Exception {
        // given a signed-in User
        String email = AuthSupport.newEmail();
        Tokens signedIn = AuthSupport.register(mvc, email, true);
        UserId target = idOf(db, email);

        // when the suspend is held open while the User changes their password
        Future<Integer> change = race(
                () -> adminUsers.suspend(anAdmin(), target, REASON),
                () -> mvc.perform(post("/api/v1/me/password")
                                .header(HttpHeaders.AUTHORIZATION, signedIn.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"currentPassword\":\"" + AuthSupport.PASSWORD + "\",\"newPassword\":\""
                                        + NEW_PASSWORD + "\"}"))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        // then the change was refused and the old password is still the one
        assertThat(change.get()).isEqualTo(403);
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(403);
    }

    private int googleStatus(TestGoogleIdToken.Builder token) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/google")
                        .header("X-Client-Type", "mobile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + token.build() + "\"}"))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Every Session the User has is revoked: a Suspension ends them all, and no later one may survive it. */
    private void assertNoLiveSession(String email) {
        List<String> ids = db.sessionIds(email);
        assertThat(ids).isNotEmpty();
        assertThat(ids).allSatisfy(id -> assertThat(db.sessionRevokedAt(id)).isNotNull());
    }

    @Test
    @DisplayName("A password login that runs while a suspend is uncommitted is refused and opens no live Session")
    void loginWaitsForAnOpenSuspend() throws Exception {
        // given a signed-in User
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        UserId target = idOf(db, email);

        // when the suspend is held open while the User logs in with the right password
        Future<Integer> login = race(
                () -> adminUsers.suspend(anAdmin(), target, REASON), () -> loginStatus(email, AuthSupport.PASSWORD));

        // then the login was refused, and the Suspension left no live Session behind
        assertThat(login.get()).isEqualTo(403);
        assertNoLiveSession(email);
    }

    @Test
    @DisplayName("A Google sign-in of a linked User that runs while a suspend is uncommitted is refused")
    void googleSignInWaitsForAnOpenSuspend() throws Exception {
        // given a User who signed in with Google before
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        assertThat(googleStatus(token)).isEqualTo(200);
        UserId target = idOf(db, token.email());

        // when the suspend is held open while the User signs in with Google again
        Future<Integer> signIn = race(() -> adminUsers.suspend(anAdmin(), target, REASON), () -> googleStatus(token));

        // then the sign-in was refused, and the Suspension left no live Session behind
        assertThat(signIn.get()).isEqualTo(403);
        assertNoLiveSession(token.email());
    }

    @Test
    @DisplayName("A Google sign-in that links an existing User while a suspend is uncommitted is refused")
    void googleLinkWaitsForAnOpenSuspend() throws Exception {
        // given a User who registered with a password and has no Google account yet
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        AuthSupport.register(mvc, token.email(), true);
        UserId target = idOf(db, token.email());

        // when the suspend is held open while a Google sign-in for the same email links the account
        Future<Integer> link = race(() -> adminUsers.suspend(anAdmin(), target, REASON), () -> googleStatus(token));

        // then the sign-in was refused, nothing was linked, and no live Session survives
        assertThat(link.get()).isEqualTo(403);
        assertNoLiveSession(token.email());
    }

    @Test
    @DisplayName("A Reset link request that runs while a suspend is uncommitted stores no token and sends no email")
    void resetRequestWaitsForAnOpenSuspend() throws Exception {
        // given a User with no Reset link
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        UserId target = idOf(db, email);

        // when the suspend is held open while a Reset link is requested for the email
        Future<Integer> request = race(
                () -> adminUsers.suspend(anAdmin(), target, REASON),
                () -> mvc.perform(AuthSupport.resetRequest(email))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        // then the answer is the same 202, but no token was stored and no Reset email went out
        assertThat(request.get()).isEqualTo(202);
        assertThat(db.resetTokenHash(email)).isNull();
        Thread.sleep(500);
        assertThat(mail.sentTo(email))
                .noneMatch(m -> m.text() != null && m.text().contains("/reset-password?token="));
    }
}
