package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Race test for the single-use Reset link (email-verification-and-reset, ticket 04, story 6). A Reset link is consumed
 * by one conditional delete, so however many submits of one token arrive together, exactly one changes the password.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordResetTokenRaceIT {

    private static final int SUBMITS = 8;

    private final MockMvc mvc;
    private final RecordingMailSender mail;

    PasswordResetTokenRaceIT(MockMvc mvc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.mail = mail;
    }

    private record Outcome(int password, int status) {}

    @Test
    @DisplayName("One Reset link submitted several times at the same moment changes the password exactly once")
    void oneTokenSwitchesThePasswordOnce() throws Exception {
        // given a Reset link
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String token = mail.awaitTo(email, m -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();
        AtomicInteger next = new AtomicInteger();

        // when more submits than one are released together, each with its own new password
        List<Outcome> outcomes = RaceSupport.raceAll(SUBMITS, () -> {
            int password = next.getAndIncrement();
            int status = mvc.perform(AuthSupport.resetSubmit(token, passwordOf(password)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            return new Outcome(password, status);
        });

        // then exactly one submit wins, the others are 422, and only the winner's password signs in
        List<Outcome> winners = outcomes.stream().filter(o -> o.status() == 204).toList();
        assertThat(winners).hasSize(1);
        assertThat(outcomes.stream().filter(o -> o.status() == 422)).hasSize(SUBMITS - 1);
        int winner = winners.get(0).password();
        // the winner first, because a success resets the count; one wrong password stays under the Login lockout
        assertThat(loginStatus(email, passwordOf(winner))).isEqualTo(200);
        int loser = (winner + 1) % SUBMITS;
        assertThat(loginStatus(email, passwordOf(loser))).isEqualTo(401);
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private static String passwordOf(int index) {
        return "a brand new passphrase " + index;
    }
}
