package com.example.demo.payment.converter;

import static com.example.demo.testdata.payment.PaymentTestData.pendingPayment;
import static com.example.demo.testdata.payment.PaymentTestData.successfulPayment;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PaymentConverterTest {

    private final PaymentConverter converter = new PaymentConverter();

    private final Instant paidAt = Instant.parse("2025-01-01T05:00:00Z");

    @Test
    void toResponse_shouldMapSuccessfulPaymentFields() {
        PaymentResponse result = converter.toResponse(payment());

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                PaymentResponse.builder()
                    .id(9L)
                    .orderId(6L)
                    .amount(new BigDecimal("95"))
                    .paymentMethod(PaymentMethod.MOMO)
                    .paymentStatus(PaymentStatus.SUCCESS)
                    .providerReference("provider-ref")
                    .paidAt(paidAt)
                    .build()
            );
    }

    @Test
    void toResponse_shouldPreserveMissingOrderAndPendingPaymentFields() {
        Payment second = pendingPayment();
        second.setId(2L);
        second.setOrder(null);
        second.setAmount(BigDecimal.ZERO);

        PaymentResponse result = converter.toResponse(second);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                PaymentResponse.builder()
                    .id(2L)
                    .amount(BigDecimal.ZERO)
                    .paymentMethod(PaymentMethod.MOMO)
                    .paymentStatus(PaymentStatus.PENDING)
                    .build()
            );
    }

    private Payment payment() {
        Payment payment = successfulPayment();
        payment.setId(9L);
        payment.setAmount(new BigDecimal("95"));
        payment.setProviderReference("provider-ref");
        payment.setPaidAt(paidAt);
        return payment;
    }
}
