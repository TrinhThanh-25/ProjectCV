package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.me;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A Password reset and a password change clear the Pending email. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeClearedIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeClearedIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("A Password reset clears the Pending email: the row is gone and the old code is expired")
    void passwordResetClearsPendingEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String token = mail.awaitTo(email, VerifyResetSupport::isResetMail).resetToken();

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        assertThat(db.emailChangeRows(email)).isZero();
        Tokens afresh = AuthSupport.loginMobile(mvc, email, NEW_PASSWORD);
        mvc.perform(me(afresh)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
        mvc.perform(prove(afresh, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("A password change clears the Pending email: the row is gone and the old code is expired")
    void passwordChangeClearsPendingEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(post("/api/v1/me/password")
                        .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isNoContent());

        // then
        assertThat(db.emailChangeRows(email)).isZero();
        mvc.perform(me(caller)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
        mvc.perform(prove(caller, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
    }
}
