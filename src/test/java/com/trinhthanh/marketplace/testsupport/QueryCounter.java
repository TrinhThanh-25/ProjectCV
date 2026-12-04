package com.trinhthanh.marketplace.testsupport;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Counts the SQL statements prepared on the current thread, for N+1 guard tests (testing.md#required-tests). Only work
 * inside {@link #count} is counted, so statements from other threads (event publication, scheduled jobs) never leak in.
 * {@link TestInfrastructure} wraps the application's {@link DataSource} with it.
 */
public final class QueryCounter {

    private static final Set<String> STATEMENT_FACTORIES = Set.of("prepareStatement", "prepareCall", "createStatement");
    private static final ThreadLocal<int[]> COUNT = new ThreadLocal<>();

    private QueryCounter() {}

    /** Something to count; may throw anything a test step throws. */
    @FunctionalInterface
    public interface Work {
        void run() throws Exception;
    }

    /** Runs {@code work} on this thread and returns how many statements it prepared. */
    public static int count(Work work) throws Exception {
        int[] counter = {0};
        COUNT.set(counter);
        try {
            work.run();
        } finally {
            COUNT.remove();
        }
        return counter[0];
    }

    /** Wraps every {@link DataSource} bean so its connections report the statements they prepare. */
    static BeanPostProcessor wrapDataSources() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                return bean instanceof DataSource dataSource && !(bean instanceof CountingDataSource)
                        ? new CountingDataSource(dataSource)
                        : bean;
            }
        };
    }

    private static final class CountingDataSource extends DelegatingDataSource {

        CountingDataSource(DataSource target) {
            super(target);
        }

        @Override
        public Connection getConnection() throws SQLException {
            return counting(obtainTargetDataSource().getConnection());
        }

        @Override
        public Connection getConnection(String username, String password) throws SQLException {
            return counting(obtainTargetDataSource().getConnection(username, password));
        }

        private static Connection counting(Connection target) {
            return (Connection) Proxy.newProxyInstance(
                    QueryCounter.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "equals" -> {
                                // Identity, as for the pooled connection itself: a transaction holds this proxy.
                                @SuppressWarnings("ReferenceEquality")
                                boolean same = proxy == args[0];
                                return same;
                            }
                            case "hashCode" -> {
                                return System.identityHashCode(proxy);
                            }
                            default -> {
                                int[] counter = COUNT.get();
                                if (counter != null && STATEMENT_FACTORIES.contains(method.getName())) {
                                    counter[0]++;
                                }
                                try {
                                    return method.invoke(target, args);
                                } catch (InvocationTargetException e) {
                                    throw e.getCause();
                                }
                            }
                        }
                    });
        }
    }
}
