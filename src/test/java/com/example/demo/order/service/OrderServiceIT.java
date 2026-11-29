package com.example.demo.order.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.payment.PaymentFixtures;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private PaymentFixtures payments;

    @Autowired
    OrderService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        payments = new PaymentFixtures(entityManager, transactionManager);
    }

    @Test
    void getOrdersForUser_shouldListOwnedOrders() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);

        assertThat(service.getOrdersForUser(purchase.userId(), pageable()).content()).hasSize(1);
    }

    @Test
    void getOrder_shouldReturnOwnedOrderWithPaymentAndSummary() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        OrderResponse response = service.getOrder(purchase.userId(), purchase.orderId());

        assertThat(response.getId()).isEqualTo(purchase.orderId());
        assertThat(response.getPayment().getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.getItems().size()).isEqualTo(1);
        assertThat(response.getItems().getFirst().getProductNameSnapshot()).isEqualTo(
            "Historical product"
        );
    }

    @Test
    void getOrder_shouldRejectForeignOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);

        assertThrows(ResourceNotFoundException.class, () ->
            service.getOrder(-1L, purchase.orderId())
        );
    }

    @Test
    void payForOrder_shouldKeepReservationAndPendingDeliveryStatus_whenPaymentSucceeds() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        service.payForOrder(purchase.userId(), purchase.orderId());

        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                purchase.orderId()
            )
        ).isEqualTo("SUCCESS");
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
        assertThat(
            service.getOrder(purchase.userId(), purchase.orderId()).getOrderStatus()
        ).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void payForOrder_shouldNotMutateInventoryDuringPayment() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        jdbc.update(
            "UPDATE inventories SET reserved_quantity=0 WHERE product_variant_id=?",
            purchase.catalog().variantId()
        );

        service.payForOrder(purchase.userId(), purchase.orderId());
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
    void applyPlatformDiscount_shouldSynchronizePendingPaymentAmount() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        service.applyPlatformDiscount(
            service.getOrderEntity(purchase.userId(), purchase.orderId()),
            new BigDecimal("10")
        );
        service.applyPlatformDiscount(service.getOrderEntity(purchase.userId(), purchase.orderId()), new BigDecimal("10"));
        OrderResponse response = service.getOrder(purchase.userId(), purchase.orderId());

        assertThat(new BigDecimal("180").compareTo(response.getPayableTotal())).isEqualTo(0);
        assertThat(
            response.getPayableTotal().compareTo(response.getPayment().getAmount())
        ).isEqualTo(0);
        assertThat(new BigDecimal("20").compareTo(response.getDiscountTotal())).isEqualTo(0);
    }
}
