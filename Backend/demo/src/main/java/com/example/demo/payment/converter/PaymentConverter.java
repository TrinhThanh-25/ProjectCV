package com.example.demo.payment.converter;

import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PaymentConverter {

    public PaymentResponse toResponse(Payment payment) {
        PaymentResponse paymentResponse = new PaymentResponse();
        paymentResponse.setId(payment.getId());
        paymentResponse.setPaymentMethod(payment.getPaymentMethod());
        paymentResponse.setProviderReference(payment.getProviderReference());
        paymentResponse.setAmount(payment.getAmount());
        paymentResponse.setPaymentStatus(payment.getPaymentStatus());
        paymentResponse.setPaidAt(payment.getPaidAt());
        paymentResponse.setOrderId(payment.getOrder() == null ? null : payment.getOrder().getId());
        paymentResponse.setCurrency(
                payment.getOrder() == null || payment.getOrder().getCheckout() == null
                        ? null
                        : payment.getOrder().getCheckout().getCurrency()
        );
        return paymentResponse;
    }

    public List<PaymentResponse> toResponseList(List<Payment> entities) {
        return entities.stream().map(this::toResponse).toList();
    }
}
