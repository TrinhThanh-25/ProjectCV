package com.example.demo.promotion.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.order.entity.Order;
import com.example.demo.promotion.enums.RedemptionStatus;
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
@Table(name = "shop_voucher_redemptions")
@Getter
@Setter
public class ShopVoucherRedemption {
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
    @JoinColumn(name = "shop_voucher_id")
    private ShopVoucher shopVoucher;

    @ManyToOne
    @JoinColumn(name = "order_id")
    private Order order;
}
