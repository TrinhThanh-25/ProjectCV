package com.trinhthanh.marketplace.testsupport;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;

/**
 * Truncates every application table before each test (testing.md#infrastructure), so no test sees rows another test
 * left behind. Flyway's history table is kept: it records the migrations the shared container has applied. So are
 * the reference-data tables.
 * Tests are never wrapped in a transaction, so this is the only isolation between them.
 */
public class DatabaseCleanupListener extends AbstractTestExecutionListener {

    private static final String FLYWAY_HISTORY_PREFIX = "flyway_schema_history";

    /** Reference data from migrations (ADR-0018) is never truncated: nothing else would put it back. */
    private static final List<String> REFERENCE_TABLES = List.of("categories");

    @Override
    public void beforeTestMethod(TestContext testContext) {
        JdbcTemplate jdbc = testContext.getApplicationContext().getBean(JdbcTemplate.class);
        // Listeners run after the publishing test ended (storefront writes its own tables from events). Wait for them,
        // or the truncate below deadlocks with a listener's insert. Bounded, so a publication that never completes
        // does not hang the suite.
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline
                && !Integer.valueOf(0)
                        .equals(jdbc.queryForObject("select count(*) from event_publication", Integer.class))) {
            Thread.onSpinWait();
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        List<String> tables =
                jdbc.queryForList("""
                select quote_ident(table_schema) || '.' || quote_ident(table_name)
                from information_schema.tables
                where table_type = 'BASE TABLE'
                  and table_schema not in ('pg_catalog', 'information_schema')
                  and table_name not like ? || '%'
                  and table_name <> all (?)
                """, String.class, FLYWAY_HISTORY_PREFIX, REFERENCE_TABLES.toArray(new String[0]));
        if (!tables.isEmpty()) {
            jdbc.execute("truncate table " + String.join(", ", tables) + " restart identity cascade");
        }
    }
}
