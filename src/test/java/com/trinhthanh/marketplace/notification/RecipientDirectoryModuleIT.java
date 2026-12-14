package com.trinhthanh.marketplace.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.identity.event.UserDisplayNameChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwtKeysInitializer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestConstructor;

/**
 * The Recipient directory of {@code notification} (email-verification-and-reset, ticket 05), tested with only this
 * module bootstrapped. The first module test of the repo, so it sets the pattern.
 */
@ApplicationModuleTest(extraIncludes = {"platform", "identity", "shared"})
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestJwtKeysInitializer.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
// The module test slice leaves out auto-configuration the module needs: the mail sender (replaced by the recording
// one).
@ImportAutoConfiguration(MailSenderAutoConfiguration.class)
@Import(TestInfrastructure.class)
class RecipientDirectoryModuleIT {

    private final JdbcTemplate jdbc;
    private final RecordingMailSender mail;

    RecipientDirectoryModuleIT(JdbcTemplate jdbc, RecordingMailSender mail) {
        this.jdbc = jdbc;
        this.mail = mail;
    }

    private List<Map<String, @Nullable Object>> rowsOf(UserId userId) {
        return jdbc.queryForList("select email, display_name from recipients where user_id = ?", userId.value());
    }

    /** Completed publications are deleted (ADR-0026), so none left for the email means every listener has finished. */
    private void awaitDelivered(String email) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> {
            Integer open = jdbc.queryForObject(
                    "select count(*) from event_publication where serialized_event like ?",
                    Integer.class,
                    "%" + email + "%");
            return open != null && open == 0;
        });
    }

    @Test
    @DisplayName("The same registration delivered twice leaves one entry with its values")
    void duplicateDeliveryLeavesOneEntry(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String email = AuthSupport.newEmail();
        UserRegisteredEvent event = new UserRegisteredEvent(userId, email, "An Nguyen", TestInfrastructure.NOW);

        // when
        scenario.publish(event)
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
        scenario.publish(event)
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
        awaitDelivered(email);

        // then
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("email", email);
            assertThat(row).containsEntry("display_name", "An Nguyen");
        });
    }

    @Test
    @DisplayName("A second registration with other values leaves the entry from the first")
    void laterRegistrationDoesNotOverwriteTheEntry(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String firstEmail = AuthSupport.newEmail();
        register(scenario, userId, firstEmail, "First Name");
        String otherEmail = AuthSupport.newEmail();

        // when
        scenario.publish(new UserRegisteredEvent(userId, otherEmail, "Other Name", TestInfrastructure.NOW))
                .andWaitForStateChange(() -> 0, n -> true)
                .andVerify(n -> {});
        awaitDelivered(otherEmail);

        // then
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("email", firstEmail);
            assertThat(row).containsEntry("display_name", "First Name");
        });
    }

    private void register(Scenario scenario, UserId userId, String email, String name) {
        scenario.publish(new UserRegisteredEvent(userId, email, name, TestInfrastructure.NOW))
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
    }

    @Test
    @DisplayName("Each rename delivered twice leaves one entry with the latest name and the email untouched")
    void displayNameEventDeliveredTwice(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String email = AuthSupport.newEmail();
        register(scenario, userId, email, "Old Name");
        var event = new UserDisplayNameChangedEvent(userId, "Latest Name", TestInfrastructure.NOW);

        // when
        scenario.publish(event)
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1
                                && "Latest Name".equals(rows.get(0).get("display_name")))
                .andVerify(rows -> {});
        scenario.publish(event)
                .andWaitForStateChange(() -> rowsOf(userId), rows -> rows.size() == 1)
                .andVerify(rows -> {});
        awaitDelivered("Latest Name");

        // then
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("display_name", "Latest Name");
            assertThat(row).containsEntry("email", email);
        });
    }

    @Test
    @DisplayName(
            "Each Email change delivered twice leaves one entry with the new email, the name untouched, and sends the notice from the event alone")
    void emailChangedEventDeliveredTwice(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String oldEmail = AuthSupport.newEmail();
        String newEmail = AuthSupport.newEmail();
        register(scenario, userId, oldEmail, "An Nguyen");
        var event = new UserEmailChangedEvent(userId, oldEmail, newEmail, TestInfrastructure.NOW);

        // when
        scenario.publish(event)
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1 && newEmail.equals(rows.get(0).get("email")))
                .andVerify(rows -> {});
        scenario.publish(event)
                .andWaitForStateChange(() -> mail.sentTo(oldEmail), sent -> sent.size() == 2)
                .andVerify(sent -> {});

        // then
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("email", newEmail);
            assertThat(row).containsEntry("display_name", "An Nguyen");
        });
        assertThat(mail.sentTo(oldEmail))
                .allSatisfy(sent -> assertThat(sent.text()).doesNotContain(newEmail));
    }

    @Test
    @DisplayName("A registration redelivered after an Email change and a rename leaves the new email and name")
    void registrationRedeliveredAfterChangesKeepsTheirValues(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String oldEmail = AuthSupport.newEmail();
        String newEmail = AuthSupport.newEmail();
        var registered = new UserRegisteredEvent(userId, oldEmail, "Old Name", TestInfrastructure.NOW);
        register(scenario, userId, oldEmail, "Old Name");
        scenario.publish(new UserEmailChangedEvent(userId, oldEmail, newEmail, TestInfrastructure.NOW))
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1 && newEmail.equals(rows.get(0).get("email")))
                .andVerify(rows -> {});
        scenario.publish(new UserDisplayNameChangedEvent(userId, "New Name", TestInfrastructure.NOW))
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1
                                && "New Name".equals(rows.get(0).get("display_name")))
                .andVerify(rows -> {});

        // when
        scenario.publish(registered).andWaitForStateChange(() -> 0, n -> true).andVerify(n -> {});
        awaitDelivered(oldEmail);

        // then
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("email", newEmail);
            assertThat(row).containsEntry("display_name", "New Name");
        });
    }

    @Test
    @DisplayName("Events for a User with no entry create none, and the notice is still sent")
    void missingEntryIsNotCreated(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String oldEmail = AuthSupport.newEmail();

        // when
        scenario.publish(new UserDisplayNameChangedEvent(userId, "Ghost", TestInfrastructure.NOW))
                .andWaitForStateChange(() -> 0, n -> true)
                .andVerify(n -> {});
        scenario.publish(new UserEmailChangedEvent(userId, oldEmail, AuthSupport.newEmail(), TestInfrastructure.NOW))
                .andWaitForStateChange(() -> mail.sentTo(oldEmail), sent -> sent.size() == 1)
                .andVerify(sent -> {});
        awaitDelivered("Ghost");

        // then
        assertThat(rowsOf(userId)).isEmpty();
    }
}
