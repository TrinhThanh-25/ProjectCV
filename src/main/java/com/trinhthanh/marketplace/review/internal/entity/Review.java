package com.trinhthanh.marketplace.review.internal.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
 * A Buyer's Review of one Order item (CONTEXT.md: Review). It holds the reviewer's display name and Avatar as they were
 * when it was written. The IDs are plain IDs: they name rows of other modules, and the copy outlives any change to them.
 */
@Entity
@Table(name = "reviews")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Review {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "order_item_id", nullable = false, updatable = false)
    private UUID orderItemId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    private short rating;

    private @Nullable String comment;

    @Column(name = "image_count", nullable = false)
    private short imageCount;

    @Column(name = "reviewer_name", nullable = false)
    private String reviewerName;

    @Column(name = "reviewer_avatar_image_id")
    private @Nullable UUID reviewerAvatarImageId;

    @OneToMany(mappedBy = "review", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id.position")
    private List<ReviewImage> images = new ArrayList<>();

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

    /** A new Review of the Order item, with its photos in order. {@code comment} is already trimmed, or null. */
    public static Review create(
            ReviewableItem item,
            short rating,
            @Nullable String comment,
            List<UUID> imageIds,
            String reviewerName,
            @Nullable UUID reviewerAvatarImageId) {
        Review review = new Review();
        review.orderItemId = item.getId();
        review.buyerId = item.getBuyerId();
        review.productId = item.getProductId();
        review.shopId = item.getShopId();
        review.rating = rating;
        review.comment = comment;
        review.imageCount = (short) imageIds.size();
        review.reviewerName = reviewerName;
        review.reviewerAvatarImageId = reviewerAvatarImageId;
        for (int position = 0; position < imageIds.size(); position++) {
            review.images.add(new ReviewImage(review, (short) position, imageIds.get(position)));
        }
        return review;
    }

    /** Drops the photos. Flush before {@link #replace}: the new rows reuse the old positions. */
    public void clearImages() {
        images.clear();
    }

    /** Replaces what the Buyer wrote and the reviewer snapshot, with the photos in order. {@code comment} is already trimmed, or null. */
    public void replace(
            short rating,
            @Nullable String comment,
            List<UUID> imageIds,
            String reviewerName,
            @Nullable UUID reviewerAvatarImageId,
            Instant now) {
        this.rating = rating;
        this.comment = comment;
        this.imageCount = (short) imageIds.size();
        this.reviewerName = reviewerName;
        this.reviewerAvatarImageId = reviewerAvatarImageId;
        this.updatedAt = now; // always dirty, so @Version guards every edit
        for (int position = 0; position < imageIds.size(); position++) {
            images.add(new ReviewImage(this, (short) position, imageIds.get(position)));
        }
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Review that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Review.class.hashCode();
    }
}
