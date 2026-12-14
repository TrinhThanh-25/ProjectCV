package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Password reset for a suspended User (admin-user-management, ticket 05). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class PasswordResetSuspendedIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    PasswordResetSuspendedIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    private static boolean isResetMail(CapturedMail m) {
        return m.text() != null && m.text().contains("/reset-password?token=");
    }

    private String requestToken(String email) throws Exception {
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        return mail.awaitTo(email, PasswordResetSuspendedIT::isResetMail).resetToken();
    }

    /** Suspends through the Admin endpoint, as an Admin would. */
    private void suspend(Tokens admin, String email) throws Exception {
        mvc.perform(post("/api/v1/admin/users/" + db.userId(email) + "/suspend")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Selling counterfeit goods\"}"))
                .andExpect(status().isNoContent());
    }

    private void reinstate(Tokens admin, String email) throws Exception {
        mvc.perform(post("/api/v1/admin/users/" + db.userId(email) + "/reinstate")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNoContent());
    }

    private Tokens newAdmin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("A reset request for a suspended User answers like an unknown email and sends no email")
    void requestSendsNothing(ApplicationEvents events) throws Exception {
        // given a suspended User, an unknown email and an active control User
        Tokens admin = newAdmin();
        String suspended = AuthSupport.newEmail();
        String unknown = AuthSupport.newEmail();
        String control = AuthSupport.newEmail();
        AuthSupport.register(mvc, suspended, true);
        AuthSupport.register(mvc, control, true);
        suspend(admin, suspended);

        // when
        var forSuspended =
                mvc.perform(AuthSupport.resetRequest(suspended)).andReturn().getResponse();
        var forUnknown =
                mvc.perform(AuthSupport.resetRequest(unknown)).andReturn().getResponse();
        mvc.perform(AuthSupport.resetRequest(control)).andExpect(status().isAccepted());

        // then the answers are identical, and the control's mail (sent after) arrived while theirs never did
        assertThat(forSuspended.getStatus()).isEqualTo(202).isEqualTo(forUnknown.getStatus());
        assertThat(forSuspended.getContentAsString()).isEqualTo(forUnknown.getContentAsString());
        assertThat(forSuspended.getHeaderNames()).containsExactlyInAnyOrderElementsOf(forUnknown.getHeaderNames());
        mail.awaitTo(control, PasswordResetSuspendedIT::isResetMail);
        assertThat(mail.sentTo(suspended)).noneMatch(PasswordResetSuspendedIT::isResetMail);
        assertThat(db.resetTokenHash(suspended)).isNull();
        assertThat(events.stream(PasswordResetRequestedEvent.class))
                .noneMatch(e -> e.userId().value().toString().equals(db.userId(suspended)))
                .anyMatch(e -> e.userId().value().toString().equals(db.userId(control)));
    }

    @Test
    @DisplayName("A Reset link issued before a Suspension is 403 IDENTITY_ACCOUNT_SUSPENDED and changes nothing")
    void linkRefusedWhileSuspended() throws Exception {
        // given a link, then a Suspension
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);
        suspend(admin, email);

        // when / then
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_ACCOUNT_SUSPENDED"));
        assertThat(db.emailVerified(email)).isFalse();

        // and after Reinstatement the old password still works: nothing was changed
        reinstate(admin, email);
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(401);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("After Reinstatement the same link, still valid, resets the password")
    void linkWorksAfterReinstatement() throws Exception {
        // given a link refused while suspended
        Tokens admin = newAdmin();
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);
        suspend(admin, email);
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isForbidden());

        // when
        reinstate(admin, email);

        // then the refusal did not use the link up
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(200);
    }
}
