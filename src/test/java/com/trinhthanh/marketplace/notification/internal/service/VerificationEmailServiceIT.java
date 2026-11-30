package com.trinhthanh.marketplace.notification.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.user.EmailVerificationRequestedEvent;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The Verification code email of {@code notification} (email-verification-and-reset, ticket 02): delivery is at least
 * once, and a failed send is tried again.
 */
@IntegrationTest
class VerificationEmailServiceIT {

    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final RecordingMailSender mail;
    private final FailedEventPublications failed;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    VerificationEmailServiceIT(
            ApplicationEventPublisher events,
            TransactionTemplate transaction,
            RecordingMailSender mail,
            FailedEventPublications failed,
            JdbcTemplate jdbc,
            TestClock clock) {
        this.events = events;
        this.transaction = transaction;
        this.mail = mail;
        this.failed = failed;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private EmailVerificationRequestedEvent eventFor(String email) {
        return new EmailVerificationRequestedEvent(
                new UserId(UUID.randomUUID()), email, "424242", TestInfrastructure.NOW.plus(Duration.ofMinutes(5)));
    }

    private void publish(EmailVerificationRequestedEvent event) {
        // Listeners run after commit, so the event has to be published inside a transaction.
        transaction.executeWithoutResult(status -> events.publishEvent(event));
    }

    private int incompletePublicationsFor(String email) {
        Integer count = jdbc.queryForObject(
                "select count(*) from platform.event_publication where completion_date is null"
                        + " and serialized_event like ?",
                Integer.class,
                "%" + email + "%");
        return count == null ? 0 : count;
    }

    /** Publications of any state whose event carries the address. */
    private int publicationsFor(String email) {
        Integer count = jdbc.queryForObject(
                "select count(*) from platform.event_publication where serialized_event like ?",
                Integer.class,
                "%" + email + "%");
        return count == null ? 0 : count;
    }

    @Test
    @DisplayName("The same event delivered twice sends two emails holding the same code")
    void duplicateDeliveryRepeatsTheSameCode() {
        // given
        String email = AuthSupport.newEmail();
        EmailVerificationRequestedEvent event = eventFor(email);

        // when
        publish(event);
        publish(event);

        // then
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mail.sentTo(email).size() == 2);
        List<CapturedMail> sent = mail.sentTo(email);
        assertThat(sent).extracting(CapturedMail::verificationCode).containsOnly("424242");
    }

    @Test
    @DisplayName("Once the email is sent, the publication holding the code is deleted")
    void handledPublicationIsDeleted() {
        // given
        String email = AuthSupport.newEmail();

        // when
        publish(eventFor(email));

        // then
        assertThat(mail.awaitTo(email).verificationCode()).isEqualTo("424242");
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> publicationsFor(email) == 0);
    }

    @Test
    @DisplayName("A failed send leaves the publication incomplete, and resubmitting it sends the email")
    void failedSendIsRetried() {
        // given the mail server is down
        String email = AuthSupport.newEmail();
        mail.failSends(true);
        try {
            // when
            publish(eventFor(email));
            Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> incompletePublicationsFor(email) == 1);

            // then nothing was sent, and the publication is still waiting
            assertThat(mail.sentTo(email)).isEmpty();
        } finally {
            mail.failSends(false);
        }

        // when the publication is marked failed (Modulith's staleness check does this, and a restart resubmits it)
        jdbc.update(
                "update platform.event_publication set status = 'FAILED' where completion_date is null"
                        + " and serialized_event like ?",
                "%" + email + "%");
        // and the server is back, a while later (resubmission skips publications younger than its minimum age)
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> publication.getEvent() instanceof EmailVerificationRequestedEvent e
                        && e.email().equals(email)));

        // then
        assertThat(mail.awaitTo(email).verificationCode()).isEqualTo("424242");
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> incompletePublicationsFor(email) == 0);
    }
}
