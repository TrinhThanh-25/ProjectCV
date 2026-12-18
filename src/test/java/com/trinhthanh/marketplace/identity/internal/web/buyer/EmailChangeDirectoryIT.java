package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit P1: what an Email change does to the notification module's Recipient directory and to later
 * mail (NEV-35, NEV-48, NEV-49, NEV-07), seen through HTTP, the {@code recipients} table and the recorded mail.
 */
@IntegrationTest
@AutoConfigureMockMvc
class EmailChangeDirectoryIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    @MockitoSpyBean
    UserRepository users;

    EmailChangeDirectoryIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    @AfterEach
    void clearFaults() {
        Mockito.reset(users);
    }

    private int status(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private String directoryEmail(String userId) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select email from recipients where user_id = ?::uuid", String.class, userId));
    }

    @Test
    @DisplayName(
            "NEV-49/35: a proved Email change reaches the Recipient directory, and a password-reset link then goes to the new address")
    void successfulChangeReachesTheDirectoryAndLaterMail() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        assertThat(status(start(t, target, AuthSupport.PASSWORD))).isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        assertThat(status(prove(t, code))).isEqualTo(200);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> target.equals(directoryEmail(userId)));

        assertThat(status(AuthSupport.resetRequest(target))).isEqualTo(202);
        assertThat(mail.awaitTo(target, VerifyResetSupport::isResetMail)).isNotNull();
    }

    @Test
    @DisplayName("NEV-48: a proof refused with 409 leaves the Recipient directory entry as it was")
    void refusedChangeLeavesTheDirectoryAlone() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> email.equals(directoryEmail(userId)));
        assertThat(status(start(t, target, AuthSupport.PASSWORD))).isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        doThrow(new DataIntegrityViolationException("duplicate key"))
                .when(users)
                .updateEmailVerified(any(), any(), any());
        assertThat(status(prove(t, code))).isEqualTo(409);
        Awaitility.await()
                .during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .until(() -> email.equals(directoryEmail(userId)));
    }

    @Test
    @DisplayName("NEV-07: a start refused for a wrong password sends no mail to the new address")
    void refusedStartSendsNoMail() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String target = AuthSupport.newEmail();
        assertThat(status(start(t, target, "not the password"))).isGreaterThanOrEqualTo(400);
        Awaitility.await()
                .during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .until(() -> mail.sentTo(target).isEmpty());
    }
}
