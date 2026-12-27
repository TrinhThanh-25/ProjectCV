package com.trinhthanh.marketplace.review.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** One photo of a {@link Review}, at a position. A child row: it is reached through its Review. */
@Entity
@Table(name = "review_images")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class ReviewImage {

    @EmbeddedId
    private Key id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("reviewId")
    private Review review;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    ReviewImage(Review review, short position, UUID imageId) {
        this.review = review;
        this.id = new Key(null, position);
        this.imageId = imageId;
    }

    @Override
    public boolean equals(Object other) {
        return this == other
                || (other instanceof ReviewImage that && imageId.equals(that.imageId) && review.equals(that.review));
    }

    @Override
    public int hashCode() {
        return ReviewImage.class.hashCode();
    }

    /** The primary key: the Review's ID and the photo's position. */
    @Embeddable
    public record Key(@Column(name = "review_id") @Nullable UUID reviewId, short position) implements Serializable {}
}
