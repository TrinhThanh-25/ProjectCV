package com.example.demo.payment.converter;

import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PaymentConverter {

    public Payment toEntity(PaymentRequest paymentRequest) {
        Payment payment = new Payment();
        payment.setPaymentMethod(paymentRequest.getPaymentMethod());
        payment.setProviderReference(paymentRequest.getProviderReference());
        payment.setAmount(paymentRequest.getAmount());
        payment.setPaymentStatus(paymentRequest.getPaymentStatus());
        payment.setPaidAt(paymentRequest.getPaidAt());
        return payment;
    }

    public PaymentResponse toResponse(Payment payment) {
        PaymentResponse paymentResponse = new PaymentResponse();
        paymentResponse.setId(payment.getId());
        paymentResponse.setPaymentMethod(payment.getPaymentMethod());
        paymentResponse.setProviderReference(payment.getProviderReference());
        paymentResponse.setAmount(payment.getAmount());
        paymentResponse.setPaymentStatus(payment.getPaymentStatus());
        paymentResponse.setPaidAt(payment.getPaidAt());
        paymentResponse.setCheckoutId(payment.getCheckout() == null ? null : payment.getCheckout().getId());
        return paymentResponse;
    }

    public List<PaymentResponse> toResponseList(List<Payment> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            PaymentRequest paymentRequest,
            Payment payment
    ) {
        payment.setPaymentMethod(paymentRequest.getPaymentMethod());
        payment.setProviderReference(paymentRequest.getProviderReference());
        payment.setAmount(paymentRequest.getAmount());
        payment.setPaymentStatus(paymentRequest.getPaymentStatus());
        payment.setPaidAt(paymentRequest.getPaidAt());
    }
}
