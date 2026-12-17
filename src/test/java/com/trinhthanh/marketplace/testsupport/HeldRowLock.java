package com.trinhthanh.marketplace.testsupport;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * An open database transaction that the test holds: it runs one statement (typically {@code select ... for update},
 * or an {@code insert}) on its own connection and keeps the rows locked or uncommitted until {@link #commit()}. Used to
 * park a request between two of its statements without touching production code.
 */
public final class HeldRowLock implements AutoCloseable {

    private final Connection connection;
    private boolean open = true;

    private HeldRowLock(Connection connection) {
        this.connection = connection;
    }

    /** Runs {@code sql} with {@code args} in a new transaction that stays open. */
    public static HeldRowLock hold(DataSource dataSource, String sql, Object... args) throws SQLException {
        Connection connection = dataSource.getConnection();
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < args.length; i++) {
                    statement.setObject(i + 1, args[i]);
                }
                statement.execute();
            }
            return new HeldRowLock(connection);
        } catch (SQLException | RuntimeException e) {
            connection.close();
            throw e;
        }
    }

    public void commit() throws SQLException {
        if (open) {
            open = false;
            try {
                connection.commit();
            } finally {
                connection.close();
            }
        }
    }

    @Override
    public void close() throws SQLException {
        if (open) {
            open = false;
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }
}
