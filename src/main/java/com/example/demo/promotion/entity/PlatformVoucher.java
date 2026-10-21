package com.example.demo.promotion.entity;

import com.example.demo.cart.entity.Cart;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.promotion.util.VoucherUtils;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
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
@Table(name = "platform_vouchers")
@Getter
@Setter
public class PlatformVoucher {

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

    @Column(name = "voucher_code", unique = true)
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

    @OneToMany(mappedBy = "platformVoucher", fetch = FetchType.LAZY)
    private List<UserPlatformVoucher> userPlatformVouchers;

    @OneToMany(mappedBy = "platformVoucher", fetch = FetchType.LAZY)
    private List<PlatformVoucherRedemption> redemptions;

    @OneToMany(mappedBy = "platformVoucher", fetch = FetchType.LAZY)
    private List<Cart> carts;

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
