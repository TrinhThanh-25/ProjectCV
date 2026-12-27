package com.trinhthanh.marketplace.cart.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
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

/** One Variant in a User's Cart with its quantity and selection (CONTEXT.md: Cart item). {@code createdAt} is when it was added. */
@Entity
@Table(name = "cart_items")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class CartItem {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from a Cart item to its User. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private boolean selected;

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

    private CartItem(UUID userId, UUID variantId, int quantity) {
        this.userId = userId;
        this.variantId = variantId;
        this.quantity = quantity;
        this.selected = true;
    }

    /** A new item, selected. */
    public static CartItem create(UUID userId, UUID variantId, int quantity) {
        return new CartItem(userId, variantId, quantity);
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    /** Moves the item to another Variant of its Product; it starts again at quantity 1. */
    public void switchVariant(UUID variantId) {
        this.variantId = variantId;
        this.quantity = 1;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof CartItem that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return CartItem.class.hashCode();
    }
}
