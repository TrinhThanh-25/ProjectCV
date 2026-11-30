package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Login lockout (issue 05), with the fixed clock: the lock ends at NOW + 15 minutes. */
@IntegrationTest
@AutoConfigureMockMvc
class LoginLockoutIT {

    private static final String WRONG = "this is not the password";

    private final MockMvc mvc;
    private final IdentityDb db;

    LoginLockoutIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private int login(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private String registered() throws Exception {
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        return email;
    }

    @Test
    @DisplayName("Four wrong passwords do not lock, and the fifth does: then even the right password is 423")
    void locksOnTheFifthFailure() throws Exception {
        // given
        String email = registered();

        // when four failures
        for (int i = 0; i < 4; i++) {
            assertThat(login(email, WRONG)).isEqualTo(401);
        }

        // then the right password still works
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(db.failedLogins(email)).isZero();

        // when five failures in a row
        for (int i = 0; i < 5; i++) {
            assertThat(login(email, WRONG)).isEqualTo(401);
        }

        // then the account is locked for 15 minutes, with Retry-After
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().is(423))
                .andExpect(jsonPath("$.code").value("USER_LOGIN_LOCKED"))
                .andExpect(header().string("Retry-After", "900"));
        assertThat(db.lockedUntil(email)).isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    @DisplayName("A success resets the count: four failures, a success, then four more failures do not lock")
    void successResetsTheCount() throws Exception {
        // given
        String email = registered();
        for (int i = 0; i < 4; i++) {
            login(email, WRONG);
        }
        login(email, AuthSupport.PASSWORD);

        // when
        for (int i = 0; i < 4; i++) {
            login(email, WRONG);
        }

        // then
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("Once the lock has run out, the right password logs in and the lock is cleared")
    void lockExpires() throws Exception {
        // given a locked account whose lock ended a second ago
        String email = registered();
        db.lockUntil(email, TestInfrastructure.NOW.minusSeconds(1));

        // when / then
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(db.lockedUntil(email)).isNull();
        assertThat(db.failedLogins(email)).isZero();
    }

    @Test
    @DisplayName("An unknown email is the same 401 and changes no counter")
    void unknownEmail() throws Exception {
        // given
        String email = registered();

        // when
        for (int i = 0; i < 6; i++) {
            mvc.perform(AuthSupport.loginRequest(AuthSupport.newEmail(), WRONG, true))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("USER_INVALID_CREDENTIALS"));
        }

        // then
        assertThat(db.failedLogins(email)).isZero();
    }

    @Test
    @DisplayName("Five failed logins at the same moment still lock the account: no failure is lost")
    void concurrentFailuresCannotUndercount() throws Exception {
        // given
        String email = registered();
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return login(email, WRONG);
            }));
        }

        // when
        start.countDown();
        for (Future<Integer> result : results) {
            result.get();
        }
        pool.shutdown();

        // then
        assertThat(db.lockedUntil(email)).isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    @DisplayName("Twelve failed logins at the same moment lock once, and none of them counts toward the next lock")
    void concurrentFailuresAboveTheLimitDoNotCarryOver() throws Exception {
        // given
        String email = registered();
        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return login(email, WRONG);
            }));
        }

        // when
        start.countDown();
        for (Future<Integer> result : results) {
            assertThat(result.get()).isIn(401, 423);
        }
        pool.shutdown();

        // then
        assertThat(db.lockedUntil(email)).isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(15)));
        assertThat(db.failedLogins(email)).isZero();
    }
}
