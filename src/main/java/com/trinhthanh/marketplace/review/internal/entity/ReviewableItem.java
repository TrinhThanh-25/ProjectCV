package com.trinhthanh.marketplace.review.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/**
 * An Order item of a completed Order that its Buyer may review. Its ID is the Order item's. Rows are written by the
 * repository's {@code ON CONFLICT DO NOTHING} insert, never through this entity: it is only read back. The IDs are
 * plain IDs: they name rows of other modules, and the copy outlives any change to them.
 */
@Entity
@Table(name = "reviewable_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class ReviewableItem {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "product_name", nullable = false, updatable = false)
    private String productName;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "option_values", nullable = false, updatable = false, columnDefinition = "text[]")
    private List<String> optionValues = new ArrayList<>();

    @Column(name = "image_id", updatable = false)
    private @Nullable UUID imageId;

    @Column(name = "completed_at", nullable = false, updatable = false)
    private Instant completedAt;

    @Column(name = "window_ends_at", nullable = false, updatable = false)
    private Instant windowEndsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ReviewableItem that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return ReviewableItem.class.hashCode();
    }
}
