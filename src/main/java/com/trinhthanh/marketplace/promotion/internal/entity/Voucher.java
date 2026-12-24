package com.trinhthanh.marketplace.promotion.internal.entity;

import com.trinhthanh.marketplace.promotion.internal.entity.enums.DiscountType;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.PlatformKind;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * A Voucher (CONTEXT.md: Voucher): a Platform voucher or a Shop voucher. The code and the owner never change. Amounts
 * are whole dong in the currency; {@code discountValue} is a percentage for {@code PERCENTAGE}.
 */
@Entity
@Table(name = "vouchers")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Voucher {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private VoucherKind kind;

    /** A plain ID: set exactly when the kind is {@code SHOP}. */
    @Column(name = "shop_id", updatable = false)
    private @Nullable UUID shopId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform_kind", updatable = false)
    private @Nullable PlatformKind platformKind;

    @Column(nullable = false, updatable = false)
    private String code;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false)
    private BigDecimal discountValue;

    @Column(name = "min_spend", nullable = false)
    private BigDecimal minSpend;

    @Column(name = "max_discount")
    private @Nullable BigDecimal maxDiscount;

    @Column(name = "usage_limit")
    private @Nullable Integer usageLimit;

    /** Moved only by the guarded UPDATEs of a Redemption and its release, never by an entity write. */
    @Column(name = "used_count", nullable = false, updatable = false)
    private int usedCount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_until", nullable = false)
    private Instant validUntil;

    @Column(name = "deactivated_at")
    private @Nullable Instant deactivatedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private @Nullable UUID createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private @Nullable UUID updatedBy;

    @Version
    private long version;

    private Voucher(
            VoucherKind kind,
            @Nullable UUID shopId,
            @Nullable PlatformKind platformKind,
            String code,
            String currency) {
        this.kind = kind;
        this.shopId = shopId;
        this.platformKind = platformKind;
        this.code = code;
        this.currency = currency;
    }

    /** A Platform voucher with no use yet. The caller has validated the terms. */
    public static Voucher platform(
            PlatformKind platformKind,
            String code,
            String currency,
            String title,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minSpend,
            @Nullable BigDecimal maxDiscount,
            @Nullable Integer usageLimit,
            Instant validFrom,
            Instant validUntil) {
        Voucher voucher = new Voucher(VoucherKind.PLATFORM, null, platformKind, code, currency);
        voucher.edit(title, discountType, discountValue, minSpend, maxDiscount, usageLimit, validFrom, validUntil);
        return voucher;
    }

    /** A Shop voucher with no use yet. The caller has validated the terms. */
    public static Voucher shop(
            UUID shopId,
            String code,
            String currency,
            String title,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minSpend,
            @Nullable BigDecimal maxDiscount,
            @Nullable Integer usageLimit,
            Instant validFrom,
            Instant validUntil) {
        Voucher voucher = new Voucher(VoucherKind.SHOP, shopId, null, code, currency);
        voucher.edit(title, discountType, discountValue, minSpend, maxDiscount, usageLimit, validFrom, validUntil);
        return voucher;
    }

    /** Replaces every editable term. */
    public void edit(
            String title,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minSpend,
            @Nullable BigDecimal maxDiscount,
            @Nullable Integer usageLimit,
            Instant validFrom,
            Instant validUntil) {
        this.title = title;
        this.discountType = discountType;
        this.discountValue = discountValue;
        this.minSpend = minSpend;
        this.maxDiscount = maxDiscount;
        this.usageLimit = usageLimit;
        this.validFrom = validFrom;
        this.validUntil = validUntil;
    }

    /**
     * Whether these terms leave the money terms of a used Voucher as they are: the discount type, value, minimum spend
     * and maximum discount unchanged, and the end not moved earlier. Title, a later end and the usage limit may change.
     */
    public boolean keepsMoneyTerms(
            DiscountType type, BigDecimal value, BigDecimal minimum, @Nullable BigDecimal maximum, Instant until) {
        return discountType == type
                && discountValue.compareTo(value) == 0
                && minSpend.compareTo(minimum) == 0
                && (maxDiscount == null ? maximum == null : maximum != null && maxDiscount.compareTo(maximum) == 0)
                && !until.isBefore(validUntil);
    }

    /** Stops the Voucher for good. Repeating it keeps the first time. */
    public void deactivate(Instant now) {
        if (deactivatedAt == null) {
            deactivatedAt = now;
        }
    }

    public boolean isDeactivated() {
        return deactivatedAt != null;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Voucher that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Voucher.class.hashCode();
    }
}
