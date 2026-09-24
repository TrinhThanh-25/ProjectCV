package com.example.demo.payment.service;

import java.util.List;

import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.dto.response.RefundResponse;

public interface PaymentService {
    PaymentResponse createPayment(Long userId, PaymentRequest paymentRequest);

    List<PaymentResponse> getPayments(Long userId);

    PaymentResponse getPaymentById(Long userId, Long paymentId);

    List<RefundResponse> getPaymentRefunds(Long userId, Long paymentId);
}
