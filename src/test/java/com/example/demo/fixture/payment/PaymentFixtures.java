package com.example.demo.fixture.payment;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.PlatformTransactionManager;

public final class PaymentFixtures extends JpaFixtureSupport {

    public PaymentFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long payment(Long orderId, PaymentStatus status) {
        return persistFixture(() -> {
            Order order = entityManager.find(Order.class, orderId);
            Payment payment = Payment.builder()
                .order(order)
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(status)
                .amount(order.getPayableTotal())
                .paidAt(
                    status == PaymentStatus.SUCCESS ? Instant.now().minus(1, ChronoUnit.MINUTES) : null
                )
                .build();
            entityManager.persist(payment);
            return payment.getId();
        });
    }
}
