package com.example.demo.promotion.entity;

import com.example.demo.cart.entity.CartShopVoucher;
import lombok.Getter;
import lombok.Setter;

import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.shop.entity.Shop;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "shop_vouchers", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"shop_id", "voucher_code"})
})
@Getter
@Setter
public class ShopVoucher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title")
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "voucher_code")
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

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;

    @OneToMany(mappedBy = "shopVoucher")
    private List<ShopVoucherRedemption> redemptions;

    @OneToMany(mappedBy = "shopVoucher")
    private List<CartShopVoucher> cartSelections;
}
