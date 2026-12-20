package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (auth-concurrency-audit) for the lockout rules not yet covered by LoginLockoutIT: the shared counter
 * across login and change password, lock duration, the expiry boundary on a controllable clock, and independent
 * accounts. Covers LCK-10/11/12/13/16/17/22/24, PWD-13/15. The clock is the {@link TestClock}, never sleep.
 */
@IntegrationTest
@AutoConfigureMockMvc
class LoginAttemptConcurrencyIT {

    private static final String WRONG = "this is not the password";
    private static final Duration LOCK = Duration.ofMinutes(15);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;

    LoginAttemptConcurrencyIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    private int login(String email, String password) throws Exception {
        return VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    private static MockHttpServletRequestBuilder change(Tokens caller, String current) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"another new passphrase"}""".formatted(current));
    }

    @Test
    @DisplayName("PWD-13: concurrent wrong current passwords below the limit lose no increment")
    void concurrentWrongCurrentPasswordsAllCount() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when four wrong changes arrive together
        List<Integer> statuses = RaceSupport.raceAll(4, () -> VerifyResetSupport.status(mvc, change(caller, WRONG)));

        // then
        assertThat(statuses).containsOnly(422);
        assertThat(db.failedLogins(email)).isEqualTo(4);
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName(
            "LCK-10/11/15: login and change-password failures share one counter and lock once, for exactly 15 minutes")
    void mixedFailuresShareTheCounter() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            calls.add(() -> login(email, WRONG));
        }
        for (int i = 0; i < 2; i++) {
            calls.add(() -> VerifyResetSupport.status(mvc, change(caller, WRONG)));
        }

        // when five failures from two endpoints arrive together
        List<Integer> statuses = RaceSupport.raceAll(calls);

        // then no 5xx, one lock window, the count started again, and the correct password change is 423
        assertThat(statuses).doesNotContain(500);
        assertThat(db.lockedUntil(email)).isEqualTo(TestInfrastructure.NOW.plus(LOCK));
        assertThat(db.failedLogins(email)).isZero();
        assertThat(VerifyResetSupport.status(mvc, change(caller, AuthSupport.PASSWORD)))
                .isEqualTo(423);
    }

    @Test
    @DisplayName("LCK-12/13: attempts during the lock neither count nor extend it")
    void attemptsDuringTheLockDoNotExtendIt() throws Exception {
        // given a locked account
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 5; i++) {
            login(email, WRONG);
        }
        var lockedUntil = db.lockedUntil(email);
        clock.advance(Duration.ofMinutes(5));

        // when many attempts arrive during the lock
        List<Integer> statuses = RaceSupport.raceAll(6, () -> login(email, WRONG));

        // then all 423, same lock end, nothing counted
        assertThat(statuses).containsOnly(423);
        assertThat(db.lockedUntil(email)).isEqualTo(lockedUntil);
        assertThat(db.failedLogins(email)).isZero();
    }

    @Test
    @DisplayName(
            "LCK-16/17/24: at exactly lockedUntil the right password works, and one new failure starts a fresh count of 1")
    void expiryBoundary() throws Exception {
        // given a locked account, and the clock at exactly lockedUntil
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 5; i++) {
            login(email, WRONG);
        }
        clock.advance(LOCK);

        // when a wrong password arrives at the boundary
        assertThat(login(email, WRONG)).isEqualTo(401);

        // then the window restarted: count 1, not locked again
        assertThat(db.failedLogins(email)).isEqualTo(1);
        // and the right password works at the same instant
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(200);
        assertThat(db.failedLogins(email)).isZero();
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName("LCK-22: several Users locking at once keep independent state")
    void usersLockIndependently() throws Exception {
        // given three Users, only the first two attacked
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        String c = AuthSupport.newEmail();
        for (String e : List.of(a, b, c)) {
            AuthSupport.register(mvc, e, true);
        }
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            calls.add(() -> login(a, WRONG));
            calls.add(() -> login(b, WRONG));
        }
        calls.add(() -> login(c, WRONG));

        // when
        RaceSupport.raceAll(calls);

        // then
        assertThat(db.lockedUntil(a)).isNotNull();
        assertThat(db.lockedUntil(b)).isNotNull();
        assertThat(db.lockedUntil(c)).isNull();
        assertThat(db.failedLogins(c)).isEqualTo(1);
    }
}
