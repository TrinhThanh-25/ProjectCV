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
 * Catalog-stock audit, NEV-27/53 (P0, plan position #6): two Email change events of one User delivered in reverse
 * order. Delivery is at least once and not ordered, and the Recipient email must stay fresh: an older event must not
 * overwrite the newer email.
 */
@ApplicationModuleTest(extraIncludes = {"platform", "identity", "shared"})
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestJwtKeysInitializer.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@ImportAutoConfiguration(MailSenderAutoConfiguration.class)
@Import(TestInfrastructure.class)
class RecipientEventOrderingIT {

    private final JdbcTemplate jdbc;
    private final RecordingMailSender mail;

    RecipientEventOrderingIT(JdbcTemplate jdbc, RecordingMailSender mail) {
        this.jdbc = jdbc;
        this.mail = mail;
    }

    private List<Map<String, @Nullable Object>> rowsOf(UserId userId) {
        return jdbc.queryForList("select email, display_name from recipients where user_id = ?", userId.value());
    }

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
    @DisplayName(
            "NEV-27/53: an older Email change event delivered after a newer one does not overwrite the newer email")
    void olderEmailChangeDeliveredLateKeepsTheNewerEmail(Scenario scenario) {
        // given a Recipient that went E0 to E1 (at t1) and then E1 to E2 (at t2)
        UserId userId = new UserId(UUID.randomUUID());
        String e0 = AuthSupport.newEmail();
        String e1 = AuthSupport.newEmail();
        String e2 = AuthSupport.newEmail();
        scenario.publish(new UserRegisteredEvent(userId, e0, "An Nguyen", TestInfrastructure.NOW))
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
        var older = new UserEmailChangedEvent(userId, e0, e1, TestInfrastructure.NOW);
        var newer = new UserEmailChangedEvent(userId, e1, e2, TestInfrastructure.NOW.plusSeconds(60));

        // when the newer event is delivered first, then the older one arrives late and is fully handled
        scenario.publish(newer)
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1 && e2.equals(rows.get(0).get("email")))
                .andVerify(rows -> {});
        scenario.publish(older)
                .andWaitForStateChange(() -> mail.sentTo(e0), sent -> !sent.isEmpty())
                .andVerify(sent -> {});
        awaitDelivered(e0);

        // then the Recipient still holds the newest email
        assertThat(rowsOf(userId))
                .singleElement()
                .satisfies(row -> assertThat(row).containsEntry("email", e2));
    }

    private UserId registered(Scenario scenario, String email) {
        UserId userId = new UserId(UUID.randomUUID());
        scenario.publish(new UserRegisteredEvent(userId, email, "An Nguyen", TestInfrastructure.NOW))
                .andWaitForStateChange(() -> rowsOf(userId), rows -> !rows.isEmpty())
                .andVerify(rows -> {});
        return userId;
    }

    @Test
    @DisplayName("NEV-28: A to B to C delivered as C, then B, then A-to-B again, ends at C")
    void severalRapidEmailChangesOutOfOrder(Scenario scenario) {
        String a = AuthSupport.newEmail();
        String b = AuthSupport.newEmail();
        String c = AuthSupport.newEmail();
        UserId userId = registered(scenario, a);
        var ab = new UserEmailChangedEvent(userId, a, b, TestInfrastructure.NOW.plusSeconds(10));
        var bc = new UserEmailChangedEvent(userId, b, c, TestInfrastructure.NOW.plusSeconds(20));
        scenario.publish(bc)
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1 && c.equals(rows.get(0).get("email")))
                .andVerify(rows -> {});
        scenario.publish(ab)
                .andWaitForStateChange(() -> mail.sentTo(a), sent -> !sent.isEmpty())
                .andVerify(sent -> {});
        awaitDelivered(a);
        assertThat(rowsOf(userId))
                .singleElement()
                .satisfies(row -> assertThat(row).containsEntry("email", c));
    }

    @Test
    @DisplayName("NEV-29: a late name event and a late email event each leave the latest value of their field")
    void mixedNameAndEmailEventsOutOfOrder(Scenario scenario) {
        String e0 = AuthSupport.newEmail();
        String e1 = AuthSupport.newEmail();
        String e2 = AuthSupport.newEmail();
        UserId userId = registered(scenario, e0);
        scenario.publish(new UserEmailChangedEvent(userId, e1, e2, TestInfrastructure.NOW.plusSeconds(60)))
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1 && e2.equals(rows.get(0).get("email")))
                .andVerify(rows -> {});
        scenario.publish(new UserDisplayNameChangedEvent(userId, "Newest Name", TestInfrastructure.NOW.plusSeconds(50)))
                .andWaitForStateChange(
                        () -> rowsOf(userId),
                        rows -> rows.size() == 1
                                && "Newest Name".equals(rows.get(0).get("display_name")))
                .andVerify(rows -> {});
        scenario.publish(new UserEmailChangedEvent(userId, e0, e1, TestInfrastructure.NOW.plusSeconds(30)))
                .andWaitForStateChange(() -> mail.sentTo(e0), sent -> !sent.isEmpty())
                .andVerify(sent -> {});
        awaitDelivered(e0);
        assertThat(rowsOf(userId)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("email", e2);
            assertThat(row).containsEntry("display_name", "Newest Name");
        });
    }
}
