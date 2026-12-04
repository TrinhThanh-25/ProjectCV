package com.trinhthanh.marketplace.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwtKeysInitializer;
import com.trinhthanh.marketplace.user.UserRegisteredEvent;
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
@ApplicationModuleTest(extraIncludes = "platform")
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestJwtKeysInitializer.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
// The module test slice leaves out auto-configuration the module needs: the mail sender (replaced by the recording
// one).
@ImportAutoConfiguration(MailSenderAutoConfiguration.class)
@Import(TestInfrastructure.class)
class RecipientDirectoryModuleIT {

    private final JdbcTemplate jdbc;

    RecipientDirectoryModuleIT(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private List<Map<String, @Nullable Object>> rowsOf(UserId userId) {
        return jdbc.queryForList(
                "select email, display_name from notification.recipients where user_id = ?", userId.value());
    }

    /** Completed publications are deleted (ADR-0026), so none left for the email means every listener has finished. */
    private void awaitDelivered(String email) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> {
            Integer open = jdbc.queryForObject(
                    "select count(*) from platform.event_publication where serialized_event like ?",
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
    @DisplayName("A second delivery with newer values updates the entry")
    void laterDeliveryUpdatesTheEntry(Scenario scenario) {
        // given
        UserId userId = new UserId(UUID.randomUUID());
        String oldEmail = AuthSupport.newEmail();
        scenario.publish(new UserRegisteredEvent(userId, oldEmail, "Old Name", TestInfrastructure.NOW))
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
        String newEmail = AuthSupport.newEmail();

        // when
        scenario.publish(new UserRegisteredEvent(userId, newEmail, "New Name", TestInfrastructure.NOW))
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1
                                && "New Name".equals(rows.get(0).get("display_name")))
                .andVerify(rows -> {});

        // then
        assertThat(rowsOf(userId))
                .singleElement()
                .satisfies(row -> assertThat(row).containsEntry("email", newEmail));
    }
}
