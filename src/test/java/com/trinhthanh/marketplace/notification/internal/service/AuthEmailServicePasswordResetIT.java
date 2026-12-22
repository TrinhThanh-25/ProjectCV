package com.trinhthanh.marketplace.notification.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The Reset link email of {@code notification} (email-verification-and-reset, ticket 04): delivery is at least once,
 * so the listener may see one event twice (testing.md#required-tests).
 */
@IntegrationTest
class AuthEmailServicePasswordResetIT {

    private static final String TOKEN = "duplicate-delivery-token";

    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final RecordingMailSender mail;
    private final JdbcTemplate jdbc;

    AuthEmailServicePasswordResetIT(
            ApplicationEventPublisher events,
            TransactionTemplate transaction,
            RecordingMailSender mail,
            JdbcTemplate jdbc) {
        this.events = events;
        this.transaction = transaction;
        this.mail = mail;
        this.jdbc = jdbc;
    }

    private PasswordResetRequestedEvent eventFor(String email) {
        return new PasswordResetRequestedEvent(
                new UserId(UUID.randomUUID()), email, TOKEN, TestInfrastructure.NOW.plus(Duration.ofMinutes(30)));
    }

    /** Publications of any state whose event carries the address. */
    private int publicationsFor(String email) {
        Integer count = jdbc.queryForObject(
                "select count(*) from event_publication where serialized_event like ?",
                Integer.class,
                "%" + email + "%");
        return count == null ? 0 : count;
    }

    private void publish(PasswordResetRequestedEvent event) {
        // Listeners run after commit, so the event has to be published inside a transaction.
        transaction.executeWithoutResult(status -> events.publishEvent(event));
    }

    @Test
    @DisplayName("The same event delivered twice sends two emails holding the same Reset link")
    void duplicateDeliveryRepeatsTheSameLink() {
        // given
        String email = AuthSupport.newEmail();
        PasswordResetRequestedEvent event = eventFor(email);

        // when
        publish(event);
        publish(event);

        // then
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mail.sentTo(email).size() == 2);
        List<CapturedMail> sent = mail.sentTo(email);
        assertThat(sent).extracting(CapturedMail::resetToken).containsOnly(TOKEN);
    }

    @Test
    @DisplayName("Once the email is sent, the publication holding the token is deleted")
    void handledPublicationIsDeleted() {
        // given
        String email = AuthSupport.newEmail();

        // when
        publish(eventFor(email));

        // then
        assertThat(mail.awaitTo(email).resetToken()).isEqualTo(TOKEN);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> publicationsFor(email) == 0);
    }
}
