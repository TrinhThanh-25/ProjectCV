package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.review.internal.entity.ReviewableItem;
import com.trinhthanh.marketplace.review.internal.repository.ReviewableItemRepository;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import java.time.Clock;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads a Buyer's Pending reviews: one query for the page, whatever it holds. */
@Service
public class PendingReviewQueryService {

    private final ReviewableItemRepository items;
    private final Clock clock;

    PendingReviewQueryService(ReviewableItemRepository items, Clock clock) {
        this.items = items;
        this.clock = clock;
    }

    /** A page of the Buyer's Pending reviews, soonest deadline first. The cursor has already been checked by the caller. */
    @Transactional(readOnly = true)
    public KeysetPage<PendingReviewView> list(UserId buyer, KeysetPageRequest page) {
        // One row more than the page tells whether another page follows.
        Limit limit = Limit.of(page.size() + 1);
        List<ReviewableItem> rows;
        if (page.cursor() == null) {
            rows = items.firstPage(buyer.value(), clock.instant(), limit);
        } else {
            PendingReviewCursor after = PendingReviewCursor.decode(page.cursor());
            rows = items.pageAfter(buyer.value(), clock.instant(), after.windowEndsAt(), after.id(), limit);
        }
        boolean more = rows.size() > page.size();
        List<ReviewableItem> shown = more ? rows.subList(0, page.size()) : rows;
        @Nullable String next = more
                ? new PendingReviewCursor(
                                shown.getLast().getWindowEndsAt(),
                                shown.getLast().getId())
                        .encode()
                : null;
        return new KeysetPage<>(
                shown.stream().map(PendingReviewQueryService::view).toList(), next);
    }

    private static PendingReviewView view(ReviewableItem item) {
        return new PendingReviewView(
                item.getId(),
                item.getOrderId(),
                item.getProductId(),
                item.getProductName(),
                List.copyOf(item.getOptionValues()),
                item.getImageId(),
                item.getCompletedAt(),
                item.getWindowEndsAt());
    }
}
