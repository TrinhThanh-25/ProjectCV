package com.trinhthanh.marketplace.cart.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** The Shop voucher applied to one Shop's items in a {@link Cart}. A child of the Cart, reached only through it. */
@Entity
@Table(name = "cart_shop_vouchers")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class CartShopVoucher {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** Plain IDs: nothing navigates from here to the Shop or the Voucher, which other modules own. */
    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    @Column(name = "voucher_id", nullable = false)
    private UUID voucherId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    CartShopVoucher(UUID shopId, UUID voucherId) {
        this.shopId = shopId;
        this.voucherId = voucherId;
    }

    void replaceWith(UUID voucherId) {
        this.voucherId = voucherId;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof CartShopVoucher that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return CartShopVoucher.class.hashCode();
    }
}
