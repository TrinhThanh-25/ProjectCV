package com.example.demo.promotion.entity;

import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.shop.entity.Shop;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
    name = "shop_vouchers",
    uniqueConstraints = { @UniqueConstraint(columnNames = { "shop_id", "voucher_code" }) }
)
@Getter
@Setter
public class ShopVoucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "title")
    @NotBlank
    @Size(max = 255)
    private String title;

    @Column(name = "description")
    @Size(max = 255)
    private String description;

    @Column(name = "voucher_code")
    @NotBlank
    @Size(max = 255)
    private String voucherCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type")
    @NotNull
    private DiscountType discountType;

    @Column(name = "discount_value")
    @NotNull
    @Positive
    @Digits(integer = 36, fraction = 2)
    private BigDecimal discountValue;

    @Column(name = "minimum_spend")
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal minimumSpend;

    @Column(name = "maximum_discount")
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal maximumDiscount;

    @Column(name = "valid_from")
    private LocalDateTime validFrom;

    @Column(name = "valid_until")
    private LocalDateTime validUntil;

    @Column(name = "usage_limit")
    @PositiveOrZero
    private Integer usageLimit;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;

    @OneToMany(mappedBy = "shopVoucher", fetch = FetchType.LAZY)
    private List<ShopVoucherRedemption> redemptions;

    @OneToMany(mappedBy = "shopVoucher", fetch = FetchType.LAZY)
    private List<CartShopVoucher> cartSelections;

    @JsonIgnore
    @AssertTrue(message = "Valid-until must not precede valid-from")
    public boolean isValidityPeriodValid() {
        return validFrom == null || validUntil == null || !validUntil.isBefore(validFrom);
    }

    @JsonIgnore
    @AssertTrue(message = "Voucher discount configuration is invalid")
    public boolean isDiscountConfigurationValid() {
        return VoucherUtils.isDiscountConfigurationValid(
            discountType,
            discountValue,
            minimumSpend,
            maximumDiscount
        );
    }
}
