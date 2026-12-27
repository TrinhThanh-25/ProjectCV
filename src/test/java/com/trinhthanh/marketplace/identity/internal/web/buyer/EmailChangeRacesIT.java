package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1/P2: an Email change racing the expiry cleanup and other writes of the target address
 * (EMC-54/58/60/61). Either order is legal; the assertions are the invariants (no 5xx, one User per email, the fresh
 * row survives, an expired code answers as expired).
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeRacesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;
    private final EmailChangeWriter writer;

    EmailChangeRacesIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail, EmailChangeWriter writer) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
        this.writer = writer;
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> VerifyResetSupport.status(mvc, request);
    }

    private int users(String email) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email));
    }

    @Test
    @DisplayName(
            "EMC-54: a proof of an expired code racing the expiry cleanup answers as expired, never 5xx, and leaves no row")
    void proofRacingCleanup() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        db.insertEmailChangeCode(email, target, TestInfrastructure.NOW.minus(Duration.ofDays(2)));
        List<Object> r = RaceSupport.raceAll(List.<Callable<Object>>of(
                () -> VerifyResetSupport.status(mvc, prove(t, "123456")),
                () -> writer.deleteExpiredBatch(TestInfrastructure.NOW.minus(Duration.ofDays(1)), 100)));
        assertThat((Integer) r.get(0)).isBetween(400, 499);
        assertThat(db.emailChangeRows(email)).isZero();
        assertThat(jdbc.queryForObject("select email from users where email = ?", String.class, email))
                .isEqualTo(email);
    }

    @Test
    @DisplayName("EMC-61: the expiry cleanup racing a newer issuance never removes the fresh row")
    void cleanupRacingANewIssuance() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        db.insertEmailChangeCode(email, AuthSupport.newEmail(), TestInfrastructure.NOW.minus(Duration.ofDays(2)));
        List<Object> r = RaceSupport.raceAll(List.<Callable<Object>>of(
                () -> VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)),
                () -> writer.deleteExpiredBatch(TestInfrastructure.NOW.minus(Duration.ofDays(1)), 100)));
        assertThat((Integer) r.get(0)).isEqualTo(202);
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(target);
    }

    @Test
    @DisplayName("EMC-58: a proof racing a local registration of the target address leaves one User with it")
    void proofRacingRegistration() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        List<Integer> r = RaceSupport.raceAll(
                List.of(call(prove(t, code)), call(AuthSupport.registerRequest(target, AuthSupport.PASSWORD, true))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(users(target)).isEqualTo(1);
    }

    @Test
    @DisplayName("EMC-60: a proof racing another User's start for the same address changes only the prover's email")
    void proofRacingAnotherUsersStart() throws Exception {
        String email = AuthSupport.newEmail();
        String other = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        Tokens o = AuthSupport.register(mvc, other, true);
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        List<Integer> r =
                RaceSupport.raceAll(List.of(call(prove(t, code)), call(start(o, target, AuthSupport.PASSWORD))));
        assertThat(r.get(0)).isEqualTo(200);
        assertThat(r.get(1)).isLessThan(500);
        assertThat(users(target)).isEqualTo(1);
        assertThat(users(other)).isEqualTo(1);
    }
}
