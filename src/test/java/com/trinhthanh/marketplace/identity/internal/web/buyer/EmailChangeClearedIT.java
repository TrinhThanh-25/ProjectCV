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
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A Password reset and a Suspension clear the Pending email; a Reinstatement brings nothing back. */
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

    private static boolean isResetMail(CapturedMail m) {
        return m.text() != null && m.text().contains("/reset-password?token=");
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
        String token = mail.awaitTo(email, EmailChangeClearedIT::isResetMail).resetToken();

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
    @DisplayName("A Suspension clears the Pending email, and Reinstatement brings nothing back")
    void suspensionClearsPendingEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(post("/api/v1/admin/users/" + db.userId(email) + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Selling counterfeit goods\"}"))
                .andExpect(status().isNoContent());

        // then the row is gone while suspended
        assertThat(db.emailChangeRows(email)).isZero();

        // and after Reinstatement and a fresh sign-in there is still nothing
        mvc.perform(post("/api/v1/admin/users/" + db.userId(email) + "/reinstate")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNoContent());
        Tokens afresh = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        assertThat(db.emailChangeRows(email)).isZero();
        mvc.perform(me(afresh)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
        mvc.perform(prove(afresh, code))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_VERIFICATION_CODE_EXPIRED"));
    }
}
