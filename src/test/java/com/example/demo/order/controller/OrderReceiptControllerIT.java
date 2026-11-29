package com.example.demo.order.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.user.enums.PermissionName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OrderReceiptControllerIT extends ApiIntegrationSupport {
    private OrderFixtures.Purchase purchase(OrderStatus state, PaymentStatus payment) {
        Long buyer = identities.user(PermissionName.ORDER_MANAGE);
        OrderFixtures.Purchase purchase = orders.purchase(buyer, products.catalog(), state);
        payments.payment(purchase.orderId(), payment);
        return purchase;
    }

    private void assertStock(OrderFixtures.Purchase purchase, int onHand, int reserved) {
        assertThat(jdbc.queryForObject("SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
            Integer.class, purchase.catalog().variantId())).isEqualTo(onHand);
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
            Integer.class, purchase.catalog().variantId())).isEqualTo(reserved);
    }

    @ParameterizedTest
    @ValueSource(strings = { "SHIPPED", "DELIVERED" })
    void confirmReceipt_shouldCompleteAndConsumeStockOnlyOnce(String state) throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.valueOf(state), PaymentStatus.SUCCESS);
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                    .cookie(accessToken(purchase.userId())))
                .andExpect(status().isNoContent());
            assertStock(purchase, 8, 0);
        }
        assertThat(jdbc.queryForObject("SELECT order_status FROM orders WHERE id=?", String.class,
            purchase.orderId())).isEqualTo("COMPLETED");
    }

    @ParameterizedTest
    @ValueSource(strings = { "PENDING", "CONFIRMED", "PROCESSING" })
    void confirmReceipt_shouldRejectOrdersNotYetShipped(String state) throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.valueOf(state), PaymentStatus.SUCCESS);
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(purchase.userId())))
            .andExpect(status().isConflict());
        assertStock(purchase, 10, 2);
    }

    @Test
    void confirmReceipt_shouldRequireSuccessfulPayment() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.SHIPPED, PaymentStatus.PENDING);
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(purchase.userId())))
            .andExpect(status().isConflict());
        assertStock(purchase, 10, 2);
    }

    @Test
    void confirmReceipt_shouldEnforceOwnershipPermissionAuthenticationAndCsrf() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.SHIPPED, PaymentStatus.SUCCESS);
        Long other = identities.user(PermissionName.ORDER_MANAGE);
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(other))).andExpect(status().isNotFound());
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId())))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId())
                .cookie(accessToken(purchase.userId()))).andExpect(status().isForbidden());
        jdbc.update("DELETE FROM role_permissions");
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(purchase.userId()))).andExpect(status().isForbidden());
        assertStock(purchase, 10, 2);
    }

    @Test
    void confirmReceipt_shouldRollBackCompletionWhenReservationIsInsufficient() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.DELIVERED, PaymentStatus.SUCCESS);
        jdbc.update("UPDATE inventories SET reserved_quantity=0 WHERE product_variant_id=?",
            purchase.catalog().variantId());
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(purchase.userId()))).andExpect(status().isConflict());
        assertStock(purchase, 10, 0);
        assertThat(jdbc.queryForObject("SELECT order_status FROM orders WHERE id=?", String.class,
            purchase.orderId())).isEqualTo("DELIVERED");
    }

    @Test
    void confirmReceipt_shouldHonorExistingReservationAfterProductIsInactive() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.SHIPPED, PaymentStatus.SUCCESS);
        jdbc.update("UPDATE products SET product_status='INACTIVE' WHERE id=?", purchase.catalog().productId());
        mvc.perform(withCsrf(post("/api/me/orders/{id}/confirm-receipt", purchase.orderId()))
                .cookie(accessToken(purchase.userId()))).andExpect(status().isNoContent());
        assertStock(purchase, 8, 0);
    }
}
