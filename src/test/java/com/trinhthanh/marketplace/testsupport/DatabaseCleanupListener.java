package com.trinhthanh.marketplace.testsupport;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;

/**
 * Truncates every application table before each test (testing.md#infrastructure), so no test sees rows another test
 * left behind. Flyway's history tables (one per module, {@code flyway_schema_history_<module>}) are kept: they record the
 * migrations the shared container has applied.
 * Tests are never wrapped in a transaction, so this is the only isolation between them.
 */
public class DatabaseCleanupListener extends AbstractTestExecutionListener {

    private static final String FLYWAY_HISTORY_PREFIX = "flyway_schema_history";

    @Override
    public void beforeTestMethod(TestContext testContext) {
        JdbcTemplate jdbc = testContext.getApplicationContext().getBean(JdbcTemplate.class);
        List<String> tables = jdbc.queryForList("""
                select quote_ident(table_schema) || '.' || quote_ident(table_name)
                from information_schema.tables
                where table_type = 'BASE TABLE'
                  and table_schema not in ('pg_catalog', 'information_schema')
                  and table_name not like ? || '%'
                """, String.class, FLYWAY_HISTORY_PREFIX);
        if (!tables.isEmpty()) {
            jdbc.execute("truncate table " + String.join(", ", tables) + " restart identity cascade");
        }
    }
}
