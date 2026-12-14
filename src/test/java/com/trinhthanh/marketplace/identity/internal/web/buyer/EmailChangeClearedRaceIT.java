package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A Suspension or a Password reset released together with a proof: either order leaves a consistent state. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeClearedRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeClearedRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    private static boolean isResetMail(CapturedMail m) {
        return m.text() != null && m.text().contains("/reset-password?token=");
    }

    @RepeatedTest(5)
    @DisplayName(
            "A Suspension against a proof: the row is gone, the User is suspended, and the email matches the proof")
    void suspensionAgainstProof() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();
        String userId = db.userId(email);

        // when
        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(post("/api/v1/admin/users/" + userId + "/suspend")
                                .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Selling counterfeit goods\"}"))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(prove(caller, code)).andReturn().getResponse().getStatus()));

        // then
        assertThat(statuses.get(0)).isEqualTo(204);
        assertThat(db.accountStatus(statusEmail(email, next, statuses.get(1)))).isEqualTo("SUSPENDED");
        assertThat(db.emailChangeRows(statusEmail(email, next, statuses.get(1))))
                .isZero();
        assertThat(statuses.get(1)).isIn(200, 401, 403, 422);
    }

    @RepeatedTest(5)
    @DisplayName("A Password reset against a proof: the row is gone, and the email matches the proof")
    void passwordResetAgainstProof() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        String next = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        mvc.perform(start(caller, next, AuthSupport.PASSWORD)).andExpect(status().isAccepted());
        String code = mail.awaitTo(next).verificationCode();
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String token =
                mail.awaitTo(email, EmailChangeClearedRaceIT::isResetMail).resetToken();

        // when
        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(AuthSupport.resetSubmit(token, "a brand new passphrase"))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(prove(caller, code)).andReturn().getResponse().getStatus()));

        // then
        assertThat(statuses.get(0)).isEqualTo(204);
        assertThat(db.emailChangeRows(statusEmail(email, next, statuses.get(1))))
                .isZero();
        assertThat(statuses.get(1)).isIn(200, 401, 422);
    }

    /** The address the User holds after the proof: the new one if it switched, the old one otherwise. */
    private static String statusEmail(String old, String next, int proofStatus) {
        return proofStatus == 200 ? next : old;
    }
}
