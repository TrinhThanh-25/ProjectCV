package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (verification-reset audit): a normal password change and a Reset link of the same User. Decided policy:
 * a password change invalidates every outstanding Reset link. Covers XFC-12, XFC-14, XFC-16 and XFC-17.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordChangeResetRaceIT {

    private static final String NEW_A = "a brand new passphrase A";
    private static final String NEW_B = "a brand new passphrase B";
    private static final String WRONG = "this is not the password";

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    @MockitoSpyBean
    EmailChangeWriter emailChangeCodes;

    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final java.util.List<MethodGate> gates = new java.util.ArrayList<>();

    PasswordChangeResetRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @AfterEach
    void stopWorkers() {
        gates.forEach(MethodGate::release);
        pool.shutdownNow();
    }

    private static MockHttpServletRequestBuilder change(Tokens caller, String current, String next) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(current, next));
    }

    private int login(String email, String password) throws Exception {
        return status(mvc, AuthSupport.loginRequest(email, password, true));
    }

    private String resetToken(String email) throws Exception {
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        return nthToken(mail, email, 1);
    }

    @Test
    @DisplayName("XFC-12/17: a Reset link issued before a password change is refused after it, and the change stands")
    void resetLinkIsRefusedAfterAPasswordChange() throws Exception {
        // given a Reset link, then the signed-in User changes their password
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        assertThat(status(mvc, change(caller, AuthSupport.PASSWORD, NEW_B))).isEqualTo(204);

        // when the old link is submitted
        int submit = status(mvc, AuthSupport.resetSubmit(token, NEW_A));

        // then it is refused and the changed password is the one that works
        assertThat(submit).isEqualTo(422);
        assertThat(login(email, NEW_B)).isEqualTo(200);
        assertThat(login(email, NEW_A)).isEqualTo(401);
    }

    @Test
    @DisplayName(
            "XFC-12/16: a password change racing a Reset submit that already consumed its link: exactly one wins, no stale overwrite")
    void changeRacingAResetSubmitHasOneWinner() throws Exception {
        // given a reset held after it consumed the link, before it writes the password
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String token = resetToken(email);
        MethodGate gate = MethodGate.pauseBefore(call -> true);
        gates.add(gate);
        doAnswer(gate.answer()).when(emailChangeCodes).discard(any());
        Future<Integer> submit = pool.submit(() -> status(mvc, AuthSupport.resetSubmit(token, NEW_A)));
        gate.awaitParked();

        // when the password change runs meanwhile (it may finish, or wait on a lock), then the reset goes on
        Future<Integer> change = pool.submit(() -> status(mvc, change(caller, AuthSupport.PASSWORD, NEW_B)));
        try {
            change.get(3, TimeUnit.SECONDS);
        } catch (TimeoutException waiting) {
            // it is waiting on the reset: fine, the release below lets both finish
        }
        gate.release();
        int submitStatus = submit.get(30, TimeUnit.SECONDS);
        int changeStatus = change.get(30, TimeUnit.SECONDS);

        // then exactly one of them took effect, and the password is the winner's (not the loser's overwrite)
        boolean submitWon = submitStatus == 204;
        boolean changeWon = changeStatus == 204;
        assertThat(submitWon ^ changeWon)
                .as("reset %s, change %s: both succeeded or both failed", submitStatus, changeStatus)
                .isTrue();
        assertThat(login(email, NEW_A)).isEqualTo(submitWon ? 200 : 401);
        assertThat(login(email, NEW_B)).isEqualTo(changeWon ? 200 : 401);
    }

    @Test
    @DisplayName("XFC-14: failures counted by wrong current passwords on a password change are cleared by a reset")
    void resetClearsFailuresOfPasswordChange() throws Exception {
        // given two wrong current passwords on a password change
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, change(caller, WRONG, NEW_B))).isEqualTo(422);
        assertThat(status(mvc, change(caller, WRONG, NEW_B))).isEqualTo(422);
        assertThat(db.failedLogins(email)).isEqualTo(2);

        // when the User resets their password
        assertThat(status(mvc, AuthSupport.resetSubmit(resetToken(email), NEW_A)))
                .isEqualTo(204);

        // then the count and any lock are gone
        assertThat(db.failedLogins(email)).isZero();
        assertThat(db.lockedUntil(email)).isNull();
    }
}
