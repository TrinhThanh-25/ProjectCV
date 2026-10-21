package com.example.demo.payment.validator;

import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.exception.InvalidPaymentAmountException;
import com.example.demo.payment.exception.InvalidPaymentStateException;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class PaymentValidator {

    public void validatePaymentRequest(PaymentRequest request) {
        if (request == null || request.getPaymentMethod() == null) {
            throw new BusinessValidationException("Payment method is required");
        }
    }

    public void validatePendingPayment(Payment payment) {
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new InvalidPaymentStateException("Only pending payments can be completed");
        }
    }

    public void validateOrderForPayment(Order order) {
        if (order == null || order.getId() == null) {
            throw new InvalidOrderStateException("Order must be saved before creating payment");
        }
        if (
            order.getPayableTotal() == null ||
            order.getPayableTotal().compareTo(BigDecimal.ZERO) < 0
        ) {
            throw new InvalidOrderTotalException("Order payable total is invalid");
        }
    }

    public void validateRetryAllowed(Payment payment) {
        if (payment.getPaymentStatus() != PaymentStatus.FAILED) {
            throw new InvalidPaymentStateException(
                "A pending or successful payment already exists for order"
            );
        }
    }

    public void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new InvalidPaymentAmountException("Payment amount must be non-negative");
        }
    }
}
