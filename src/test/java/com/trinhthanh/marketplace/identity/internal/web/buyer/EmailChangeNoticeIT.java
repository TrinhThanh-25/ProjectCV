package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** What follows an Email change: the notice to the old address, and what the switch leaves alone (ticket 05). */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeNoticeIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    EmailChangeNoticeIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private String sessionsOf(Tokens caller) throws Exception {
        return mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, caller.bearer()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("The old address gets a Vietnamese notice with no code, no undo link and no unmasked new address")
    void oldAddressGetsTheNotice() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mail.awaitTo(email);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(prove(caller, code)).andExpect(status().isOk());

        // then
        CapturedMail notice = mail.awaitTo(email, m -> m.subject().contains("đổi"));
        assertThat(notice.html()).isNotBlank();
        assertThat(notice.text()).isNotBlank().doesNotContain(code).doesNotContain(next);
        assertThat(notice.html()).doesNotContain(code).doesNotContain(next).doesNotContain("http");
        assertThat(notice.text()).doesNotContain("http");
        assertThat(mail.sentTo(next)).hasSize(1); // the code email only: the notice goes to the old address alone
    }

    @Test
    @DisplayName("A refresh token from before the switch still refreshes, and the sessions list is unchanged")
    void refreshTokenSurvivesTheSwitch() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        String before = sessionsOf(first);
        mvc.perform(start(first, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(prove(first, code)).andExpect(status().isOk());

        // then
        mvc.perform(AuthSupport.mobileRefresh(second.refreshToken())).andExpect(status().isOk());
        assertThat(sessionsOf(first)).isEqualTo(before);
    }

    @Test
    @DisplayName("A Google User who changes email signs in again with the same sub: same User, same Linked account")
    void googleLinkSurvivesTheSwitch() throws Exception {
        // given a Google-created User with a password set by a Password reset
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        String email = token.email();
        signInWithGoogle(token);
        String userId = db.userId(email);
        String password = "a brand new passphrase";
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String resetToken = mail.awaitTo(
                        email, m -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();
        mvc.perform(AuthSupport.resetSubmit(resetToken, password)).andExpect(status().isNoContent());
        Tokens caller = AuthSupport.tokensOf(
                mvc.perform(AuthSupport.loginRequest(email, password, true))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse(),
                true);
        List<Map<String, @Nullable Object>> linkBefore = linkOf(userId);
        String next = AuthSupport.newEmail();
        mvc.perform(start(caller, next, password)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // when
        mvc.perform(prove(caller, code)).andExpect(status().isOk());
        signInWithGoogle(token);

        // then
        assertThat(db.userId(next)).isEqualTo(userId);
        assertThat(linkOf(userId)).isEqualTo(linkBefore).hasSize(1);
        assertThat(linkBefore.get(0)).containsEntry("google_sub", token.subject());
    }

    private List<Map<String, @Nullable Object>> linkOf(String userId) {
        return jdbc.queryForList(
                "select user_id::text as user_id, google_sub, created_at from google_accounts where user_id = ?::uuid",
                userId);
    }

    private void signInWithGoogle(TestGoogleIdToken.Builder token) throws Exception {
        mvc.perform(AuthSupport.client(post("/api/v1/auth/google"), true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"idToken":"%s"}""".formatted(token.build())))
                .andExpect(status().isOk());
    }
}
