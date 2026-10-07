package com.example.demo.payment.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.converter.PaymentConverter;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.repository.PaymentRepository;

@Service
public class PaymentServiceImpl implements PaymentService {
    private final PaymentRepository paymentRepository;
    private final PaymentConverter paymentConverter;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            PaymentConverter paymentConverter) {
        this.paymentRepository = paymentRepository;
        this.paymentConverter = paymentConverter;
    }

    @Override
    public PaymentResponse createPendingPaymentForOrder(
            Order order,
            PaymentRequest request) {
        validateOrderForPayment(order);
        if (request == null || request.getPaymentMethod() == null) {
            throw new IllegalArgumentException("Payment method is required");
        }
        validateLatestPaymentAllowsRetry(order.getId());

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setAmount(order.getPayableTotal());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setProviderReference(null);
        payment.setPaidAt(null);

        return paymentConverter.toResponse(paymentRepository.save(payment));
    }

    @Override
    public PaymentResponse getLatestPaymentForOrder(Long orderId) {
        Payment payment = paymentRepository.findFirstByOrderIdOrderByIdDesc(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return paymentConverter.toResponse(payment);
    }

    @Override
    public PaymentResponse completePaymentForOrder(Order order) {
        validateOrderForPayment(order);
        Payment payment = paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException("Only pending payments can be completed");
        }
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(java.time.LocalDateTime.now());
        return paymentConverter.toResponse(paymentRepository.save(payment));
    }

    private void validateLatestPaymentAllowsRetry(Long orderId) {
        paymentRepository.findFirstByOrderIdOrderByIdDesc(orderId)
                .ifPresent(payment -> {
                    if (payment.getPaymentStatus() != PaymentStatus.FAILED) {
                        throw new IllegalStateException(
                                "A pending or successful payment already exists for order"
                        );
                    }
                });
    }

    private void validateOrderForPayment(Order order) {
        if (order == null || order.getId() == null) {
            throw new IllegalArgumentException("Order must be saved before creating payment");
        }
        if (order.getPayableTotal() == null
                || order.getPayableTotal().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Order payable total is invalid");
        }
    }

}
