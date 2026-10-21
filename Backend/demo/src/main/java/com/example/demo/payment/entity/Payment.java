package com.example.demo.payment.entity;

import com.example.demo.order.entity.Order;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "payments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method")
    @NotNull
    private PaymentMethod paymentMethod;

    @Column(name = "provider_reference", unique = true)
    @Size(max = 255)
    private String providerReference;

    @Column(name = "amount")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    @NotNull
    private PaymentStatus paymentStatus;

    @Column(name = "paid_at")
    @PastOrPresent
    private LocalDateTime paidAt;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @NotNull
    private Order order;

    @JsonIgnore
    @AssertTrue(message = "Successful payment must have a paid-at timestamp")
    public boolean isSuccessfulPaymentTimestampValid() {
        return paymentStatus != PaymentStatus.SUCCESS || paidAt != null;
    }
}
