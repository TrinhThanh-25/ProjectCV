package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.time.Duration;
import java.util.Objects;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit P1: faults inside an Email change (EMC-80/81/82/83/84/85). A fault is a spy on a repository
 * that throws at the chosen statement; the transaction must roll back as a whole, and a retry after the fault clears
 * must still work. The statements are the ones {@code EmailChangeWriter} issues, so the seam is a real call site.
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeFaultIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    @Autowired
    EmailChangeCodeRepository codes;

    @Autowired
    UserRepository users;

    EmailChangeFaultIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    @AfterEach
    void clearFaults() {
        Mockito.reset(codes);
        Mockito.reset(users);
    }

    private String emailOf(String userId) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select email from users where id = ?::uuid", String.class, userId));
    }

    /** A User with a live Pending email: returns its tokens; the code is mailed to {@code target}. */
    private String pending(Tokens t, String target) throws Exception {
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        return mail.awaitTo(target).verificationCode();
    }

    @Test
    @DisplayName("EMC-80: a fault while storing the Pending email leaves no row and mails no code")
    void faultDuringIssuance() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        doThrow(new IllegalStateException("injected")).when(codes).upsert(any(), any(), any(), any(), any(), any());
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isGreaterThanOrEqualTo(500);
        assertThat(db.emailChangeRows(email)).isZero();
        Awaitility.await()
                .during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .until(() -> mail.sentTo(target).isEmpty());
    }

    @Test
    @DisplayName("EMC-81: a fault while counting a wrong guess leaves the attempt count and the row unchanged")
    void faultDuringTheAttemptUpdate() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String code = pending(t, target);
        doThrow(new IllegalStateException("injected")).when(codes).claimAttempt(any(), anyInt(), any());
        assertThat(VerifyResetSupport.status(mvc, prove(t, wrongCodeFor(code)))).isGreaterThanOrEqualTo(500);
        assertThat(db.emailChangeAttempts(email)).isZero();
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
    }

    private void assertSwitchRolledBack(Tokens t, String email, String target, String code, String userId)
            throws Exception {
        assertThat(VerifyResetSupport.status(mvc, prove(t, code))).isGreaterThanOrEqualTo(500);
        assertThat(emailOf(userId)).as("email after the failed switch").isEqualTo(email);
        assertThat(db.emailChangeRows(email)).as("Pending email row").isEqualTo(1);
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(target);
        Mockito.reset(codes);
        Mockito.reset(users);
        assertThat(VerifyResetSupport.status(mvc, prove(t, code)))
                .as("the retry after the fault")
                .isEqualTo(200);
        assertThat(emailOf(userId)).isEqualTo(target);
    }

    @Test
    @DisplayName(
            "EMC-83/84: a fault during the email update (which also marks it verified) rolls the switch back, and a retry works")
    void faultDuringTheEmailUpdate() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        String code = pending(t, target);
        doThrow(new IllegalStateException("injected")).when(users).updateEmailVerified(any(), any(), any());
        assertSwitchRolledBack(t, email, target, code, userId);
    }

    @Test
    @DisplayName("EMC-85: a fault removing the Pending email rolls the switch back, and a retry works")
    void faultRemovingThePendingRow() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        String code = pending(t, target);
        doThrow(new IllegalStateException("injected")).when(codes).deleteIfUnexpired(any(), any());
        assertSwitchRolledBack(t, email, target, code, userId);
    }

    @Test
    @DisplayName("EMC-82: the address being taken at the update (unique key) is a 409 and the email stays")
    void uniqueViolationAtTheUpdate() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        String code = pending(t, target);
        doThrow(new DataIntegrityViolationException("duplicate key"))
                .when(users)
                .updateEmailVerified(any(), any(), any());
        assertThat(VerifyResetSupport.status(mvc, prove(t, code))).isEqualTo(409);
        assertThat(emailOf(userId)).isEqualTo(email);
    }
}
