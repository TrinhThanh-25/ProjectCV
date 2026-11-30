package com.trinhthanh.marketplace.platform.internal.repository;

import java.util.Optional;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** The ShedLock lock for scheduled jobs, kept in the {@code platform.shedlock} table. */
@Component
class PostgresLockProvider implements LockProvider {

    private final LockProvider delegate;

    PostgresLockProvider(DataSource dataSource) {
        this.delegate = new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .withTableName("platform.shedlock")
                // The lock times come from the database clock, so instances do not need synchronised clocks.
                .usingDbTime()
                .build());
    }

    @Override
    public Optional<SimpleLock> lock(LockConfiguration lockConfiguration) {
        return delegate.lock(lockConfiguration);
    }
}
