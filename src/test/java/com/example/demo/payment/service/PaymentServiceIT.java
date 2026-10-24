package com.example.demo.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.payment.PaymentFixtures;
import com.example.demo.order.entity.Order;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.exception.InvalidPaymentStateException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PaymentServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private PaymentFixtures payments;

    @Autowired
    PaymentService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        payments = new PaymentFixtures(entityManager, transactionManager);
    }

    @Test
    void createPendingPaymentForOrder_shouldPersistRetryAfterFailedAttempt() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.FAILED);
        Order order = entityManager.find(Order.class, purchase.orderId());
        Payment payment = service.createPendingPaymentForOrder(
            order,
            new PaymentRequest(PaymentMethod.MOMO)
        );
        Long id = payment.getId();
        PaymentResponse response = service.getLatestPaymentForOrder(purchase.orderId());

        assertThat(response.getId()).isEqualTo(id);
        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(new BigDecimal("190").compareTo(response.getAmount())).isEqualTo(0);
    }

    @Test
    void createPendingPaymentForOrder_shouldRejectExistingPendingAttempt() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.FAILED);
        Order order = entityManager.find(Order.class, purchase.orderId());
        Payment payment = service.createPendingPaymentForOrder(
            order,
            new PaymentRequest(PaymentMethod.MOMO)
        );
        Long id = payment.getId();

        assertThrows(InvalidPaymentStateException.class, () ->
            service.createPendingPaymentForOrder(
                entityManager.find(Order.class, purchase.orderId()),
                new PaymentRequest(PaymentMethod.COD)
            )
        );
    }

    @Test
    void getLatestPaymentForOrder_shouldThrowNotFound_whenPaymentDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> service.getLatestPaymentForOrder(-1L));
    }

    @Test
    void processPaymentForOrder_shouldPersistSuccessAndPreserveDeliveryStatus() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        service.updatePendingPaymentAmount(purchase.orderId(), new BigDecimal("180"));
        service.processPaymentForOrder(entityManager.find(Order.class, purchase.orderId()));
        PaymentResponse paid = service.getLatestPaymentForOrder(purchase.orderId());

        assertThat(paid.getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(paid.getPaidAt()).isNotNull();
        assertThat(entityManager.find(Order.class, purchase.orderId()).getOrderStatus()).isEqualTo(
            OrderStatus.PENDING
        );
    }

    @Test
    void updatePendingPaymentAmount_shouldPersistUpdatedAmount() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        service.updatePendingPaymentAmount(purchase.orderId(), new BigDecimal("180"));

        assertThat(
            new BigDecimal("180").compareTo(
                service.getLatestPaymentForOrder(purchase.orderId()).getAmount()
            )
        ).isEqualTo(0);
    }

    @Test
    void updatePendingPaymentAmount_shouldRejectSuccessfulPayment() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        service.updatePendingPaymentAmount(purchase.orderId(), new BigDecimal("180"));
        service.processPaymentForOrder(entityManager.find(Order.class, purchase.orderId()));

        assertThrows(InvalidPaymentStateException.class, () ->
            service.updatePendingPaymentAmount(purchase.orderId(), BigDecimal.ONE)
        );
    }
}
