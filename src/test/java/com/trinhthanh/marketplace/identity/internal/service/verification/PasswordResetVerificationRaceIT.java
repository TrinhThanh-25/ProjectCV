package com.trinhthanh.marketplace.identity.internal.service.verification;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleVerificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): a Password reset (which marks the email verified) against Email verification,
 * resend and registration. Covers XFC-30..35, 38, 43 and PRS-21. Whether a reset must also delete an outstanding
 * Verification code row is not asserted: it is POLICY_DECISION_REQUIRED.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordResetVerificationRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    /** A spy that only waits: a repository proxy cannot run its real method, so the code generator is the seam. */
    @MockitoSpyBean
    VerificationCodes verificationCodes;

    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final List<MethodGate> gates = new ArrayList<>();

    PasswordResetVerificationRaceIT(MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    @AfterEach
    void stopWorkers() {
        gates.forEach(MethodGate::release);
        pool.shutdownNow();
    }

    private record Account(String email, Tokens tokens, String firstCode) {}

    private Account account() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        return new Account(email, tokens, nthCode(mail, email, 1));
    }

    private MethodGate gate(MethodGate gate) {
        gates.add(gate);
        return gate;
    }

    private Future<Integer> async(Callable<Integer> call) {
        return pool.submit(call);
    }

    private static int await(Future<Integer> future) throws Exception {
        return future.get(30, TimeUnit.SECONDS);
    }

    private int reset(Account a, String password, int tokenNumber) throws Exception {
        assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
        return status(mvc, AuthSupport.resetSubmit(nthToken(mail, a.email(), tokenNumber), password));
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    @Test
    @DisplayName("XFC-30: a reset after the email was verified keeps the original verification time")
    void resetKeepsTheTimeOfAnEarlierVerification() throws Exception {
        // given a verified User
        Account a = account();
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);
        var verifiedAt = rows.verifiedAt(a.email());

        // when a reset happens later
        clock.advance(Duration.ofMinutes(3));
        assertThat(reset(a, NEW_PASSWORD, 1)).isEqualTo(204);

        // then
        assertThat(rows.verifiedAt(a.email())).isEqualTo(verifiedAt);
    }

    @Test
    @DisplayName("PRS-21: independent successful resets keep the time of the first one that verified the email")
    void repeatedResetsKeepTheFirstVerificationTime() throws Exception {
        // given an unverified User whose first reset verifies the email
        Account a = account();
        assertThat(reset(a, NEW_PASSWORD, 1)).isEqualTo(204);
        var verifiedAt = rows.verifiedAt(a.email());
        assertThat(verifiedAt).isNotNull();

        // when a second reset follows later
        clock.advance(Duration.ofMinutes(3));
        assertThat(reset(a, "another new passphrase", 2)).isEqualTo(204);

        // then
        assertThat(rows.verifiedAt(a.email())).isEqualTo(verifiedAt);
    }

    @Test
    @DisplayName("XFC-31: once a reset verified the email, verifying with any code simply succeeds")
    void verifyingAfterAResetSucceeds() throws Exception {
        // given
        Account a = account();
        assertThat(reset(a, NEW_PASSWORD, 1)).isEqualTo(204);

        // when / then even a wrong code is fine, and the resend is refused (XFC-34)
        assertThat(status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode())))).isEqualTo(204);
        assertThat(status(mvc, requestCode(a.tokens()))).isEqualTo(409);
        settleVerificationMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("XFC-33: a resend that completed before the reset does not stop the reset from verifying the email")
    void resendBeforeAResetStillVerifies() throws Exception {
        // given
        Account a = account();
        assertThat(status(mvc, requestCode(a.tokens()))).isEqualTo(202);

        // when
        assertThat(reset(a, NEW_PASSWORD, 1)).isEqualTo(204);

        // then
        assertThat(rows.verifiedAt(a.email())).isNotNull();
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("XFC-32: a wrong attempt racing a reset cannot undo the reset's verified state or password")
    void wrongAttemptRacingAResetKeepsTheVerifiedState() throws Exception {
        // given a wrong attempt held right after it was counted (at the hash comparison)
        Account a = account();
        MethodGate counted = gate(MethodGate.pauseBefore(call -> true));
        doAnswer(counted.answer()).when(verificationCodes).matches(any(), any());
        Future<Integer> wrong = async(() -> status(mvc, verify(a.tokens(), wrongCodeFor(a.firstCode()))));
        counted.awaitParked();

        // when the reset commits meanwhile, then the attempt resumes
        assertThat(reset(a, NEW_PASSWORD, 1)).isEqualTo(204);
        counted.release();

        // then the User is still verified with the new password
        assertThat(await(wrong)).isIn(204, 422);
        assertThat(rows.verifiedAt(a.email())).isNotNull();
        assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "XFC-35: a resend that saw an unverified email before a reset committed must not store a new code after it")
    void staleResendAfterAResetIsRefused() throws Exception {
        // given a resend held right after it read the User as unverified and made its new code
        Account a = account();
        String codeHash = db.verificationCodeHash(a.email());
        assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
        String token = nthToken(mail, a.email(), 1);
        MethodGate readUser = gate(MethodGate.pauseAfter(MethodGate.calledFrom("VerificationCodeService")));
        doAnswer(readUser.answer()).when(verificationCodes).generate();
        Future<Integer> resend = async(() -> status(mvc, requestCode(a.tokens())));
        readUser.awaitParked();

        // when the reset commits (the email is now verified), then the resend goes on
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
        readUser.release();

        // then the resend is refused: no new code was stored or emailed for a verified User
        assertThat(await(resend)).isEqualTo(409);
        assertThat(db.verificationCodeHash(a.email())).isEqualTo(codeHash);
        settleVerificationMails(mail, a.email(), 1);
    }

    @Test
    @DisplayName("XFC-38: a reset and a correct verification racing lose neither the password nor the verified state")
    void resetAndVerificationRaceLoseNothing() throws Exception {
        for (int round = 0; round < 4; round++) {
            // given
            Account a = account();
            assertThat(status(mvc, AuthSupport.resetRequest(a.email()))).isEqualTo(202);
            String token = nthToken(mail, a.email(), 1);

            // when both run at the same moment
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD)),
                    () -> status(mvc, verify(a.tokens(), a.firstCode()))));

            // then both succeed and both effects are there
            assertThat(statuses).as("round %d", round).containsExactly(204, 204);
            assertThat(rows.verifiedAt(a.email())).isNotNull();
            assertThat(login(a.email(), NEW_PASSWORD)).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("XFC-43: concurrent duplicate registrations leave one initial code and send one Verification email")
    void duplicateRegistrationsMakeOneInitialCode() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when six registrations of one address arrive together
        List<Integer> statuses = RaceSupport.raceAll(
                6, () -> status(mvc, AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true)));

        // then one account, one code row, one email (the six losers sent nothing)
        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
        assertThat(rows.count("select count(*) from users where email = ?", email))
                .isEqualTo(1);
        assertThat(rows.codeRows(email)).isEqualTo(1);
        settleVerificationMails(mail, email, 1);
        assertThat(db.verificationAttempts(email)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from email_verification_codes", Integer.class))
                .isEqualTo(1);
    }
}
