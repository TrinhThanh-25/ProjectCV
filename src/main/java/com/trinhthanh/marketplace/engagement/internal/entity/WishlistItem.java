package com.trinhthanh.marketplace.engagement.internal.entity;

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

/**
 * One Product a User saved (CONTEXT.md: Wishlist). {@code createdAt} is when it was saved. Rows are written by the
 * repository's {@code ON CONFLICT DO NOTHING} insert, never through this entity: it is only read back.
 */
@Entity
@Table(name = "wishlist_items")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class WishlistItem {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from a Wishlist item to its User. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** A plain ID: a JPA association never crosses modules. */
    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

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

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof WishlistItem that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return WishlistItem.class.hashCode();
    }
}
