package com.example.demo.payment.converter;

import static com.example.demo.testdata.payment.PaymentTestData.pendingPayment;
import static com.example.demo.testdata.payment.PaymentTestData.successfulPayment;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentConverterTest {

    private final PaymentConverter converter = new PaymentConverter();

    private final LocalDateTime paidAt = LocalDateTime.of(2025, 1, 1, 12, 0);

    @Test
    void toResponseList_shouldMapEachPaymentInInputOrder() {
        Payment second = pendingPayment();
        second.setId(2L);
        second.setOrder(null);
        second.setAmount(BigDecimal.ZERO);

        List<PaymentResponse> result = converter.toResponseList(List.of(payment(), second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    PaymentResponse.builder()
                        .id(9L)
                        .orderId(6L)
                        .amount(new BigDecimal("95"))
                        .paymentMethod(PaymentMethod.MOMO)
                        .paymentStatus(PaymentStatus.SUCCESS)
                        .providerReference("provider-ref")
                        .paidAt(paidAt)
                        .build(),
                    PaymentResponse.builder()
                        .id(2L)
                        .amount(BigDecimal.ZERO)
                        .paymentMethod(PaymentMethod.MOMO)
                        .paymentStatus(PaymentStatus.PENDING)
                        .build()
                )
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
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
