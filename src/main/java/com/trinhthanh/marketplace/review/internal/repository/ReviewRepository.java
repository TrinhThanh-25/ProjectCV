package com.trinhthanh.marketplace.review.internal.repository;

import com.trinhthanh.marketplace.review.internal.entity.Review;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Reviews, and the rating totals of their Products ({@code product_rating_stats}), which only guarded statements write. */
public interface ReviewRepository extends JpaRepository<Review, UUID> {

    boolean existsByOrderItemId(UUID orderItemId);

    /**
     * Counts one new Review of {@code rating} stars, in one statement: it adds to the sum, the count and the star's
     * column and increments {@code version}, so parallel creates add up without a read (ADR-0029). It takes the row's
     * lock, after the Review's own. {@code rating} is 1 to 5.
     */
    @Query(nativeQuery = true, value = """
            insert into product_rating_stats (id, shop_id, rating_sum, rating_count,
                                              stars_1, stars_2, stars_3, stars_4, stars_5, version, created_at, updated_at)
            values (:productId, :shopId, :rating, 1,
                    case when :rating = 1 then 1 else 0 end, case when :rating = 2 then 1 else 0 end,
                    case when :rating = 3 then 1 else 0 end, case when :rating = 4 then 1 else 0 end,
                    case when :rating = 5 then 1 else 0 end, 0, :now, :now)
            on conflict (id) do update
                set rating_sum = product_rating_stats.rating_sum + :rating,
                    rating_count = product_rating_stats.rating_count + 1,
                    stars_1 = product_rating_stats.stars_1 + case when :rating = 1 then 1 else 0 end,
                    stars_2 = product_rating_stats.stars_2 + case when :rating = 2 then 1 else 0 end,
                    stars_3 = product_rating_stats.stars_3 + case when :rating = 3 then 1 else 0 end,
                    stars_4 = product_rating_stats.stars_4 + case when :rating = 4 then 1 else 0 end,
                    stars_5 = product_rating_stats.stars_5 + case when :rating = 5 then 1 else 0 end,
                    version = product_rating_stats.version + 1,
                    updated_at = :now
            returning rating_sum as ratingSum, rating_count as ratingCount, version as version
            """)
    RatingTotals addReview(
            @Param("productId") UUID productId,
            @Param("shopId") UUID shopId,
            @Param("rating") int rating,
            @Param("now") Instant now);
}
