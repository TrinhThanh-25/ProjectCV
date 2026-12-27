package com.trinhthanh.marketplace.platform.internal.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The database layout (persistence.md#schemas): every table in the {@code public} schema and one Flyway history, so a
 * table of one module may have a foreign key to a table of another. The test container starts empty and the application
 * migrates it, so this is the check of a fresh database.
 */
@IntegrationTest
class OneSchemaIT {

    private final JdbcTemplate jdbc;

    OneSchemaIT(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("An empty database migrates into the public schema alone, with one Flyway history table")
    void migratesOnEmptyDatabase() {
        // when
        List<@Nullable String> schemas = jdbc.queryForList("""
                select schema_name from information_schema.schemata
                where schema_name not like 'pg\\_%' and schema_name <> 'information_schema'
                """, String.class);
        List<@Nullable String> histories = jdbc.queryForList(
                "select table_name from information_schema.tables where table_name like 'flyway\\_schema\\_history%'",
                String.class);
        List<@Nullable String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE'",
                String.class);

        // then
        assertThat(schemas).containsExactly("public");
        assertThat(histories).containsExactly("flyway_schema_history");
        assertThat(tables)
                .contains(
                        "users",
                        "user_roles",
                        "sessions",
                        "refresh_tokens",
                        "google_accounts",
                        "email_verification_codes",
                        "email_change_codes",
                        "password_reset_tokens",
                        "addresses",
                        "images",
                        "recipients",
                        "event_publication",
                        "shedlock");
    }

    @Test
    @DisplayName("The addresses foreign key to users resolves across the migration folders, with ON DELETE CASCADE")
    void addressesForeignKeyResolves() {
        // when
        List<@Nullable String> rule = jdbc.queryForList("""
                select rc.delete_rule || ' ' || ccu.table_name || '(' || ccu.column_name || ')'
                from information_schema.referential_constraints rc
                join information_schema.constraint_column_usage ccu on ccu.constraint_name = rc.constraint_name
                where rc.constraint_name = 'fk_addresses_user_id'
                """, String.class);

        // then
        assertThat(rule).containsExactly("CASCADE users(id)");
    }
}
