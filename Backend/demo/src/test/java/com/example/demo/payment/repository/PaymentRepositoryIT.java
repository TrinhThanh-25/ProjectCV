package com.example.demo.payment.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.payment.PaymentFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PaymentRepositoryIT extends RepositoryIntegrationSupport {

    private OrderFixtures orders;

    private PaymentFixtures payments;

    @Autowired
    PaymentRepository repository;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        payments = new PaymentFixtures(entityManager, transactionManager);
    }

    @Test
    void findFirstByOrderIdOrderByIdDesc_shouldReturnLatestAttemptForRequestedOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        payments.payment(purchase.orderId(), PaymentStatus.FAILED);
        Long latest = payments.payment(purchase.orderId(), PaymentStatus.PENDING);
        payments.payment(orders.purchase(OrderStatus.PENDING).orderId(), PaymentStatus.SUCCESS);

        assertThat(
            repository.findFirstByOrderIdOrderByIdDesc(purchase.orderId()).orElseThrow().getId()
        ).isEqualTo(latest);
    }

    @Test
    void findFirstByOrderIdOrderByIdDesc_shouldReturnEmpty_whenOrderHasNoPayment() {
        assertThat(repository.findFirstByOrderIdOrderByIdDesc(-1L).isEmpty()).isTrue();
    }
}
