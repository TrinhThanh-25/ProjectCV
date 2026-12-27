package com.trinhthanh.marketplace.cart.internal.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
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

/**
 * A User's Cart header: the vouchers applied to it, one Platform voucher and one Shop voucher per Shop (CONTEXT.md:
 * Cart). Created on the User's first apply. The Cart items are {@link CartItem}s of the same User.
 */
@Entity
@Table(name = "carts")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Cart {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "platform_voucher_id")
    private @Nullable UUID platformVoucherId;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "cart_id", nullable = false, updatable = false)
    private List<CartShopVoucher> shopVouchers = new ArrayList<>();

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

    private Cart(UUID userId) {
        this.userId = userId;
    }

    /** A Cart with nothing applied. */
    public static Cart create(UUID userId) {
        return new Cart(userId);
    }

    /** Applies this Platform voucher, replacing any earlier one. */
    public void applyPlatform(UUID voucherId) {
        this.platformVoucherId = voucherId;
    }

    public void removePlatform() {
        this.platformVoucherId = null;
    }

    /** Applies this voucher to the Shop, replacing any earlier one. */
    public void applyShop(UUID shopId, UUID voucherId) {
        Optional<CartShopVoucher> existing =
                shopVouchers.stream().filter(v -> v.getShopId().equals(shopId)).findFirst();
        if (existing.isPresent()) {
            existing.get().replaceWith(voucherId);
        } else {
            shopVouchers.add(new CartShopVoucher(shopId, voucherId));
        }
    }

    public void removeShop(UUID shopId) {
        shopVouchers.removeIf(v -> v.getShopId().equals(shopId));
    }

    /** A checkout used the Platform voucher and the vouchers of these Shops, so they leave the Cart. */
    public void clearAfterCheckout(Collection<UUID> checkedOutShops) {
        platformVoucherId = null;
        shopVouchers.removeIf(v -> checkedOutShops.contains(v.getShopId()));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Cart that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Cart.class.hashCode();
    }
}
