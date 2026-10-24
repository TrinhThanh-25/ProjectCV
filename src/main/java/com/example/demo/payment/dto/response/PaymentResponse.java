package com.example.demo.payment.dto.response;

import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PaymentResponse {

    private Long id;
    private PaymentMethod paymentMethod;
    private String providerReference;
    private BigDecimal amount;
    private PaymentStatus paymentStatus;
    private Instant paidAt;
    private Long orderId;
}
