package com.example.demo.config;


import jakarta.persistence.EntityManager;
import java.sql.Connection;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
@ResourceLock("postgres-integration-database")
public abstract class ServiceIntegrationSupport {

    @Autowired
    protected EntityManager entityManager;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected PlatformTransactionManager transactionManager;

    @Autowired
    private PostgreSQLContainer postgres;

    /** Only fixture preparation or database assertions belong here, never the service act. */
    protected <T> T inTransaction(Supplier<T> action) {
        return new TransactionTemplate(transactionManager).execute(status -> action.get());
    }

    @AfterEach
    void cleanCommittedData() throws Exception {
        try (Connection connection = jdbc.getDataSource().getConnection()) {
            if (
                !postgres.isRunning() ||
                !connection.getMetaData().getURL().equals(postgres.getJdbcUrl())
            ) {
                throw new IllegalStateException(
                    "Cleanup is restricted to the Testcontainers database"
                );
            }
        }
        // Both integration bases hold the same JUnit resource lock. No other test can use
        // this disposable database during cleanup, including when JUnit parallelism is enabled.
        // Delete children before parents, retain Flyway history and never reset sequences.
        List<String> tables = List.of(
            "idempotency_records",
            "refresh_tokens",
            "refresh_sessions",
            "shipment_tracking_events",
            "shipment_items",
            "shipments",
            "review_images",
            "reviews",
            "shop_voucher_redemptions",
            "platform_voucher_redemptions",
            "payments",
            "order_items",
            "orders",
            "checkouts",
            "cart_shop_vouchers",
            "cart_items",
            "carts",
            "user_platform_vouchers",
            "shop_vouchers",
            "platform_vouchers",
            "wishlist",
            "product_images",
            "inventories",
            "product_variants",
            "products",
            "categories",
            "user_shop_follows",
            "shops",
            "media_assets",
            "addresses",
            "social_accounts",
            "user_roles",
            "role_permissions",
            "users",
            "image_upload",
            "legacy_image_references",
            "roles",
            "permissions",
            "carriers"
        );
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
            tables.forEach(table -> jdbc.update("DELETE FROM \"" + table + "\""))
        );
    }
}
