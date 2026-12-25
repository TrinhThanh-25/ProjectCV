package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.profileread.ProfileReadApi;
import com.trinhthanh.marketplace.identity.profileread.ProfileView;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.review.exception.ReviewErrorCode;
import com.trinhthanh.marketplace.review.internal.entity.Review;
import com.trinhthanh.marketplace.review.internal.entity.ReviewableItem;
import com.trinhthanh.marketplace.review.internal.repository.RatingTotals;
import com.trinhthanh.marketplace.review.internal.repository.ReviewRepository;
import com.trinhthanh.marketplace.review.internal.repository.ReviewableItemRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to write a Review, in one transaction that also claims the request's {@code Idempotency-Key}. A unique violation on the Order item rolls it back and surfaces to
 * {@link ReviewService}, which answers it outside any transaction (transactions.md#propagation-and-isolation).
 */
@Service
class ReviewWriter {

    private static final Logger log = LoggerFactory.getLogger(ReviewWriter.class);

    private final ReviewRepository reviews;
    private final ReviewableItemRepository items;
    private final MediaApi media;
    private final ProfileReadApi profiles;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;
    private final IdempotencyApi idempotency;

    ReviewWriter(
            ReviewRepository reviews,
            ReviewableItemRepository items,
            MediaApi media,
            ProfileReadApi profiles,
            ApplicationEventPublisher publisher,
            Clock clock,
            IdempotencyApi idempotency) {
        this.reviews = reviews;
        this.items = items;
        this.media = media;
        this.profiles = profiles;
        this.publisher = publisher;
        this.clock = clock;
        this.idempotency = idempotency;
    }

    /**
     * Checks eligibility in the spec's order, then inserts the Review and counts it in its Product's totals. The
     * flush makes a race loser's violation surface here, before the statistics are touched, which keeps the lock order:
     * the review row, then the statistics row.
     */
    @Transactional
    ReviewView create(UserId buyer, UUID orderItemId, ReviewDetails details, IdempotentRequest key) {
        // The key is claimed in this transaction: a refused attempt leaves it free, a retry replays the first Review.
        return idempotency.execute(
                IdempotencyApi.scope(buyer.value(), "review-create"),
                key,
                ReviewView.class,
                () -> write(buyer, orderItemId, details));
    }

    private ReviewView write(UserId buyer, UUID orderItemId, ReviewDetails details) {
        ReviewableItem item = items.findByIdAndBuyerId(orderItemId, buyer.value())
                .orElseThrow(() -> new ResourceNotFoundException(ReviewErrorCode.REVIEW_ORDER_ITEM_NOT_FOUND));
        if (reviews.existsByOrderItemId(orderItemId)) {
            throw new DomainException(ReviewErrorCode.REVIEW_ALREADY_EXISTS);
        }
        Instant now = clock.instant();
        if (!now.isBefore(item.getWindowEndsAt())) {
            throw new DomainException(ReviewErrorCode.REVIEW_WINDOW_CLOSED);
        }
        requireUsable(buyer, details);
        ProfileView profile = profiles.profileOf(buyer);
        Review review = reviews.saveAndFlush(Review.create(
                item,
                (short) details.rating(),
                details.comment(),
                details.imageIds(),
                profile.displayName(),
                profile.avatarImageId()));
        RatingTotals totals = reviews.addReview(item.getProductId(), item.getShopId(), details.rating(), now);
        publisher.publishEvent(new ProductRatingChangedEvent(
                item.getProductId(),
                item.getShopId(),
                totals.getRatingSum(),
                totals.getRatingCount(),
                totals.getVersion()));
        log.info(
                "Review {} created by {} for Product {}, {} stars",
                review.getId(),
                buyer.value(),
                item.getProductId(),
                details.rating());
        return ReviewView.of(review, item);
    }

    /**
     * Replaces the caller's Review whole. Checks in the spec's order: ownership, window, images. The Review is flushed
     * before the statistics statement, so the lock order holds: the review row, then the statistics row. An overlapping
     * edit fails the {@code @Version} check and surfaces as 409 {@code CONCURRENT_MODIFICATION}.
     */
    @Transactional
    ReviewView edit(UserId buyer, UUID reviewId, ReviewDetails details) {
        Review review = reviews.findByIdAndBuyerId(reviewId, buyer.value())
                .orElseThrow(() -> new ResourceNotFoundException(ReviewErrorCode.REVIEW_NOT_FOUND));
        ReviewableItem item = items.findByIdAndBuyerId(review.getOrderItemId(), buyer.value())
                .orElseThrow(() -> new ResourceNotFoundException(ReviewErrorCode.REVIEW_NOT_FOUND));
        Instant now = clock.instant();
        if (!now.isBefore(item.getWindowEndsAt())) {
            throw new DomainException(ReviewErrorCode.REVIEW_WINDOW_CLOSED);
        }
        requireUsable(buyer, details);
        ProfileView profile = profiles.profileOf(buyer);
        int oldRating = review.getRating();
        review.clearImages();
        reviews.flush(); // the new photos reuse the old positions
        review.replace(
                (short) details.rating(),
                details.comment(),
                details.imageIds(),
                profile.displayName(),
                profile.avatarImageId(),
                now);
        reviews.saveAndFlush(review);
        if (oldRating != details.rating()) {
            RatingTotals totals = reviews.changeRating(item.getProductId(), oldRating, details.rating(), now);
            publisher.publishEvent(new ProductRatingChangedEvent(
                    item.getProductId(),
                    item.getShopId(),
                    totals.getRatingSum(),
                    totals.getRatingCount(),
                    totals.getVersion()));
        }
        log.info(
                "Review {} edited by {} for Product {}, {} stars",
                review.getId(),
                buyer.value(),
                item.getProductId(),
                details.rating());
        return ReviewView.of(review, item);
    }

    private void requireUsable(UserId buyer, ReviewDetails details) {
        var ids = new HashSet<>(details.imageIds());
        if (ids.size() != details.imageIds().size()) {
            throw new DomainException(ReviewErrorCode.REVIEW_IMAGE_INVALID);
        }
        try {
            media.requireUsable(ids, buyer.value());
        } catch (DomainException e) {
            if (e.code() == MediaErrorCode.MEDIA_IMAGE_NOT_USABLE) {
                throw new DomainException(ReviewErrorCode.REVIEW_IMAGE_INVALID);
            }
            throw e;
        }
    }
}
