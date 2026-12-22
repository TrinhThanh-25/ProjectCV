package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.time.Duration;
import java.util.List;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key replay of the Email change start and proof, with the stored wrong password and wrong code. */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeReplayIdempotencyIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    EmailChangeReplayIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    /** Mail is sent after commit; wait for the first, then show no more arrives. */
    private void assertOneMailTo(String address) {
        assertMailsAfter(address, 0);
    }

    /** {@code before} mails were already sent to the address (a registration's verification mail, say). */
    private void assertMailsAfter(String address, int before) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> mail.sentTo(address).size() > before);
        Awaitility.await()
                .during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .until(() -> mail.sentTo(address).size() == before + 1);
    }

    /** The mails the address got by registering, once they have all been sent. */
    private int registrationMails(String address) {
        mail.awaitTo(address);
        return mail.sentTo(address).size();
    }

    @Test
    @DisplayName("EMC-65/73: a same-key start sent twice answers alike, mails one code and keeps that code")
    void sameKeyStart() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = keyed(start(t, target, AuthSupport.PASSWORD), "emc65");
        MockHttpServletResponse first = response(mvc, request);
        String hash = db.emailChangeCodeHash(email);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(202);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(db.emailChangeCodeHash(email)).as("the stored code").isEqualTo(hash);
        assertOneMailTo(target);
    }

    @Test
    @DisplayName("EMC-66/74: a same-key proof sent twice answers 200 both times and switches the email once")
    void sameKeyProof() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        int before = registrationMails(email);
        assertThat(response(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        MockHttpServletRequestBuilder request = keyed(prove(t, code), "emc66");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertMailsAfter(email, before);
    }

    @Test
    @DisplayName("EMC-68: concurrent same-key proofs answer alike and notify the old address once")
    void concurrentSameKeyProofs() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        int before = registrationMails(email);
        assertThat(response(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        List<MockHttpServletResponse> r = RaceSupport.raceAll(2, () -> response(mvc, keyed(prove(t, code), "emc68")));
        assertThat(seen(r.get(1))).isEqualTo(seen(r.get(0)));
        assertThat(r.get(0).getStatus()).isEqualTo(200);
        assertMailsAfter(email, before);
    }

    @Test
    @DisplayName(
            "EMC-70/72: a same-key start with a wrong password is not stored: the retry is refused alike and counts its own failure")
    void wrongPasswordReplay() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = keyed(start(t, AuthSupport.newEmail(), "not the password"), "emc70");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(seen(second)).isEqualTo(seen(first));
        // the refusal rolled back with its key (concurrency.md: only a 2xx is stored), so each try counts
        assertThat(db.failedLogins(email)).as("failed attempts counted").isEqualTo(2);
    }

    @Test
    @DisplayName("EMC-71/72: a same-key proof with a wrong code replays the refusal and counts one attempt")
    void wrongCodeReplay() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(response(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        MockHttpServletRequestBuilder request = keyed(prove(t, wrongCodeFor(code)), "emc71");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(422);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(db.emailChangeAttempts(email)).as("attempts counted").isEqualTo(1);
    }

    @Test
    @DisplayName("EMC-76: a same-key start replayed after a newer start does not replace the newer code or address")
    void startReplayedAfterANewerStart() throws Exception {
        String email = AuthSupport.newEmail();
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        MockHttpServletResponse first = response(mvc, keyed(start(t, a, AuthSupport.PASSWORD), "emc76"));
        assertThat(response(mvc, start(t, b, AuthSupport.PASSWORD)).getStatus()).isEqualTo(202);
        String hash = db.emailChangeCodeHash(email);
        MockHttpServletResponse replay = response(mvc, keyed(start(t, a, AuthSupport.PASSWORD), "emc76"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(b);
        assertThat(db.emailChangeCodeHash(email)).isEqualTo(hash);
        assertOneMailTo(a);
    }

    @Test
    @DisplayName("A keyed proof of an address taken since the start answers 409 and leaves no Pending email")
    void keyedProofOfATakenAddressIs409() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(response(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        AuthSupport.register(mvc, target, true);
        MockHttpServletResponse answer = response(mvc, keyed(prove(t, code), "emc-taken"));
        assertThat(answer.getStatus()).isEqualTo(409);
        assertThat(answer.getContentAsString()).contains("IDENTITY_EMAIL_TAKEN");
        assertThat(db.emailChangeRows(email)).as("Pending email rows").isZero();
    }

    @Test
    @DisplayName("The same key with another code is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void sameKeyOtherCodeIs422() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(response(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        assertThat(response(mvc, keyed(prove(t, wrongCodeFor(code)), "emc-mismatch"))
                        .getStatus())
                .isEqualTo(422);
        MockHttpServletResponse other = response(mvc, keyed(prove(t, code), "emc-mismatch"));
        assertThat(other.getStatus()).isEqualTo(422);
        assertThat(other.getContentAsString()).contains("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
    }
}
