package com.trinhthanh.marketplace.review.internal.web.buyer.response;

import com.trinhthanh.marketplace.review.internal.service.ReviewStatisticsView;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/** A Product's rating: the average to one decimal (null with no reviews), the review count and the count of each star, 1 to 5. */
public record ReviewStatisticsResponse(@Nullable BigDecimal average, long count, Map<Integer, Long> breakdown) {

    public ReviewStatisticsResponse {
        breakdown = Collections.unmodifiableMap(new TreeMap<>(breakdown));
    }

    public static ReviewStatisticsResponse from(ReviewStatisticsView view) {
        return new ReviewStatisticsResponse(view.average(), view.count(), view.breakdown());
    }
}
