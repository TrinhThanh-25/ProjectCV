package com.example.demo.order.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.user.enums.PermissionName;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class OrderControllerIT extends ApiIntegrationSupport {

    @Test
    void getOrdersForUser_shouldReturnOnlyOwnedOrders() throws Exception {
        OrderFixtures.Purchase own = purchase();
        orders.purchase(OrderStatus.PENDING);

        mvc.perform(get("/api/me/orders").cookie(accessToken(own.userId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(own.orderId()));
    }

    @Test
    void getOrder_shouldIncludePersistedItemSnapshotsAndPayment() throws Exception {
        OrderFixtures.Purchase purchase = purchase();

        mvc.perform(
            get("/api/me/orders/{id}", purchase.orderId()).cookie(accessToken(purchase.userId()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(purchase.orderId()))
            .andExpect(jsonPath("$.items[0].productNameSnapshot").value("Historical product"))
            .andExpect(jsonPath("$.payment.paymentStatus").value("PENDING"));
    }

    @Test
    void getOrder_shouldReturnNotFound_whenOrderBelongsToAnotherUser() throws Exception {
        OrderFixtures.Purchase purchase = purchase();
        Long other = identities.user(PermissionName.ORDER_MANAGE);

        mvc.perform(
            get("/api/me/orders/{id}", purchase.orderId()).cookie(accessToken(other))
        ).andExpect(status().isNotFound());
    }

    @Test
    void payForOrder_shouldCommitPaymentWithoutChangingReservedStock()
        throws Exception {
        OrderFixtures.Purchase purchase = purchase();

        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                accessToken(purchase.userId())
            )
        ).andExpect(status().isOk());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("SUCCESS");
        assertThat(
            jdbc.queryForObject(
                "SELECT order_status FROM orders WHERE id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("PENDING");
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                purchase.catalog().variantId()
            )
        ).isEqualTo(10);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                purchase.catalog().variantId()
            )
        ).isEqualTo(2);
    }

    @Test
    void payForOrder_shouldNotMutateInventoryDuringPayment() throws Exception {
        OrderFixtures.Purchase purchase = purchase();
        jdbc.update(
            "UPDATE inventories SET reserved_quantity=0 WHERE product_variant_id=?",
            purchase.catalog().variantId()
        );

        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                accessToken(purchase.userId())
            )
        ).andExpect(status().isOk());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("SUCCESS");
        assertThat(
            jdbc.queryForObject(
                "SELECT paid_at FROM payments WHERE order_id=?",
                OffsetDateTime.class,
                purchase.orderId()
            )
        ).isNotNull();
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                purchase.catalog().variantId()
            )
        ).isEqualTo(10);
    }

    @Test
    void payForOrder_shouldReturnNotFoundWithoutChangingPayment_whenCallerIsNotOwner()
        throws Exception {
        OrderFixtures.Purchase purchase = purchase();
        Long other = identities.user(PermissionName.ORDER_MANAGE, PermissionName.PAYMENT_MANAGE);

        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(accessToken(other))
        ).andExpect(status().isNotFound());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("PENDING");
    }

    @ParameterizedTest(name = "only permission={0}")
    @EnumSource(value = PermissionName.class, names = { "ORDER_MANAGE", "PAYMENT_MANAGE" })
    void payForOrder_shouldRequireBothOrderAndPaymentPermissions(PermissionName permission)
        throws Exception {
        OrderFixtures.Purchase purchase = purchase();
        Long caller = identities.user(permission);

        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                accessToken(caller)
            )
        ).andExpect(status().isForbidden());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("PENDING");
    }

    @Test
    void payForOrder_shouldRejectMissingCsrfEvenWithValidJwtCookie() throws Exception {
        OrderFixtures.Purchase purchase = purchase();

        mvc.perform(
            post("/api/me/orders/{id}/pay", purchase.orderId()).cookie(
                accessToken(purchase.userId())
            )
        ).andExpect(status().isForbidden());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("PENDING");
    }

    @Test
    void payForOrder_shouldRejectRepeatedPaymentWithoutReducingStockTwice() throws Exception {
        OrderFixtures.Purchase purchase = purchase();
        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                accessToken(purchase.userId())
            )
        ).andExpect(status().isOk());

        mvc.perform(
            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                accessToken(purchase.userId())
            )
        ).andExpect(status().isConflict());

        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                purchase.catalog().variantId()
            )
        ).isEqualTo(10);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM payments WHERE order_id=?",
                Integer.class,
                purchase.orderId()
            )
        ).isEqualTo(1);
    }

    private OrderFixtures.Purchase purchase() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.ORDER_MANAGE, PermissionName.PAYMENT_MANAGE);
        OrderFixtures.Purchase purchase = orders.purchase(user, catalog, OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        return purchase;
    }
}
