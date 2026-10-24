package com.example.demo.promotion.entity;

import com.example.demo.order.entity.Checkout;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "platform_voucher_redemptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PlatformVoucherRedemption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "applied_discount")
    @NotNull
    @Positive
    @Digits(integer = 36, fraction = 2)
    private BigDecimal appliedDiscount;

    @Column(name = "redeemed_at", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant redeemedAt;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "platform_voucher_id", nullable = false)
    @NotNull
    private PlatformVoucher platformVoucher;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "checkout_id", nullable = false, unique = true)
    @NotNull
    private Checkout checkout;
}
