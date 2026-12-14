package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Password reset through the API with captured mail (email-verification-and-reset, ticket 04). The Reset link is read
 * out of the email, the way a User would.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordResetIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final TestClock clock;
    private final IdentityDb db;

    PasswordResetIT(MockMvc mvc, RecordingMailSender mail, TestClock clock, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
    }

    private static boolean isResetMail(CapturedMail m) {
        return m.text() != null && m.text().contains("/reset-password?token=");
    }

    /** Asks for a Reset link, and returns the token from the email that arrives. Gets the newest such email. */
    private String requestToken(String email) throws Exception {
        int before = (int)
                mail.sentTo(email).stream().filter(PasswordResetIT::isResetMail).count();
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        return mail.awaitTo(
                        email,
                        m -> isResetMail(m)
                                && mail.sentTo(email).stream()
                                                .filter(PasswordResetIT::isResetMail)
                                                .toList()
                                                .indexOf(m)
                                        >= before)
                .resetToken();
    }

    private void expectInvalidToken(String token) throws Exception {
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITY_RESET_TOKEN_INVALID"));
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("After a reset the new password signs in, the old one does not, and no tokens are issued")
    void newPasswordWorks() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD))
                .andExpect(status().isNoContent())
                .andExpect(result ->
                        assertThat(result.getResponse().getContentAsString()).isEmpty());

        // then
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(200);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(401);
    }

    @Test
    @DisplayName("Reusing the old password as the new one is allowed")
    void oldPasswordMayBeReused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);

        // when / then
        mvc.perform(AuthSupport.resetSubmit(token, AuthSupport.PASSWORD)).andExpect(status().isNoContent());
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("A reset signs every device out: old refresh tokens fail")
    void oldRefreshTokensFail() throws Exception {
        // given two signed-in devices
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        String token = requestToken(email);

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        mvc.perform(AuthSupport.mobileRefresh(first.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTITY_REFRESH_TOKEN_INVALID"));
        mvc.perform(AuthSupport.mobileRefresh(second.refreshToken())).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("The token works once: submitting it again is 422 IDENTITY_RESET_TOKEN_INVALID")
    void tokenWorksOnce() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // when / then
        expectInvalidToken(token);
    }

    @Test
    @DisplayName("After 30 minutes the token is invalid")
    void tokenExpires() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);

        // when
        clock.advance(Duration.ofMinutes(30).plusSeconds(1));

        // then
        expectInvalidToken(token);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("Just inside 30 minutes the token still works")
    void tokenWorksUntilItExpires() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);

        // when
        clock.advance(Duration.ofMinutes(29));

        // then
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("A newer request makes the older link invalid")
    void onlyTheNewestLinkWorks() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String older = requestToken(email);

        // when
        String newer = requestToken(email);

        // then
        assertThat(newer).isNotEqualTo(older);
        expectInvalidToken(older);
        mvc.perform(AuthSupport.resetSubmit(newer, NEW_PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("An unknown token is 422 IDENTITY_RESET_TOKEN_INVALID, the same answer as an expired one")
    void unknownToken() throws Exception {
        // when / then
        expectInvalidToken("not-a-token-that-was-ever-sent");
    }

    @Test
    @DisplayName("A locked account can reset, and then sign in")
    void resetLiftsTheLockout() throws Exception {
        // given a locked account
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 5; i++) {
            assertThat(loginStatus(email, "this is not the password")).isEqualTo(401);
        }
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(423);
        String token = requestToken(email);

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        assertThat(db.lockedUntil(email)).isNull();
        assertThat(db.failedLogins(email)).isZero();
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("An unverified User is verified after a reset")
    void resetVerifiesTheEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        assertThat(db.emailVerified(email)).isFalse();
        String token = requestToken(email);

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        assertThat(db.emailVerified(email)).isTrue();
    }

    @Test
    @DisplayName("Unknown and known emails get identical responses, and only the known one gets an email")
    void noAccountEnumeration() throws Exception {
        // given
        String known = AuthSupport.newEmail();
        String unknown = AuthSupport.newEmail();
        AuthSupport.register(mvc, known, true);

        // when
        var forKnown = mvc.perform(AuthSupport.resetRequest(known)).andReturn().getResponse();
        var forUnknown =
                mvc.perform(AuthSupport.resetRequest(unknown)).andReturn().getResponse();

        // then
        assertThat(forUnknown.getStatus()).isEqualTo(202).isEqualTo(forKnown.getStatus());
        assertThat(forUnknown.getContentAsString()).isEqualTo(forKnown.getContentAsString());
        assertThat(forUnknown.getHeaderNames()).containsExactlyInAnyOrderElementsOf(forKnown.getHeaderNames());
        mail.awaitTo(known, PasswordResetIT::isResetMail);
        assertThat(mail.sentTo(unknown)).isEmpty();
    }

    @Test
    @DisplayName("The email is normalised as at register: spaces and capitals are ignored")
    void emailIsNormalised() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(AuthSupport.resetRequest("  " + email.toUpperCase(java.util.Locale.ROOT) + " "))
                .andExpect(status().isAccepted());

        // then
        assertThat(mail.awaitTo(email, PasswordResetIT::isResetMail).resetToken())
                .isNotBlank();
    }

    @Test
    @DisplayName("The reset email is in Vietnamese, carries the link in both parts, and the same token in each")
    void emailContent() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());

        // then
        CapturedMail reset = mail.awaitTo(email, PasswordResetIT::isResetMail);
        assertThat(reset.from()).isEqualTo("no-reply@marketplace.test");
        assertThat(reset.resetLink()).startsWith("http://localhost:3000/reset-password?token=");
        assertThat(reset.resetTokenInHtml()).isEqualTo(reset.resetToken());
        assertThat(reset.text()).contains("30 phút");
        assertThat(reset.subject()).contains("mật khẩu");
    }

    @Test
    @DisplayName("A new password outside 8 to 128 characters is 400 VALIDATION_FAILED and the token stays usable")
    void newPasswordRules() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String token = requestToken(email);

        // when / then
        mvc.perform(AuthSupport.resetSubmit(token, "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(AuthSupport.resetSubmit(token, "x".repeat(129))).andExpect(status().isBadRequest());
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Only a hash of the token is stored")
    void tokenIsStoredHashed() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        String token = requestToken(email);

        // then
        assertThat(db.resetTokenHash(email))
                .hasSize(64)
                .isNotEqualTo(token)
                .isEqualTo(java.util.HexFormat.of()
                        .formatHex(java.security.MessageDigest.getInstance("SHA-256")
                                .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
    }

    @Test
    @DisplayName("The stored Reset link's primary key is a UUIDv7 (persistence.md)")
    void tokenIdIsUuidV7() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        requestToken(email);

        // then
        assertThat(db.resetTokenId(email).version()).isEqualTo(7);
    }
}
