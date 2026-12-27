package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.me;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Start and prove an Email change (profile-and-avatar, ticket 03). The code is read from the captured mail. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Starting emails a 6-digit code in Vietnamese, HTML and text, to the new address only")
    void startSendsCodeToPendingAddress() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail().toUpperCase(java.util.Locale.ROOT);
        Tokens caller = AuthSupport.register(mvc, email, true);
        mail.awaitTo(email);

        // when
        mvc.perform(start(caller, " " + next + " ", AuthSupport.PASSWORD))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        // then
        CapturedMail sent = mail.awaitTo(next.toLowerCase(java.util.Locale.ROOT));
        assertThat(sent.subject()).contains("Mã xác minh");
        assertThat(sent.text()).contains("5 phút");
        assertThat(sent.verificationCodeInHtml()).isEqualTo(sent.verificationCode());
        assertThat(mail.sentTo(email)).hasSize(1); // only the registration code
    }

    @Test
    @DisplayName("While an Email change is pending the old email and password still sign in, and /me shows it")
    void oldAddressStillSignsInWhilePending() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());

        // then
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).andExpect(status().isOk());
        mvc.perform(me(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.pendingEmail").value(next));
    }

    @Test
    @DisplayName("A Pending email signs nobody in")
    void pendingAddressCannotSignIn() throws Exception {
        // given
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());

        // when / then
        mvc.perform(AuthSupport.loginRequest(next, AuthSupport.PASSWORD, true)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("The proof switches the email, verifies it, and the new address signs in while the old one does not")
    void proofSwitchesEmailAndVerifies() throws Exception {
        for (boolean verifiedBefore : List.of(true, false)) {
            // given
            String email = AuthSupport.newEmail();
            String next = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            if (verifiedBefore) {
                db.markEmailVerified(email);
            }
            mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
            String code = mail.awaitTo(next).verificationCode();

            // when
            mvc.perform(prove(caller, code))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(next))
                    .andExpect(jsonPath("$.emailVerified").value(true))
                    .andExpect(jsonPath("$.pendingEmail").doesNotExist());

            // then
            mvc.perform(AuthSupport.loginRequest(next, AuthSupport.PASSWORD, true))
                    .andExpect(status().isOk());
            mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                    .andExpect(status().isUnauthorized());
            mvc.perform(me(caller)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
            assertThat(db.emailChangeAttempts(next)).isEqualTo(-1);
            // and the Session that proved it keeps working
            mvc.perform(AuthSupport.mobileRefresh(caller.refreshToken())).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("The stored code is a keyed hash, not the digits")
    void storedCodeIsAHash() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();

        // then
        String stored = db.emailChangeCodeHash(email);
        assertThat(stored).isNotNull().hasSize(64).doesNotContain(code).matches("[0-9a-f]{64}");
    }
}
