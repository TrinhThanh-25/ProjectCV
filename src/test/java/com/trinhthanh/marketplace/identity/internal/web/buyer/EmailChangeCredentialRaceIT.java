package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate;
import com.trinhthanh.marketplace.testsupport.PasswordCheckGate.Pause;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, EMC-20/21/22/27 and GSI-46 (P0): an Email change start verifies the current password, then a
 * competing request replaces that credential before the Pending email is written. The start is parked right after its
 * password check (a spy on {@code PasswordEncoder} that only waits), the competing request commits, then the start
 * resumes. The credential the start verified is gone, so it must not leave a Pending email behind (a Password reset
 * clears it: profile spec story 22; an obsolete credential must not authorise a sensitive operation: brief 12.2).
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeCredentialRaceIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    @MockitoSpyBean
    PasswordEncoder encoder;

    private PasswordCheckGate gate;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    EmailChangeCredentialRaceIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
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

    private Future<Integer> startParkedAfterPasswordCheck(Tokens caller, String target, Pause[] parked)
            throws Exception {
        parked[0] = gate.arm(AuthSupport.PASSWORD);
        Future<Integer> start = pool.submit(() -> status(mvc, start(caller, target, AuthSupport.PASSWORD)));
        parked[0].awaitParked();
        return start;
    }

    private void assertStaleStartLeftNothing(String email, String target, int startStatus) {
        assertThat(startStatus)
                .as("the start that verified a replaced credential")
                .isNotEqualTo(202);
        assertThat(db.emailChangeRows(email)).as("pending email rows").isZero();
        assertThat(mail.sentTo(target)).as("code mailed to the new address").isEmpty();
    }

    @Test
    @DisplayName("EMC-20/27: a start verified against the old password, then a committed password change, is refused")
    void startVerifiedBeforeAPasswordChangeIsRefused() throws Exception {
        // given a start parked right after it verified the current password
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Pause[] parked = new Pause[1];
        Future<Integer> staleStart = startParkedAfterPasswordCheck(caller, target, parked);

        // when the password change commits, then the start resumes
        assertThat(status(
                        mvc,
                        post("/api/v1/me/password")
                                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, NEW_PASSWORD))))
                .isEqualTo(204);
        parked[0].release();

        // then the obsolete credential did not authorise the start
        assertStaleStartLeftNothing(email, target, staleStart.get(30, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("EMC-21: a start verified against the old password, then a committed Password reset, leaves no row")
    void startVerifiedBeforeAResetLeavesNoPendingEmail() throws Exception {
        // given a start parked right after its password check, and a Reset link for the User
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String token = nthToken(mail, email, 1);
        Pause[] parked = new Pause[1];
        Future<Integer> staleStart = startParkedAfterPasswordCheck(caller, target, parked);

        // when the reset commits (it clears the Pending email and replaces the password), then the start resumes
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
        parked[0].release();

        // then the start did not write a Pending email after the reset cleared it
        assertStaleStartLeftNothing(email, target, staleStart.get(30, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("EMC-22/GSI-46: a start verified against the old password, then a Google takeover, leaves no row")
    void startVerifiedBeforeAGoogleTakeoverLeavesNoPendingEmail() throws Exception {
        // given an unverified User with a password, and a start parked right after its password check
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Pause[] parked = new Pause[1];
        Future<Integer> staleStart = startParkedAfterPasswordCheck(caller, target, parked);

        // when the rightful owner signs in with Google (the takeover clears the password), then the start resumes
        String idToken = TestGoogleIdToken.token().email(email).build();
        assertThat(status(
                        mvc,
                        AuthSupport.client(post("/api/v1/auth/google"), true)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"idToken":"%s"}""".formatted(idToken))))
                .isEqualTo(200);
        parked[0].release();

        // then the first registrant's start did not survive the takeover
        assertStaleStartLeftNothing(email, target, staleStart.get(30, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName(
            "EMC-25: a wrong-password start parked after its check, then a password change, counts as a failure (decided)")
    void wrongPasswordStartRacingAPasswordChange() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Pause[] parked = new Pause[1];
        parked[0] = gate.arm("not the password");
        Future<Integer> wrongStart =
                pool.submit(() -> status(mvc, start(caller, AuthSupport.newEmail(), "not the password")));
        parked[0].awaitParked();

        assertThat(status(
                        mvc,
                        post("/api/v1/me/password")
                                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, NEW_PASSWORD))))
                .isEqualTo(204);
        parked[0].release();

        assertThat(wrongStart.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);
        assertThat(db.failedLogins(email))
                .as("a failure is counted like any other (decided 2026-12-19)")
                .isEqualTo(1);
        assertThat(db.emailChangeRows(email)).isZero();
    }

    @Test
    @DisplayName(
            "EMC-24: a wrong-password start parked after its check, then a Password reset, counts as a failure (decided)")
    void wrongPasswordStartRacingAReset() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String token = nthToken(mail, email, 1);
        Pause[] parked = new Pause[1];
        parked[0] = gate.arm("not the password");
        Future<Integer> wrongStart =
                pool.submit(() -> status(mvc, start(caller, AuthSupport.newEmail(), "not the password")));
        parked[0].awaitParked();

        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
        parked[0].release();

        assertThat(wrongStart.get(30, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(400);
        assertThat(db.failedLogins(email))
                .as("a failure is counted like any other (decided 2026-12-19)")
                .isEqualTo(1);
    }
}
