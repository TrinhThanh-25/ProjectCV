package com.example.demo.promotion.entity;

import com.example.demo.cart.entity.Cart;
import com.example.demo.promotion.enums.DiscountType;
import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "platform_vouchers")
@Getter
@Setter
public class PlatformVoucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title")
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "voucher_code", unique = true)
    private String voucherCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type")
    private DiscountType discountType;

    @Column(name = "discount_value")
    private BigDecimal discountValue;

    @Column(name = "minimum_spend")
    private BigDecimal minimumSpend;

    @Column(name = "maximum_discount")
    private BigDecimal maximumDiscount;

    @Column(name = "valid_from")
    private LocalDateTime validFrom;

    @Column(name = "valid_until")
    private LocalDateTime validUntil;

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @OneToMany(mappedBy = "platformVoucher")
    private List<UserPlatformVoucher> userPlatformVouchers;

    @OneToMany(mappedBy = "platformVoucher")
    private List<PlatformVoucherRedemption> redemptions;

    @OneToMany(mappedBy = "platformVoucher")
    private List<Cart> carts;
}
