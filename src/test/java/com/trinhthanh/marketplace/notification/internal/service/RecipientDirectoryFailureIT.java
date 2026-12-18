package com.trinhthanh.marketplace.notification.internal.service;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.notification.internal.repository.RecipientRepository;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.FailCompletion;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Audit tests (verification-reset audit): the Recipient directory listener under concurrent delivery and failure.
 * {@code RecipientDirectoryModuleIT.duplicateDeliveryLeavesOneEntry} and the other module cases are not repeated.
 * Covers RCP-02..09 and VTX-20.
 */
@IntegrationTest
@AutoConfigureMockMvc
class RecipientDirectoryFailureIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final FailedEventPublications failed;
    private final TestClock clock;
    private final JdbcTemplate jdbc;
    private final VerifyResetDb rows;

    @MockitoSpyBean
    RecipientRepository recipients;

    @MockitoSpyBean
    EventPublicationRepository eventPublications;

    RecipientDirectoryFailureIT(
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
        this.rows = new VerifyResetDb(jdbc);
    }

    private void publish(Object event) {
        transaction.executeWithoutResult(status -> events.publishEvent(event));
    }

    private int recipientRows(String email) {
        return rows.count("select count(*) from recipients where email = ?", email);
    }

    @Test
    @DisplayName("RCP-02: the same registration delivered concurrently leaves one entry and no failed publication")
    void concurrentDuplicateDeliveryLeavesOneEntry() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        var event = new UserRegisteredEvent(
                new UserId(UUID.randomUUID()), email, "Concurrent Name", TestInfrastructure.NOW);

        // when five deliveries run at the same moment
        RaceSupport.raceAll(5, () -> {
            publish(event);
            return 0;
        });

        // then
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 0);
        assertThat(recipientRows(email)).isEqualTo(1);
    }

    @Test
    @DisplayName("RCP-03: concurrent registrations of different Users each leave their own entry")
    void concurrentDifferentUsersStayIsolated() throws Exception {
        // given
        List<String> emails = new ArrayList<>();
        List<Callable<Integer>> deliveries = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String email = AuthSupport.newEmail();
            emails.add(email);
            int n = i;
            deliveries.add(() -> {
                publish(new UserRegisteredEvent(
                        new UserId(UUID.randomUUID()), email, "Name " + n, TestInfrastructure.NOW));
                return n;
            });
        }

        // when
        RaceSupport.raceAll(deliveries);

        // then
        for (int i = 0; i < 5; i++) {
            String email = emails.get(i);
            String name = "Name " + i;
            Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> recipientRows(email) == 1);
            assertThat(jdbc.queryForObject("select display_name from recipients where email = ?", String.class, email))
                    .isEqualTo(name);
        }
    }

    @Test
    @DisplayName(
            "RCP-04..08, VTX-20: a Recipient listener that fails leaves no entry and one pending publication, the Verification email still goes out, and a retry fills the entry")
    void failingConsumerLeavesNoPartialStateAndIsRetried() throws Exception {
        // given the Recipient write fails
        doThrow(new DataAccessResourceFailureException("injected"))
                .when(recipients)
                .insertIfAbsent(any(), any(), any(), any());
        String email = AuthSupport.newEmail();

        // when registering
        AuthSupport.register(mvc, email, true);

        // then the registration stands and the other listener is unaffected (RCP-07)
        nthCode(mail, email, 1);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 1);
        assertThat(recipientRows(email)).isZero();

        // when the failure is gone and the publication is retried
        Mockito.reset(recipients);
        jdbc.update(
                "update event_publication set status = 'FAILED' where completion_date is null and serialized_event like ?",
                "%" + email + "%");
        // resubmission skips publications younger than its minimum age, so time moves on (as in
        // VerificationEmailServiceIT)
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> publication.getEvent() instanceof UserRegisteredEvent e
                        && e.email().equals(email)));

        // then the entry has the registered values, and nothing is left pending
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> recipientRows(email) == 1);
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 0);
        assertThat(jdbc.queryForObject("select display_name from recipients where email = ?", String.class, email))
                .isEqualTo("Test User");
    }

    @Test
    @DisplayName(
            "RCP-09: a completion that cannot be recorded leaves the publication pending, and its redelivery ends with exactly one correct entry")
    void failedCompletionIsSafeUnderRedelivery() throws Exception {
        // given the completion of this registration's publication cannot be recorded
        String email = AuthSupport.newEmail();
        var event = new UserRegisteredEvent(
                new UserId(UUID.randomUUID()), email, "Completion Name", TestInfrastructure.NOW);
        FailCompletion.forEventsMentioning(eventPublications, jdbc, email);

        // when it is delivered
        publish(event);

        // then the publication is still pending. (Modulith registers the completion inside the listener's own
        // transaction, so the entry is rolled back with it: whether it is 0 or 1 here is not asserted, only that a
        // redelivery ends in exactly one correct entry.)
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 1);

        // when the failure is gone and the pending publication is redelivered
        Mockito.reset(eventPublications);
        jdbc.update(
                "update event_publication set status = 'FAILED' where completion_date is null and serialized_event like ?",
                "%" + email + "%");
        clock.advance(Duration.ofHours(1));
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ZERO)
                .withFilter(publication -> publication.getEvent() instanceof UserRegisteredEvent e
                        && e.email().equals(email)));

        // then it completes, and the directory still has the one entry with the same values
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> rows.incompletePublicationsLike(email) == 0);
        assertThat(recipientRows(email)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select display_name from recipients where email = ?", String.class, email))
                .isEqualTo("Completion Name");
    }
}
