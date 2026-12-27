package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.me;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The lifecycle of a Pending email: a newer start replaces it, and an address taken meanwhile ends it. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeLifecycleIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeLifecycleIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName(
            "A second start replaces the first: the first code is refused (422) and the second switches to the second address")
    void secondStartReplacesTheFirst() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String first = AuthSupport.newEmail();
        String second = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, first, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String firstCode = mail.awaitTo(first).verificationCode();

        // when
        mvc.perform(start(caller, second, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String secondCode = mail.awaitTo(second).verificationCode();

        // then
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
        mvc.perform(me(caller)).andExpect(jsonPath("$.pendingEmail").value(second));
        // the first code is a wrong guess against the new row (unless the two happen to be equal)
        if (!firstCode.equals(secondCode)) {
            mvc.perform(prove(caller, firstCode)).andExpect(status().isUnprocessableContent());
        }
        mvc.perform(prove(caller, secondCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second));
    }

    @Test
    @DisplayName(
            "An address taken before the proof is 409 IDENTITY_EMAIL_TAKEN, the Pending email is dropped, the email stays")
    void addressTakenBeforeProofIsRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String address = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, address, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(address).verificationCode();
        AuthSupport.register(mvc, address, true);

        // when / then
        mvc.perform(prove(caller, code))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_TAKEN"));
        mvc.perform(me(caller))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.pendingEmail").doesNotExist());
        assertThat(db.emailChangeRows(email)).isZero();
    }
}
