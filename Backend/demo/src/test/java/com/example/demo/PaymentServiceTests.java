package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.order.entity.Order;
import com.example.demo.payment.converter.PaymentConverter;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.repository.PaymentRepository;
import com.example.demo.payment.service.PaymentServiceImpl;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PaymentServiceTests {
    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentServiceImpl paymentService = new PaymentServiceImpl(
            paymentRepository,
            new PaymentConverter()
    );

    @Test
    void createsPendingPaymentUsingServerOwnedOrderAmount() {
        Order order = new Order();
        order.setId(11L);
        order.setPayableTotal(new BigDecimal("250000"));

        PaymentRequest request = new PaymentRequest();
        request.setPaymentMethod(PaymentMethod.E_WALLET);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(21L);
            return payment;
        });

        var response = paymentService.createPendingPaymentForOrder(order, request);

        assertEquals(21L, response.getId());
        assertEquals(11L, response.getOrderId());
        assertEquals(new BigDecimal("250000"), response.getAmount());
        assertEquals(PaymentMethod.E_WALLET, response.getPaymentMethod());
        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        assertNull(response.getProviderReference());
        assertNull(response.getPaidAt());
        verify(paymentRepository).findFirstByOrderIdOrderByIdDesc(11L);
    }

    @Test
    void rejectsAnotherPaymentWhileLatestAttemptIsPending() {
        Order order = new Order();
        order.setId(11L);
        order.setPayableTotal(new BigDecimal("250000"));

        PaymentRequest request = new PaymentRequest();
        request.setPaymentMethod(PaymentMethod.COD);
        Payment pendingPayment = new Payment();
        pendingPayment.setPaymentStatus(PaymentStatus.PENDING);
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(11L))
                .thenReturn(Optional.of(pendingPayment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.createPendingPaymentForOrder(order, request)
        );
    }

    @Test
    void createsAnotherPaymentAfterLatestAttemptFailed() {
        Order order = new Order();
        order.setId(11L);
        order.setPayableTotal(new BigDecimal("250000"));

        Payment failedPayment = new Payment();
        failedPayment.setId(20L);
        failedPayment.setPaymentStatus(PaymentStatus.FAILED);
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(11L))
                .thenReturn(Optional.of(failedPayment));
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PaymentRequest request = new PaymentRequest();
        request.setPaymentMethod(PaymentMethod.BANK_TRANSFER);

        var response = paymentService.createPendingPaymentForOrder(order, request);

        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        assertEquals(PaymentMethod.BANK_TRANSFER, response.getPaymentMethod());
    }

    @Test
    void returnsLatestPaymentForOrder() {
        Payment latestPayment = new Payment();
        latestPayment.setId(22L);
        latestPayment.setPaymentStatus(PaymentStatus.PENDING);
        Order order = new Order();
        order.setId(11L);
        latestPayment.setOrder(order);
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(11L))
                .thenReturn(Optional.of(latestPayment));

        var response = paymentService.getLatestPaymentForOrder(11L);

        assertEquals(22L, response.getId());
        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
    }
}
