package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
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
import org.springframework.test.web.servlet.MockMvc;

/** The Email change flow logs neither the code nor an unmasked address. */
@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class EmailChangeLoggingIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;

    EmailChangeLoggingIT(MockMvc mvc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.mail = mail;
    }

    @Test
    @DisplayName("A log capture of start, a wrong code and the proof holds no code and no email address")
    void noSecretsInLogs(CapturedOutput output) throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();
        mvc.perform(prove(caller, wrongCodeFor(code))).andExpect(status().isUnprocessableContent());
        mvc.perform(prove(caller, code)).andExpect(status().isOk());
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> output.getAll().contains("Email change code email sent")
                        && output.getAll().contains("Email change proof"));

        // then
        assertThat(output.getAll()).doesNotContain(code, email, next);
    }

    @Test
    @DisplayName(
            "A wrong code and a taken address each log the User ID and the outcome, and never the code or the address")
    void failedProofsLogTheirOutcome(CapturedOutput output) throws Exception {
        // given
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(prove(caller, wrongCodeFor(code))).andExpect(status().isUnprocessableContent());
        AuthSupport.register(mvc, next, true);
        mvc.perform(prove(caller, code)).andExpect(status().isConflict());

        // then
        assertThat(output.getAll()).contains("outcome=wrong").contains("outcome=taken");
        assertThat(output.getAll()).doesNotContain(code, next);
    }
}
