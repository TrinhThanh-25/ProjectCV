package com.example.demo.payment.service;

import com.example.demo.order.entity.Order;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import java.math.BigDecimal;

public interface PaymentService {
    Payment createPendingPaymentForOrder(Order order, PaymentRequest request);

    PaymentResponse getLatestPaymentForOrder(Long orderId);

    void processPaymentForOrder(Order order);

    void updatePendingPaymentAmount(Long orderId, BigDecimal amount);
}
