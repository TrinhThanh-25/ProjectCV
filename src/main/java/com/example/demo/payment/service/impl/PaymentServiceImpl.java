package com.example.demo.payment.service.impl;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.converter.PaymentConverter;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.exception.PaymentProcessingException;
import com.example.demo.payment.repository.PaymentRepository;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.payment.validator.PaymentValidator;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentValidator paymentValidator;
    private final PaymentRepository paymentRepository;
    private final PaymentConverter paymentConverter;

    public PaymentServiceImpl(
        PaymentRepository paymentRepository,
        PaymentConverter paymentConverter,
        PaymentValidator paymentValidator
    ) {
        this.paymentValidator = paymentValidator;
        this.paymentRepository = paymentRepository;
        this.paymentConverter = paymentConverter;
    }

    @Override
    @Transactional
    public Payment createPendingPaymentForOrder(Order order, PaymentRequest request) {
        paymentValidator.validateOrderForPayment(order);
        paymentValidator.validatePaymentRequest(request);
        paymentRepository
            .findFirstByOrderIdOrderByIdDesc(order.getId())
            .ifPresent(paymentValidator::validateRetryAllowed);

        Payment payment = Payment.builder()
            .order(order)
            .paymentMethod(request.getPaymentMethod())
            .amount(order.getPayableTotal())
            .paymentStatus(PaymentStatus.PENDING)
            .providerReference(null)
            .paidAt(null)
            .build();
        return paymentRepository.save(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getLatestPaymentForOrder(Long orderId) {
        Payment payment = getLatestPaymentEntity(orderId);
        return paymentConverter.toResponse(payment);
    }

    @Override
    @Transactional
    public void processPaymentForOrder(Order order) {
        // call payment gateway to process payment
        // if successful, update payment status to SUCCESS and set paidAt to current time
        if (true) {
            // simulate payment gateway response
            Payment payment = getLatestPaymentEntity(order.getId());
            paymentValidator.validatePendingPayment(payment);
            payment.setPaymentStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(Instant.now());
            paymentRepository.save(payment);
        } else {
            throw new PaymentProcessingException("Payment processing failed");
        }
    }

    @Override
    @Transactional
    public void updatePendingPaymentAmount(Long orderId, BigDecimal amount) {
        paymentValidator.validateAmount(amount);
        Payment payment = getLatestPaymentEntity(orderId);
        paymentValidator.validatePendingPayment(payment);
        payment.setAmount(amount);
        paymentRepository.saveAndFlush(payment);
    }

    private Payment getLatestPaymentEntity(Long orderId) {
        return paymentRepository
            .findFirstByOrderIdOrderByIdDesc(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }
}
