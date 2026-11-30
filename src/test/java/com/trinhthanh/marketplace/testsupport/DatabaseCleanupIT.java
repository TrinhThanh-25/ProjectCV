package com.trinhthanh.marketplace.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The truncation between tests (testing.md#infrastructure). The two tests run in a fixed order: the second one proves
 * that the row the first one stored is gone, and that Flyway's history is not.
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseCleanupIT {

    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    DatabaseCleanupIT(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @Order(1)
    @DisplayName("A row stored by a test is visible to that test")
    void storedRowIsVisible() {
        // given
        String email = "cleanup-" + UUID.randomUUID() + "@example.com";

        // when
        db.insertUser(email);

        // then
        assertThat(count("identity.users")).isEqualTo(1);
    }

    @Test
    @Order(2)
    @DisplayName("A test that follows one that stored a row starts with the tables empty")
    void tablesAreEmptyBetweenTests() {
        // given / when / then
        assertThat(count("identity.users")).isZero();
    }

    @Test
    @Order(3)
    @DisplayName("Flyway's history of a module survives the truncation")
    void flywayHistoryIsKept() {
        // given / when / then
        assertThat(count("public.flyway_schema_history_user")).isPositive();
    }

    private int count(String table) {
        Integer count = jdbc.queryForObject("select count(*) from " + table, Integer.class);
        return count == null ? 0 : count;
    }
}
