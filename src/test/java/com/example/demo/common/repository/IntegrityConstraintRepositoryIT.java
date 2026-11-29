package com.example.demo.common.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

class IntegrityConstraintRepositoryIT extends RepositoryIntegrationSupport {
    @ParameterizedTest
    @CsvSource({
        "UNKNOWN, images/test, 1, ck_image_upload_status",
        "PENDING, images/test, 0, ck_image_upload_lifetime",
        "PENDING, images/test, -1, ck_image_upload_lifetime",
        "COMPLETED, NULL, 1, ck_image_upload_completed_final_key"
    })
    void insert_shouldEnforceUploadConstraintsWithoutBeanValidation(
        String status, String finalKey, int lifetimeSeconds, String constraint
    ) {
        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO image_upload (staging_key, final_key, content_type, status, created_at, expires_at)
            VALUES ('staging/test', ?, 'image/png', ?, TIMESTAMPTZ '2026-01-01 00:00:00Z',
                TIMESTAMPTZ '2026-01-01 00:00:00Z' + ? * INTERVAL '1 second')
            """, "NULL".equals(finalKey) ? null : finalKey, status, lifetimeSeconds))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining(constraint);
    }

    @Test
    void update_shouldRejectLineTotalMismatchWithoutBeanValidation() {
        OrderFixtures.Purchase purchase = purchase();

        assertThatThrownBy(() -> jdbc.update(
            "UPDATE order_items SET line_total = 1 WHERE id = ?", purchase.itemId()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("ck_order_items_line_total_matches_price");
    }

    @ParameterizedTest
    @CsvSource({"201, 10", "20, 9", "20, 191"})
    void update_shouldRejectInconsistentOrderTotalsWithoutBeanValidation(int discount, int payable) {
        OrderFixtures.Purchase purchase = purchase();

        assertThatThrownBy(() -> jdbc.update(
            "UPDATE orders SET discount_total = ?, payable_total = ? WHERE id = ?",
            discount, payable, purchase.orderId()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("ck_orders_totals_consistent");
    }

    @Test
    void insert_shouldRejectSuccessfulPaymentWithoutTimestamp() {
        OrderFixtures.Purchase purchase = purchase();

        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO payments (order_id, amount, payment_method, payment_status)
            VALUES (?, 190, 'COD', 'SUCCESS')
            """, purchase.orderId()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("ck_payments_success_paid_at");
    }

    @Test
    void insert_shouldAcceptValidCompletedUpload() {
        int inserted = jdbc.update("""
            INSERT INTO image_upload (staging_key, final_key, content_type, status, created_at, expires_at)
            VALUES ('staging/test', 'images/test', 'image/png', 'COMPLETED',
                TIMESTAMPTZ '2026-01-01 00:00:00Z', TIMESTAMPTZ '2026-01-01 00:00:01Z')
            """);

        assertThat(inserted).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = { "1901234567", "090123456", "09012345678", "090123456x", "0901234567\n" })
    void update_shouldRejectInvalidOrderPhoneSnapshotWithoutBeanValidation(String phone) {
        OrderFixtures.Purchase purchase = purchase();
        assertThatThrownBy(() -> jdbc.update(
            "UPDATE orders SET recipient_phone_snapshot=? WHERE id=?", phone, purchase.orderId()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("ck_orders_recipient_phone_snapshot_format");
    }

    @ParameterizedTest
    @ValueSource(strings = { "1901234567", "090123456", "09012345678", "090123456x", "0901234567\n" })
    void insert_shouldRejectInvalidAddressPhoneWithoutBeanValidation(String phone) {
        OrderFixtures.Purchase purchase = purchase();
        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO addresses(user_id, recipient_name, recipient_phone, address_text, is_default)
            VALUES (?, 'Alice', ?, 'Test address', false)
            """, purchase.userId(), phone))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("ck_addresses_recipient_phone_format");
    }

    @Test
    void phoneConstraints_shouldAcceptValidPhoneAndAwaitHistoricalValidation() {
        OrderFixtures.Purchase purchase = purchase();
        assertThat(jdbc.update("UPDATE orders SET recipient_phone_snapshot='0123456789' WHERE id=?",
            purchase.orderId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
            SELECT count(*) FROM pg_constraint
            WHERE conname IN ('ck_addresses_recipient_phone_format', 'ck_orders_recipient_phone_snapshot_format')
            AND NOT convalidated
            """, Long.class)).isEqualTo(2L);
    }

    private OrderFixtures.Purchase purchase() {
        OrderFixtures.Purchase purchase = new OrderFixtures(entityManager, transactionManager)
            .purchase(OrderStatus.PENDING);
        flushAndClear();
        return purchase;
    }
}
