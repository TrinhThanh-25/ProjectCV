package com.example.demo.payment.converter;

import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PaymentConverter {

    public PaymentResponse toResponse(Payment payment) {
        return PaymentResponse.builder()
            .id(payment.getId())
            .paymentMethod(payment.getPaymentMethod())
            .providerReference(payment.getProviderReference())
            .amount(payment.getAmount())
            .paymentStatus(payment.getPaymentStatus())
            .paidAt(payment.getPaidAt())
            .orderId(payment.getOrder() == null ? null : payment.getOrder().getId())
            .build();
    }

    public List<PaymentResponse> toResponseList(List<Payment> entities) {
        return entities.stream().map(this::toResponse).toList();
    }
}
