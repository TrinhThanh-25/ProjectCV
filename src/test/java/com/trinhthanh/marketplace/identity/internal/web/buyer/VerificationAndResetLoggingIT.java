package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Codes, tokens and addresses stay out of the logs through the whole flow, including a listener whose send fails
 * (email-verification-and-reset, story 37).
 */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class VerificationAndResetLoggingIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;

    VerificationAndResetLoggingIT(MockMvc mvc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.mail = mail;
    }

    private void verify(Tokens caller, String code) throws Exception {
        mvc.perform(post("/api/v1/me/email-verification")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}""".formatted(code)));
    }

    private static boolean isResetMail(CapturedMail m) {
        return m.text() != null && m.text().contains("/reset-password?token=");
    }

    @Test
    @DisplayName("A log capture of verify, reset and a failed send holds no code, token or email address")
    void noSecretsInLogs(CapturedOutput output) throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();

        // when a wrong and then the right code are typed
        verify(caller, code.equals("000000") ? "111111" : "000000");
        verify(caller, code);
        // and a Reset link is asked for and used
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String token =
                mail.awaitTo(email, VerificationAndResetLoggingIT::isResetMail).resetToken();
        mvc.perform(AuthSupport.resetSubmit(token, "a brand new passphrase")).andExpect(status().isNoContent());
        // and the next send fails, with an error that names the address
        mail.failSends(true);
        try {
            mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
            Awaitility.await()
                    .atMost(Duration.ofSeconds(10))
                    .until(() -> output.getAll().contains("The email could not be sent"));
        } finally {
            mail.failSends(false);
        }

        // then
        assertThat(output.getAll()).doesNotContain(code, token, email);
    }
}
