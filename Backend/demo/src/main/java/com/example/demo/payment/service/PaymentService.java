package com.example.demo.payment.service;

import com.example.demo.order.entity.Order;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;

public interface PaymentService {
    PaymentResponse createPendingPaymentForOrder(
            Order order,
            PaymentRequest request);

    PaymentResponse getLatestPaymentForOrder(Long orderId);
    PaymentResponse completePaymentForOrder(Order order);
}
