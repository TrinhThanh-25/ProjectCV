package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.review.internal.entity.Review;
import com.trinhthanh.marketplace.review.internal.entity.ReviewImage;
import com.trinhthanh.marketplace.review.internal.entity.ReviewableItem;
import com.trinhthanh.marketplace.review.internal.repository.RatingBreakdown;
import com.trinhthanh.marketplace.review.internal.repository.ReviewImageRepository;
import com.trinhthanh.marketplace.review.internal.repository.ReviewRepository;
import com.trinhthanh.marketplace.review.internal.repository.ReviewableItemRepository;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads Reviews: a Buyer's own, a Product's for anyone, and a Product's rating statistics. A page costs three
 * statements whatever it holds: the Reviews, their photos and their Order items.
 */
@Service
public class ReviewQueryService {

    private final ReviewRepository reviews;
    private final ReviewImageRepository photos;
    private final ReviewableItemRepository items;

    ReviewQueryService(ReviewRepository reviews, ReviewImageRepository photos, ReviewableItemRepository items) {
        this.reviews = reviews;
        this.photos = photos;
        this.items = items;
    }

    /** A page of the Buyer's own Reviews, newest first. The cursor has already been checked by the caller. */
    @Transactional(readOnly = true)
    public KeysetPage<ReviewListItem> mine(UserId buyer, KeysetPageRequest page) {
        Limit limit = Limit.of(page.size() + 1);
        List<Review> rows;
        if (page.cursor() == null) {
            rows = reviews.firstPageOfBuyer(buyer.value(), limit);
        } else {
            ReviewCursor after = ReviewCursor.decode(page.cursor());
            rows = reviews.pageOfBuyerAfter(buyer.value(), after.createdAt(), after.id(), limit);
        }
        return toPage(rows, page.size());
    }

    /** A page of the Product's Reviews of these stars (all when none) and, if {@code withImages}, with a photo, newest first, whatever the Product's or the reviewer's status. An unknown Product has none. */
    @Transactional(readOnly = true)
    public KeysetPage<ReviewListItem> ofProduct(
            UUID productId, Set<Integer> ratings, boolean withImages, KeysetPageRequest page) {
        Collection<Integer> stars = ratings.isEmpty() ? List.of(1, 2, 3, 4, 5) : ratings;
        Limit limit = Limit.of(page.size() + 1);
        List<Review> rows;
        if (page.cursor() == null) {
            rows = reviews.firstPageOfProduct(productId, stars, withImages, limit);
        } else {
            ReviewCursor after = ReviewCursor.decode(page.cursor());
            rows = reviews.pageOfProductAfter(productId, stars, withImages, after.createdAt(), after.id(), limit);
        }
        return toPage(rows, page.size());
    }

    /** The Product's average (sum ÷ count, half-up to one decimal), count and star counts; zeros and no average for none. */
    @Transactional(readOnly = true)
    public ReviewStatisticsView statistics(UUID productId) {
        RatingBreakdown totals = reviews.breakdownOf(productId).orElse(null);
        if (totals == null || totals.getRatingCount() == 0) {
            return new ReviewStatisticsView(null, 0, Map.of(1, 0L, 2, 0L, 3, 0L, 4, 0L, 5, 0L));
        }
        BigDecimal average = BigDecimal.valueOf(totals.getRatingSum())
                .divide(BigDecimal.valueOf(totals.getRatingCount()), 1, RoundingMode.HALF_UP);
        return new ReviewStatisticsView(
                average,
                totals.getRatingCount(),
                Map.of(
                        1, totals.getStars1(),
                        2, totals.getStars2(),
                        3, totals.getStars3(),
                        4, totals.getStars4(),
                        5, totals.getStars5()));
    }

    private KeysetPage<ReviewListItem> toPage(List<Review> rows, int size) {
        // One row more than the page tells whether another page follows.
        boolean more = rows.size() > size;
        List<Review> shown = more ? rows.subList(0, size) : rows;
        @Nullable String next = more
                ? new ReviewCursor(
                                shown.getLast().getCreatedAt(), shown.getLast().getId())
                        .encode()
                : null;
        if (shown.isEmpty()) {
            return new KeysetPage<>(List.of(), next);
        }
        Map<UUID, List<UUID>> imageIds = new HashMap<>();
        for (ReviewImage image :
                photos.ofReviews(shown.stream().map(Review::getId).toList())) {
            imageIds.computeIfAbsent(Objects.requireNonNull(image.getId().reviewId()), id -> new ArrayList<>())
                    .add(image.getImageId());
        }
        Map<UUID, ReviewableItem> byItem =
                items.findAllById(shown.stream().map(Review::getOrderItemId).toList()).stream()
                        .collect(Collectors.toMap(ReviewableItem::getId, Function.identity()));
        List<ReviewListItem> content = shown.stream()
                .map(review -> {
                    ReviewableItem item = Objects.requireNonNull(byItem.get(review.getOrderItemId()));
                    return new ReviewListItem(
                            review.getId(),
                            review.getProductId(),
                            review.getRating(),
                            review.getComment(),
                            imageIds.getOrDefault(review.getId(), List.of()),
                            review.getReviewerName(),
                            review.getReviewerAvatarImageId(),
                            item.getProductName(),
                            item.getOptionValues(),
                            item.getImageId(),
                            review.getCreatedAt(),
                            review.getUpdatedAt(),
                            item.getWindowEndsAt());
                })
                .toList();
        return new KeysetPage<>(content, next);
    }
}
