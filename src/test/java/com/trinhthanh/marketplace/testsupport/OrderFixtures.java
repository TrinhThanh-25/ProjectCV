package com.trinhthanh.marketplace.testsupport;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Moves a checked-out Order to a status no endpoint reaches until {@code momo-payment}: {@code AWAITING_PAYMENT} and
 * {@code EXPIRED}. The only Order setup that skips HTTP (the order-lifecycle spec, Testing Decisions): the Order itself
 * is placed through {@link OrderSupport}, and only its status is written here.
 */
public final class OrderFixtures {

    private OrderFixtures() {}

    public static void awaitingPayment(JdbcTemplate jdbc, UUID orderId) {
        setStatus(jdbc, orderId, "AWAITING_PAYMENT");
    }

    public static void expired(JdbcTemplate jdbc, UUID orderId) {
        setStatus(jdbc, orderId, "EXPIRED");
    }

    private static void setStatus(JdbcTemplate jdbc, UUID orderId, String status) {
        int updated = jdbc.update("update orders set status = ? where id = ?", status, orderId);
        if (updated != 1) {
            throw new AssertionError("no Order " + orderId);
        }
    }
}
