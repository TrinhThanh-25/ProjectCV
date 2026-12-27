package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate.Pause;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (auth-concurrency-audit): credential and lockout state changing between "password verified" and "state
 * written". A request is parked right after its password check (a spy on {@code PasswordEncoder} that only waits), the
 * competing request commits, then the parked one resumes. Covers LOG-09/10/14/20/22, PWD-04/05/08/11/24/25,
 * LCK-09/18/19/20, TX-12. Deterministic interleavings, not stress.
 *
 * <p>Extended by the verification-reset audit with the Password reset (a reset replaces the hash, zeroes the failure
 * count, lifts the lock and revokes every Session in one transaction): XFC-01..06, 08, 11, 13.
 */
@IntegrationTest
@AutoConfigureMockMvc
class LoginCredentialRaceIT {

    private static final String WRONG = "this is not the password";
    private static final String NEW_A = "a brand new passphrase A";
    private static final String NEW_B = "a brand new passphrase B";

    private final MockMvc mvc;
    private final IdentityDb db;
    private final IdentityDb rows;
    private final RecordingMailSender mail;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    SessionService sessions;

    private PasswordCheckGate gate;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    LoginCredentialRaceIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.rows = new IdentityDb(jdbc);
        this.mail = mail;
    }

    @BeforeEach
    void installGate() {
        gate = new PasswordCheckGate(encoder);
    }

    @AfterEach
    void stopWorkers() {
        gate.disarm();
        pool.shutdownNow();
    }

    private Future<Integer> async(Callable<Integer> call) {
        return pool.submit(call);
    }

    private int login(String email, String password) throws Exception {
        return VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    private static MockHttpServletRequestBuilder change(Tokens caller, String current, String next) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(current, next));
    }

    private static int await(Future<Integer> future) throws Exception {
        return future.get(30, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName(
            "LOG-10/22, PWD-08: a login verified against the old password, then a committed change, opens no Session")
    void loginVerifiedBeforeAPasswordChangeOpensNoSession() throws Exception {
        // given a User with one Session, and a login parked right after its password check
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> staleLogin = async(() -> login(email, AuthSupport.PASSWORD));
        parked.awaitParked();

        // when the password change commits, then the login resumes
        assertThat(VerifyResetSupport.status(mvc, change(first, AuthSupport.PASSWORD, NEW_A)))
                .isEqualTo(204);
        parked.release();

        // then the stale login is refused and no Session was created for it
        assertThat(await(staleLogin)).isEqualTo(401);
        assertThat(db.sessionIds(email)).hasSize(1);
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(401);
        assertThat(login(email, NEW_A)).isEqualTo(200);
    }

    @Test
    @DisplayName("PWD-09 (reverse order): a login that completes first is signed out by the password change after it")
    void loginBeforeAPasswordChangeIsRevoked() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        assertThat(VerifyResetSupport.status(mvc, change(first, AuthSupport.PASSWORD, NEW_A)))
                .isEqualTo(204);

        // then the other device cannot refresh and the changing one can
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(second.refreshToken())))
                .isEqualTo(401);
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(first.refreshToken())))
                .isEqualTo(200);
    }

    @Test
    @DisplayName("PWD-04/05/24, Scenario B: two changes verified against the same password, only one is written")
    void twoChangesFromTheSamePasswordOnlyOneWins() throws Exception {
        // given two devices of one User, both changes parked after their password check
        String email = AuthSupport.newEmail();
        Tokens deviceA = AuthSupport.register(mvc, email, true);
        Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        Tokens bystander = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        CyclicBarrier bothVerified = new CyclicBarrier(2);
        org.mockito.Mockito.doAnswer(invocation -> {
                    boolean result = (boolean) invocation.callRealMethod();
                    if (AuthSupport.PASSWORD.contentEquals((CharSequence) invocation.getArgument(0))) {
                        bothVerified.await(20, TimeUnit.SECONDS);
                    }
                    return result;
                })
                .when(encoder)
                .matches(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        // when both run
        Future<Integer> a = async(() -> VerifyResetSupport.status(mvc, change(deviceA, AuthSupport.PASSWORD, NEW_A)));
        Future<Integer> b = async(() -> VerifyResetSupport.status(mvc, change(deviceB, AuthSupport.PASSWORD, NEW_B)));
        int statusA = await(a);
        int statusB = await(b);

        // then exactly one is 204, the other is a client error, never a 5xx, and the final password is the winner's
        assertThat(List.of(statusA, statusB)).containsExactlyInAnyOrder(204, 422);
        String winnerPassword = statusA == 204 ? NEW_A : NEW_B;
        String loserPassword = statusA == 204 ? NEW_B : NEW_A;
        assertThat(login(email, winnerPassword)).isEqualTo(200);
        assertThat(login(email, loserPassword)).isEqualTo(401);
        // and the winner's Session was kept while the other devices were revoked once
        Tokens winner = statusA == 204 ? deviceA : deviceB;
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(winner.refreshToken())))
                .isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(bystander.refreshToken())))
                .isEqualTo(401);
    }

    @Test
    @DisplayName(
            "LOG-09/14/20, Scenario C: a login verified before the fifth failure wins (decided): it clears the lock and opens a Session")
    void loginVerifiedBeforeTheLockoutDoesNotClearIt() throws Exception {
        // given four failures, then a correct login parked after its password check
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 4; i++) {
            assertThat(login(email, WRONG)).isEqualTo(401);
        }
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> loginInFlight = async(() -> login(email, AuthSupport.PASSWORD));
        parked.awaitParked();

        // when the fifth failure locks the account, then the parked login resumes
        assertThat(login(email, WRONG)).isEqualTo(401);
        assertThat(db.lockedUntil(email)).isNotNull();
        parked.release();

        // then the login succeeds, the lock is cleared and its Session exists
        assertThat(await(loginInFlight)).isEqualTo(200);
        assertThat(db.lockedUntil(email)).isNull();
        assertThat(db.sessionIds(email)).hasSize(2);
    }

    @Test
    @DisplayName("PWD-11/25: a password change verified before the lockout completes (decided: first verified wins)")
    void changeVerifiedBeforeTheLockoutIsRefused() throws Exception {
        // given a change parked after its check of the current password
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> changeInFlight =
                async(() -> VerifyResetSupport.status(mvc, change(caller, AuthSupport.PASSWORD, NEW_A)));
        parked.awaitParked();

        // when five failures lock the account, then the change resumes
        for (int i = 0; i < 5; i++) {
            assertThat(login(email, WRONG)).isEqualTo(401);
        }
        assertThat(db.lockedUntil(email)).isNotNull();
        parked.release();

        // then the change completes: the new password is the password
        assertThat(await(changeInFlight)).isEqualTo(204);
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(401);
    }

    @Test
    @DisplayName(
            "LCK-18/19, PWD-10, TX-12: a wrong password checked against a hash that has since changed counts as a failure (decided)")
    void staleWrongPasswordDoesNotCountAgainstTheNewCredential() throws Exception {
        // given two failures on the old credential, and a wrong login parked after its check against the old hash
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(login(email, WRONG + "1")).isEqualTo(401);
        assertThat(login(email, WRONG + "2")).isEqualTo(401);
        Pause parked = gate.arm(WRONG);
        Future<Integer> staleFailure = async(() -> login(email, WRONG));
        parked.awaitParked();

        // when the password change commits (it resets the count to 0), then the stale failure resumes
        assertThat(VerifyResetSupport.status(mvc, change(caller, AuthSupport.PASSWORD, NEW_A)))
                .isEqualTo(204);
        assertThat(db.failedLogins(email)).isZero();
        parked.release();

        // then it is a plain 401 and the failure is counted
        assertThat(await(staleFailure)).isEqualTo(401);
        assertThat(db.failedLogins(email))
                .as("a failure on the old hash is counted like any other")
                .isEqualTo(1);
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName(
            "LCK-18 (change password): a wrong current password checked against a hash that has since changed counts as a failure (decided)")
    void staleWrongCurrentPasswordDoesNotCountAgainstTheNewCredential() throws Exception {
        // given two devices; one submits a wrong current password and is parked after its check
        String email = AuthSupport.newEmail();
        Tokens deviceA = AuthSupport.register(mvc, email, true);
        Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        Pause parked = gate.arm(WRONG);
        Future<Integer> staleChange = async(() -> VerifyResetSupport.status(mvc, change(deviceB, WRONG, NEW_B)));
        parked.awaitParked();

        // when the other device changes the password, then the stale request resumes
        assertThat(VerifyResetSupport.status(mvc, change(deviceA, AuthSupport.PASSWORD, NEW_A)))
                .isEqualTo(204);
        parked.release();

        // then it is refused as an incorrect current password and the failure is counted
        assertThat(await(staleChange)).isEqualTo(422);
        assertThat(db.failedLogins(email))
                .as("a stale failure is counted like any other")
                .isEqualTo(1);
        assertThat(db.lockedUntil(email)).isNull();
    }

    // ------------------------------------------------------------ Password reset (verification-reset audit)

    /** Asks for a Reset link and returns its token from the email. */
    private String resetToken(String email) throws Exception {
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetRequest(email)))
                .isEqualTo(202);
        return VerifyResetSupport.nthToken(mail, email, 1);
    }

    @Test
    @DisplayName("XFC-01/04: a login verified against the old password, then a committed reset, opens no Session")
    void loginVerifiedBeforeAResetOpensNoSession() throws Exception {
        // given a User, a Reset link, and a login parked right after its password check
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> staleLogin = async(() -> login(email, AuthSupport.PASSWORD));
        parked.awaitParked();

        // when the reset commits (it revokes every Session), then the login resumes
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);
        parked.release();

        // then the stale login is refused, no Session is active, and the new password signs in (XFC-03)
        assertThat(await(staleLogin)).isEqualTo(401);
        assertThat(rows.activeSessions(email)).isZero();
        assertThat(login(email, NEW_A)).isEqualTo(200);
    }

    @Test
    @DisplayName("XFC-02/03: a login that completes before a reset is signed out by it, and cannot refresh")
    void loginBeforeAResetIsRevoked() throws Exception {
        // given two Sessions
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        String token = resetToken(email);

        // when
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);

        // then neither device can refresh, and a new login works
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(first.refreshToken())))
                .isEqualTo(401);
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(second.refreshToken())))
                .isEqualTo(401);
        assertThat(rows.activeSessions(email)).isZero();
        assertThat(login(email, NEW_A)).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "XFC-05/13 (LCK-18): a wrong password checked against a hash that a reset has since replaced counts as a failure (decided)")
    void staleWrongPasswordDoesNotCountAgainstTheResetCredential() throws Exception {
        // given two failures, and a wrong login parked after its check against the old hash
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        assertThat(login(email, WRONG + "1")).isEqualTo(401);
        assertThat(login(email, WRONG + "2")).isEqualTo(401);
        String token = resetToken(email);
        Pause parked = gate.arm(WRONG);
        Future<Integer> staleFailure = async(() -> login(email, WRONG));
        parked.awaitParked();

        // when the reset commits (count 0), then the stale failure resumes
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);
        assertThat(db.failedLogins(email)).isZero();
        parked.release();

        // then a plain 401, and the failure is counted
        assertThat(await(staleFailure)).isEqualTo(401);
        assertThat(db.failedLogins(email))
                .as("a failure on the old hash is counted like any other")
                .isEqualTo(1);
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName(
            "XFC-08: five stale wrong logins finishing after a reset lock the account (decided: every failure counts)")
    void staleFailuresAfterAResetDoNotEstablishALockout() throws Exception {
        // given five wrong logins, each held after its check against the old hash
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        CountDownLatch allChecked = new CountDownLatch(5);
        CountDownLatch go = new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(invocation -> {
                    boolean result = (boolean) invocation.callRealMethod();
                    if (WRONG.contentEquals((CharSequence) invocation.getArgument(0))) {
                        allChecked.countDown();
                        go.await(20, TimeUnit.SECONDS);
                    }
                    return result;
                })
                .when(encoder)
                .matches(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        List<Future<Integer>> stale = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            stale.add(async(() -> login(email, WRONG)));
        }
        assertThat(allChecked.await(20, TimeUnit.SECONDS)).isTrue();

        // when the reset commits, then all five resume
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);
        go.countDown();
        for (Future<Integer> f : stale) {
            assertThat(await(f)).isEqualTo(401);
        }

        // then every failure counted, so the fifth locked the account
        assertThat(db.lockedUntil(email))
                .as("five counted failures lock the account")
                .isNotNull();
        assertThat(login(email, NEW_A)).isEqualTo(423);
    }

    @Test
    @DisplayName("XFC-06/07: failures counted before a reset are cleared by it")
    void resetClearsEarlierFailures() throws Exception {
        // given three failures
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 3; i++) {
            assertThat(login(email, WRONG)).isEqualTo(401);
        }
        assertThat(db.failedLogins(email)).isEqualTo(3);

        // when
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(resetToken(email), NEW_A)))
                .isEqualTo(204);

        // then
        assertThat(db.failedLogins(email)).isZero();
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName("XFC-11/12: a password change whose current password was verified before a reset is refused")
    void changeVerifiedBeforeAResetIsRefused() throws Exception {
        // given a change parked after its check of the current password, and a Reset link
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        Pause parked = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> staleChange =
                async(() -> VerifyResetSupport.status(mvc, change(caller, AuthSupport.PASSWORD, NEW_B)));
        parked.awaitParked();

        // when the reset commits, then the change resumes
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);
        parked.release();

        // then the change must not overwrite the reset password
        assertThat(await(staleChange)).isEqualTo(422);
        assertThat(login(email, NEW_A)).isEqualTo(200);
        assertThat(login(email, NEW_B)).isEqualTo(401);
    }

    @Test
    @DisplayName(
            "XFC-13 (change password): a wrong current password checked against a hash a reset replaced counts as a failure (decided)")
    void staleWrongCurrentPasswordAfterAResetDoesNotCount() throws Exception {
        // given a change with a wrong current password, parked after its check
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        Pause parked = gate.arm(WRONG);
        Future<Integer> staleChange = async(() -> VerifyResetSupport.status(mvc, change(caller, WRONG, NEW_B)));
        parked.awaitParked();

        // when the reset commits, then the change resumes
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)))
                .isEqualTo(204);
        parked.release();

        // then it is refused and the failure is counted
        assertThat(await(staleChange)).isEqualTo(422);
        assertThat(db.failedLogins(email))
                .as("a stale failure is counted like any other")
                .isEqualTo(1);
        assertThat(db.lockedUntil(email)).isNull();
    }

    @Test
    @DisplayName(
            "XFC-04: a login with the old password that runs while a reset is uncommitted leaves no active Session once it commits")
    void loginDuringAnUncommittedResetLeavesNoSession() throws Exception {
        // given a reset held after it wrote the new password and before it revokes the Sessions (nothing committed)
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        MethodGate written = MethodGate.pauseBefore(call -> true);
        doAnswer(written.answer()).when(sessions).revokeAll(any());
        Future<Integer> reset = async(() -> VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(token, NEW_A)));
        written.awaitParked();

        // when a login with the old password (still the committed one) runs, then the reset commits
        Future<Integer> staleLogin = async(() -> login(email, AuthSupport.PASSWORD));
        try {
            staleLogin.get(3, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException waiting) {
            // it waits on the reset's row lock: it must then see the new credential
        }
        written.release();

        // then the reset won, the old password is dead, and no Session of the old credential is active
        assertThat(await(reset)).isEqualTo(204);
        await(staleLogin);
        assertThat(rows.activeSessions(email)).isZero();
        assertThat(login(email, AuthSupport.PASSWORD)).isEqualTo(401);
        assertThat(login(email, NEW_A)).isEqualTo(200);
    }
}
