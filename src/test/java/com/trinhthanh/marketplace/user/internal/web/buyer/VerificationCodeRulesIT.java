package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Rules for the Verification code: ask for a new one, only the newest works (email-verification-and-reset, ticket 03). */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationCodeRulesIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final JdbcTemplate jdbc;

    VerificationCodeRulesIT(MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
    }

    private static MockHttpServletRequestBuilder verify(Tokens caller, String code) {
        return post("/api/v1/me/email-verification")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}""".formatted(code));
    }

    private static MockHttpServletRequestBuilder requestCode(Tokens caller) {
        return post("/api/v1/me/email-verification/code").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static String wrongCodeFor(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    /** Asks for a new code and returns it from the email, which is the second one to this address. */
    private String askForNewCode(Tokens caller, String email) throws Exception {
        mvc.perform(requestCode(caller)).andExpect(status().isAccepted());
        return mail.awaitTo(email, m -> mail.sentTo(email).indexOf(m) >= 1).verificationCode();
    }

    @Test
    @DisplayName("Asking for a code is 202 with when it expires, and a new email is sent")
    void requestSendsANewCode() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mail.awaitTo(email);

        // when
        mvc.perform(requestCode(caller))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());

        // then
        assertThat(mail.awaitTo(email, m -> mail.sentTo(email).indexOf(m) >= 1).verificationCode())
                .matches("\\d{6}");
    }

    @Test
    @DisplayName("After a new request the old code is expired and the new one works")
    void onlyTheNewestCodeWorks() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String oldCode = mail.awaitTo(email).verificationCode();

        // when
        String newCode = askForNewCode(caller, email);

        // then the old one is replaced, unless the two happen to be equal
        if (!oldCode.equals(newCode)) {
            mvc.perform(verify(caller, oldCode)).andExpect(status().isUnprocessableContent());
        }
        mvc.perform(verify(caller, newCode)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("A new request resets the wrong tries of the earlier code")
    void newCodeStartsWithFreshAttempts() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(verify(caller, wrongCodeFor(code))).andExpect(status().isUnprocessableContent());
        }

        // when
        String newCode = askForNewCode(caller, email);

        // then
        mvc.perform(verify(caller, newCode)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("After 5 wrong tries even the right code is USER_VERIFICATION_CODE_EXPIRED")
    void burnedCodeIsExpired() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(verify(caller, wrongCodeFor(code))).andExpect(status().isUnprocessableContent());
        }

        // when / then
        mvc.perform(verify(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("After 5 minutes the code is expired, and a new one works")
    void expiredCodeCanBeReplaced() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        mvc.perform(verify(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));

        // when
        String newCode = askForNewCode(caller, email);

        // then
        mvc.perform(verify(caller, newCode)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Asking for a code when already verified is 409 USER_EMAIL_ALREADY_VERIFIED, and verifying is 204")
    void alreadyVerified() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(verify(caller, mail.awaitTo(email).verificationCode())).andExpect(status().isNoContent());

        // when / then
        mvc.perform(requestCode(caller))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_EMAIL_ALREADY_VERIFIED"));
        mvc.perform(verify(caller, "123456")).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("When no code was ever sent, a guess is USER_VERIFICATION_CODE_EXPIRED")
    void neverSentCodeIsExpired() throws Exception {
        // given a User whose code row is gone
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mail.awaitTo(email);
        jdbc.update(
                "delete from identity.email_verification_codes where user_id = (select id from identity.users where email = ?)",
                email);

        // when / then
        mvc.perform(verify(caller, "123456"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("USER_VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("Asking for a code needs a signed-in User")
    void needsSignIn() throws Exception {
        // given / when / then
        mvc.perform(post("/api/v1/me/email-verification/code")).andExpect(status().isUnauthorized());
    }
}
