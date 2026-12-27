package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1: an Email change start or proof racing a second proof (EMC-49, EMC-52). Both interleavings
 * are legal in either order, so the assertions are the invariants: no 5xx, at most one Pending email, the Email is
 * the old one or the proven one, and a correct proof is never lost to a concurrent wrong one.
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeProofRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    EmailChangeProofRaceIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private String emailOf(String userId) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select email from users where id = ?::uuid", String.class, userId));
    }

    @Test
    @DisplayName("EMC-52: a correct proof racing a wrong proof of the same issuance is not lost")
    void correctProofRacingAWrongProof() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        assertThat(mvc.perform(start(t, target, AuthSupport.PASSWORD))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();

        List<Integer> r = RaceSupport.raceAll(List.of(call(prove(t, code)), call(prove(t, wrongCodeFor(code)))));

        assertThat(r.get(0)).as("the correct proof").isEqualTo(200);
        assertThat(r.get(1)).as("the wrong proof").isBetween(400, 499);
        assertThat(emailOf(userId)).isEqualTo(target);
    }

    @Test
    @DisplayName(
            "EMC-49: a start for another address racing a proof leaves one Pending email and the old or proven Email")
    void startRacingAProof() throws Exception {
        String email = AuthSupport.newEmail();
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        assertThat(mvc.perform(start(t, a, AuthSupport.PASSWORD))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(a).verificationCode();

        List<Integer> r = RaceSupport.raceAll(List.of(call(prove(t, code)), call(start(t, b, AuthSupport.PASSWORD))));

        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(emailOf(userId)).isIn(email, a);
        assertThat(jdbc.queryForObject("select count(*) from users where email in (?, ?)", Integer.class, email, a))
                .isEqualTo(1);
        assertThat(db.emailChangeRows(emailOf(userId))).isLessThanOrEqualTo(1);
    }

    @Test
    @DisplayName(
            "A proof racing a password change: no 5xx, no Pending email left, and the Email is the old or the proven one")
    void proofRacingAPasswordChange() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        assertThat(mvc.perform(start(t, target, AuthSupport.PASSWORD))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        MockHttpServletRequestBuilder change = post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"a brand new passphrase"}""".formatted(AuthSupport.PASSWORD));

        List<Integer> r = RaceSupport.raceAll(List.of(call(prove(t, code)), call(change)));

        assertThat(r.get(1)).as("the password change").isEqualTo(204);
        assertThat(r.get(0)).as("the proof").isIn(200, 422);
        assertThat(emailOf(userId)).isEqualTo(r.get(0) == 200 ? target : email);
        assertThat(jdbc.queryForObject(
                        "select count(*) from email_change_codes where user_id = ?::uuid", Integer.class, userId))
                .isZero();
    }
}
