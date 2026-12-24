package com.trinhthanh.marketplace.order.internal.entity;

import com.trinhthanh.marketplace.shared.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** One purchase from the Cart (CONTEXT.md: Checkout). It has no status: its Orders and its Payment carry that. */
@Entity
@Table(name = "checkouts")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Checkout {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    /** The code of the Platform voucher this Checkout took, kept after the voucher changes. Null when it took none. */
    @Column(name = "platform_voucher_code", updatable = false)
    private @Nullable String platformVoucherCode;

    /** The whole Platform discount, which the Checkout's Orders take as shares. In the Money's currency, VND. */
    @Column(name = "platform_discount_total", nullable = false, updatable = false)
    private BigDecimal platformDiscountTotal = BigDecimal.ZERO;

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

    private Checkout(UUID buyerId, Instant placedAt) {
        this.buyerId = buyerId;
        this.placedAt = placedAt;
    }

    public static Checkout place(UUID buyerId, Instant placedAt) {
        return new Checkout(buyerId, placedAt);
    }

    /** A Checkout that used a Platform voucher. */
    public static Checkout place(UUID buyerId, Instant placedAt, String platformVoucherCode, Money platformDiscount) {
        Checkout checkout = new Checkout(buyerId, placedAt);
        checkout.platformVoucherCode = platformVoucherCode;
        checkout.platformDiscountTotal = platformDiscount.amount();
        return checkout;
    }

    public Money getPlatformDiscountTotal() {
        return new Money(platformDiscountTotal, Money.VND);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Checkout that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Checkout.class.hashCode();
    }
}
