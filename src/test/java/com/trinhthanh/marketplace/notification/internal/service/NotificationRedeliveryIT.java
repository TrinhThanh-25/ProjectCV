package com.trinhthanh.marketplace.notification.internal.service;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.resetMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.notification.internal.integration.MailSender;
import com.trinhthanh.marketplace.notification.internal.integration.OutgoingMail;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.FailCompletion;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Audit tests (verification-reset audit): the production Verification and Reset listeners under redelivery, concurrent
 * delivery, an ambiguous SMTP failure and a template failure, with the real templates and mail path. ADR-0026 accepts
 * a repeated email with the same secret, so nothing here asks for exactly-once delivery. Covers NTF-13..23, 33 (NTF-19/20: a failed send and a failed completion).
 * The registry's own retry, ordering and completion behaviour (EVT-P/C/O, EPR) is not repeated.
 */
@IntegrationTest
@AutoConfigureMockMvc
class NotificationRedeliveryIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final FailedEventPublications failed;
    private final TestClock clock;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    @MockitoSpyBean
    MailSender sender;

    @MockitoSpyBean
    MailTemplates templates;

    @MockitoSpyBean
    EventPublicationRepository eventPublications;

    NotificationRedeliveryIT(
            MockMvc mvc,
            RecordingMailSender mail,
            ApplicationEventPublisher events,
            TransactionTemplate transaction,
            FailedEventPublications failed,
            JdbcTemplate jdbc,
            TestClock clock) {
        this.clock = clock;
        this.mvc = mvc;
        this.mail = mail;
        this.events = events;
        this.transaction = transaction;
        this.failed = failed;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    private void publish(Object event) {
        transaction.executeWithoutResult(status -> events.publishEvent(event));
    }

    private UserId userOf(String email) {
        return new UserId(UUID.fromString(db.userId(email)));
    }

    private int recipientRows(String email) {
        return rows.count("select count(*) from recipients where email = ?", email);
    }

    @Test
    @DisplayName("NTF-13/15/16: a Verification event delivered twice more sends the same code and mutates nothing")
    void verificationRedeliveryMutatesNothing() throws Exception {
        // given a registered User whose code was emailed
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = nthCode(mail, email, 1);
        String hash = db.verificationCodeHash(email);
        var expiry = java.util.Objects.requireNonNull(rows.codeExpiry(email));
        var event = new EmailVerificationRequestedEvent(userOf(email), email, code, expiry);

        // when the same event is delivered again, twice
        publish(event);
        publish(event);

        // then two more identical emails, and the code row, the attempts and the verified state are as they were
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> verificationMails(mail, email).size() == 3);
        assertThat(verificationMails(mail, email))
                .extracting(m -> m.verificationCode())
                .containsOnly(code);
        assertThat(db.verificationCodeHash(email)).isEqualTo(hash);
        assertThat(rows.codeExpiry(email)).isEqualTo(expiry);
        assertThat(db.verificationAttempts(email)).isZero();
        assertThat(rows.verifiedAt(email)).isNull();
        assertThat(status(mvc, verify(caller, code))).isEqualTo(204);
    }

    @Test
    @DisplayName("NTF-14/15/16: a Reset event delivered twice more sends the same link and mutates nothing")
    void resetRedeliveryMutatesNothing() throws Exception {
        // given a Reset link that was emailed
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        String token = nthToken(mail, email, 1);
        String hash = db.resetTokenHash(email);
        var expiry = java.util.Objects.requireNonNull(rows.resetExpiry(email));
        int sessions = rows.activeSessions(email);

        // when the same event is delivered again, twice
        var event = new PasswordResetRequestedEvent(userOf(email), email, token, expiry);
        publish(event);
        publish(event);

        // then the token, the password and the Sessions are as they were
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> resetMails(mail, email).size() == 3);
        assertThat(resetMails(mail, email)).extracting(m -> m.resetToken()).containsOnly(token);
        assertThat(db.resetTokenHash(email)).isEqualTo(hash);
        assertThat(rows.resetExpiry(email)).isEqualTo(expiry);
        assertThat(rows.activeSessions(email)).isEqualTo(sessions);
        assertThat(status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)))
                .isEqualTo(200);
        assertThat(status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName("NTF-33: events for different Users delivered at the same moment never mix recipients or secrets")
    void concurrentEventsDoNotMixRecipients() throws Exception {
        // given six Users, each with an event carrying a distinct code and token
        List<String> emails = new ArrayList<>();
        List<Callable<Integer>> deliveries = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String email = AuthSupport.newEmail();
            emails.add(email);
            int n = i;
            deliveries.add(() -> {
                publish(new EmailVerificationRequestedEvent(
                        new UserId(UUID.randomUUID()),
                        email,
                        "10000" + n,
                        com.trinhthanh.marketplace.testsupport.TestInfrastructure.NOW.plus(Duration.ofMinutes(5))));
                publish(new PasswordResetRequestedEvent(
                        new UserId(UUID.randomUUID()),
                        email,
                        "token-" + n,
                        com.trinhthanh.marketplace.testsupport.TestInfrastructure.NOW.plus(Duration.ofMinutes(30))));
                return n;
            });
        }

        // when
        RaceSupport.raceAll(deliveries);

        // then each address got exactly its own code and its own token
        for (int i = 0; i < 6; i++) {
            String email = emails.get(i);
            int n = i;
            Awaitility.await()
                    .atMost(Duration.ofSeconds(10))
                    .until(() -> verificationMails(mail, email).size() == 1
                            && resetMails(mail, email).size() == 1);
            assertThat(verificationMails(mail, email).get(0).verificationCode()).isEqualTo("10000" + n);
            assertThat(resetMails(mail, email).get(0).resetToken()).isEqualTo("token-" + n);
        }
    }

    @Test
    @DisplayName(
            "NTF-19/20: an email the server accepted but the listener then failed on is sent again with the same code")
    void acceptedThenFailedSendIsRepeatedWithTheSameCode() throws Exception {
        // given the first send is accepted by the mail server and then fails locally (a lost acknowledgement)
        AtomicInteger calls = new AtomicInteger();
        doAnswer(call -> {
                    call.callRealMethod();
                    if (calls.incrementAndGet() == 1) {
                        throw new IllegalStateException("acknowledgement lost");
                    }
                    return null;
                })
                .when(sender)
                .send(any(OutgoingMail.class));
        String email = AuthSupport.newEmail();

        // when registering
        AuthSupport.register(mvc, email, true);
        String code = nthCode(mail, email, 1);
        String hash = db.verificationCodeHash(email);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 1);

        // and the publication is retried
        jdbc.update(
                "update event_publication set status = 'FAILED' where completion_date is null and serialized_event like ?",
                "%" + email + "%");
        // resubmission skips publications younger than its minimum age, so time moves on (as in
        // VerificationEmailServiceIT)
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> publication.getEvent() instanceof EmailVerificationRequestedEvent e
                        && e.email().equals(email)));

        // then a second email with the same code arrives (accepted by ADR-0026), and the credential was not regenerated
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> verificationMails(mail, email).size() == 2);
        assertThat(verificationMails(mail, email))
                .extracting(m -> m.verificationCode())
                .containsOnly(code);
        assertThat(db.verificationCodeHash(email)).isEqualTo(hash);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 0);
    }

    @Test
    @DisplayName(
            "NTF-19/20: an email sent and the listener finished, but its completion could not be recorded: it is sent again with the same code")
    void sentButNotCompletedIsRepeatedWithTheSameCode() throws Exception {
        // given the completion of this address's publications cannot be recorded
        String email = AuthSupport.newEmail();
        FailCompletion.forEventsMentioning(eventPublications, jdbc, email);

        // when registering: the email goes out, the publication stays pending
        AuthSupport.register(mvc, email, true);
        String code = nthCode(mail, email, 1);
        String hash = db.verificationCodeHash(email);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) >= 1);

        // and when the failure is gone and the pending publications are redelivered
        org.mockito.Mockito.reset(eventPublications);
        jdbc.update(
                "update event_publication set status = 'FAILED' where completion_date is null and serialized_event like ?",
                "%" + email + "%");
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> switch (publication.getEvent()) {
                    case EmailVerificationRequestedEvent e -> e.email().equals(email);
                    case UserRegisteredEvent e -> e.email().equals(email);
                    default -> false;
                }));

        // then a second email with the same code arrives (accepted by ADR-0026), the credential was not regenerated,
        // and nothing is pending any more
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> verificationMails(mail, email).size() == 2);
        assertThat(verificationMails(mail, email))
                .extracting(m -> m.verificationCode())
                .containsOnly(code);
        assertThat(db.verificationCodeHash(email)).isEqualTo(hash);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 0);
    }

    @Test
    @DisplayName(
            "NTF-22/23: a template failure leaves the Verification publication incomplete, and the registration and Recipient listener finish")
    void templateFailureDoesNotStopTheOtherListeners() throws Exception {
        // given the Verification template cannot be rendered
        doThrow(new IllegalStateException("template broke")).when(templates).render(eq("verification-code"), any());
        String email = AuthSupport.newEmail();

        // when registering
        AuthSupport.register(mvc, email, true);

        // then the registration stands, the Recipient entry appears, no email is sent, and one publication waits for
        // retry
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> recipientRows(email) == 1);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 1);
        assertThat(mail.sentTo(email)).isEmpty();
        assertThat(rows.codeRows(email)).isEqualTo(1);
    }
}
