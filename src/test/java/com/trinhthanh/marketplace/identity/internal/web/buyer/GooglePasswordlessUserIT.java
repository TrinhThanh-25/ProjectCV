package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Users who signed up with Google and have no password (google-sign-in, issue 03). */
@IntegrationTest
@AutoConfigureMockMvc
class GooglePasswordlessUserIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;

    GooglePasswordlessUserIT(MockMvc mvc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.mail = mail;
    }

    private Tokens signInWithGoogle(TestGoogleIdToken.Builder token) throws Exception {
        var response = mvc.perform(AuthSupport.client(post("/api/v1/auth/google"), true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"idToken":"%s"}""".formatted(token.build())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        return AuthSupport.tokensOf(response, true);
    }

    private int refreshStatus(Tokens tokens) throws Exception {
        return mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("Change password by a User with no password is 422 and signs nobody out")
    void changePasswordSaysNoPassword() throws Exception {
        // given a Google-only User with two Sessions
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        Tokens first = signInWithGoogle(token);
        Tokens second = signInWithGoogle(token);

        // when
        mvc.perform(post("/api/v1/me/password")
                        .header(HttpHeaders.AUTHORIZATION, first.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"anything at all","newPassword":"%s"}""".formatted(NEW_PASSWORD)))
                // then
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_PASSWORD_NOT_SET"));
        assertThat(refreshStatus(first)).isEqualTo(200);
        assertThat(refreshStatus(second)).isEqualTo(200);
    }

    @Test
    @DisplayName("A Password reset gives a Google-only User a first password, and Google still works")
    void resetSetsFirstPassword() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        signInWithGoogle(token);
        String email = token.email();
        assertThat(mvc.perform(AuthSupport.loginRequest(email, NEW_PASSWORD, true))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(401);

        // when
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String resetToken = mail.awaitTo(
                        email, m -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();
        mvc.perform(AuthSupport.resetSubmit(resetToken, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        mvc.perform(AuthSupport.loginRequest(email, NEW_PASSWORD, true)).andExpect(status().isOk());
        signInWithGoogle(token);
    }
}
