package com.example.demo.promotion.entity;

import com.example.demo.promotion.enums.RedemptionStatus;
import lombok.Getter;
import lombok.Setter;

import com.example.demo.order.entity.Checkout;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "platform_voucher_redemptions")
@Getter
@Setter
public class PlatformVoucherRedemption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "applied_discount")
    private BigDecimal appliedDiscount;

    @Column(name = "redeemed_at")
    private LocalDateTime redeemedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "redemption_status")
    private RedemptionStatus redemptionStatus;

    @ManyToOne
    @JoinColumn(name = "platform_voucher_id")
    private PlatformVoucher platformVoucher;

    @ManyToOne
    @JoinColumn(name = "checkout_id")
    private Checkout checkout;
}
