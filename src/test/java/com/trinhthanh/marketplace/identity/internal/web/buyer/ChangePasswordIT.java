package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Change password (issue 04). */
@IntegrationTest
@AutoConfigureMockMvc
class ChangePasswordIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;

    ChangePasswordIT(MockMvc mvc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.mail = mail;
    }

    private static MockHttpServletRequestBuilder change(Tokens caller, String current, String next) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(current, next));
    }

    private int refreshStatus(Tokens tokens) throws Exception {
        return mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("A change signs every other Session out, keeps the current one working, and swaps the password")
    void changePassword() throws Exception {
        // given two sign-ins
        String email = AuthSupport.newEmail();
        Tokens current = AuthSupport.register(mvc, email, true);
        Tokens other = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        mvc.perform(change(current, AuthSupport.PASSWORD, NEW_PASSWORD))
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        // then the other Session's refresh token fails and the current one still refreshes
        assertThat(refreshStatus(other)).isEqualTo(401);
        assertThat(refreshStatus(current)).isEqualTo(200);
        // and only the new password logs in
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isUnauthorized());
        mvc.perform(AuthSupport.loginRequest(email, NEW_PASSWORD, true)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("A change leaves an open Email verification code working: it proves the current email")
    void passwordChangeKeepsEmailVerificationCode() throws Exception {
        // given a registered User whose first Verification code is still open
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = VerifyResetSupport.nthCode(mail, email, 1);

        // when the password changes
        mvc.perform(change(caller, AuthSupport.PASSWORD, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then the code still verifies the email
        mvc.perform(VerifyResetSupport.verify(caller, code)).andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("A wrong current password is 422 IDENTITY_CURRENT_PASSWORD_INCORRECT, and changes nothing")
    void wrongCurrentPassword() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when / then
        mvc.perform(change(caller, "not the current one", NEW_PASSWORD))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_CURRENT_PASSWORD_INCORRECT"));
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Five wrong current passwords lock login, and a locked account cannot change its password")
    void wrongPasswordsCountTowardsTheLockout() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when five wrong attempts
        for (int i = 0; i < 5; i++) {
            mvc.perform(change(caller, "wrong " + i, NEW_PASSWORD)).andExpect(status().isUnprocessableContent());
        }

        // then login is locked
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().is(423))
                .andExpect(jsonPath("$.code").value("IDENTITY_LOGIN_LOCKED"));
        // and so is change password, even with the right current password
        mvc.perform(change(caller, AuthSupport.PASSWORD, NEW_PASSWORD))
                .andExpect(status().is(423))
                .andExpect(jsonPath("$.code").value("IDENTITY_LOGIN_LOCKED"))
                .andExpect(header().string("Retry-After", "900"));
    }

    @Test
    @DisplayName("The new password must be 8 to 128 characters, and the endpoint needs an access token")
    void validationAndAuthentication() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(change(caller, AuthSupport.PASSWORD, "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post("/api/v1/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
