package com.example.demo.payment.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.demo.order.enums.CurrencyCode;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentResponse {
    private Long id;
    private PaymentMethod paymentMethod;
    private String providerReference;
    private BigDecimal amount;
    private PaymentStatus paymentStatus;
    private LocalDateTime paidAt;
    private Long orderId;
    private CurrencyCode currency;
}
