package com.trinhthanh.marketplace.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.user.internal.service.admin.AdminUserService;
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
    private final AdminUserService adminUsers;
    private final TransactionTemplate transaction;
    private final IdentityDb db;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    SuspensionRaceIT(
            MockMvc mvc, AdminUserService adminUsers, PlatformTransactionManager transactions, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.adminUsers = adminUsers;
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

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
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
}
