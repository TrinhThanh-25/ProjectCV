package com.trinhthanh.marketplace.notification.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Registering through the API puts the User in the Recipient directory (email-verification-and-reset, ticket 05). */
@IntegrationTest
@AutoConfigureMockMvc
class RecipientDirectoryIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    RecipientDirectoryIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("A registered User appears in the Recipient directory with their email and display name")
    void registrationLeadsToADirectoryEntry() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        AuthSupport.register(mvc, email, true);

        // then
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<Map<String, @Nullable Object>> rows =
                    jdbc.queryForList("select email, display_name from notification.recipients where email = ?", email);
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0)).containsEntry("display_name", "Test User");
        });
    }
}
