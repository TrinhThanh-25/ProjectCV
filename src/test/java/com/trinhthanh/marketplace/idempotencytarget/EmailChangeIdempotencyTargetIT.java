package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.time.Duration;
import java.util.List;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Idempotency-Key target, Email change (EMC-65..68, 70..74, 76; EMC-72 is the counter check of EMC-70/71). Email
 * change is not on the key list of concurrency.md, and there is no ADR conflict: MISSING_CAPABILITY.
 */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeIdempotencyTargetIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    EmailChangeIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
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
        MockHttpServletRequestBuilder request = key(start(t, target, AuthSupport.PASSWORD), "emc65");
        MockHttpServletResponse first = send(mvc, request);
        String hash = db.emailChangeCodeHash(email);
        MockHttpServletResponse second = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(202);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(db.emailChangeCodeHash(email)).as("the stored code").isEqualTo(hash);
        assertOneMailTo(target);
    }

    @Test
    @DisplayName("EMC-67: concurrent same-key starts leave one row, one code and one mail")
    void concurrentSameKeyStarts() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        List<MockHttpServletResponse> r = Targets.together(mvc, key(start(t, target, AuthSupport.PASSWORD), "emc67"));
        assertThat(seen(r.get(1))).isEqualTo(seen(r.get(0)));
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
        assertOneMailTo(target);
    }

    @Test
    @DisplayName("EMC-66/74: a same-key proof sent twice answers 200 both times and switches the email once")
    void sameKeyProof() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        int before = registrationMails(email);
        assertThat(send(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        MockHttpServletRequestBuilder request = key(prove(t, code), "emc66");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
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
        assertThat(send(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        List<MockHttpServletResponse> r = Targets.together(mvc, key(prove(t, code), "emc68"));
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
        MockHttpServletRequestBuilder request = key(start(t, AuthSupport.newEmail(), "not the password"), "emc70");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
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
        assertThat(send(mvc, start(t, target, AuthSupport.PASSWORD)).getStatus())
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        MockHttpServletRequestBuilder request = key(prove(t, wrongCodeFor(code)), "emc71");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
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
        MockHttpServletResponse first = send(mvc, key(start(t, a, AuthSupport.PASSWORD), "emc76"));
        assertThat(send(mvc, start(t, b, AuthSupport.PASSWORD)).getStatus()).isEqualTo(202);
        String hash = db.emailChangeCodeHash(email);
        MockHttpServletResponse replay = send(mvc, key(start(t, a, AuthSupport.PASSWORD), "emc76"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(b);
        assertThat(db.emailChangeCodeHash(email)).isEqualTo(hash);
        assertOneMailTo(a);
    }
}
