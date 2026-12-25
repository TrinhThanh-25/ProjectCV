package com.trinhthanh.marketplace.review.internal.repository;

import com.trinhthanh.marketplace.review.internal.entity.Review;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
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

    /** The Buyer's own Review, or empty for an unknown or someone else's. */
    Optional<Review> findByIdAndBuyerId(UUID id, UUID buyerId);

    /**
     * Moves one Review of a Product from {@code oldRating} to {@code newRating} stars, in one statement: the sum takes
     * the difference, one count moves between the star columns, the count stays and {@code version} increments
     * (ADR-0029). It takes the row's lock, after the Review's own. Both ratings are 1 to 5.
     */
    @Query(nativeQuery = true, value = """
            update product_rating_stats
               set rating_sum = rating_sum + (:newRating - :oldRating),
                   stars_1 = stars_1 - case when :oldRating = 1 then 1 else 0 end + case when :newRating = 1 then 1 else 0 end,
                   stars_2 = stars_2 - case when :oldRating = 2 then 1 else 0 end + case when :newRating = 2 then 1 else 0 end,
                   stars_3 = stars_3 - case when :oldRating = 3 then 1 else 0 end + case when :newRating = 3 then 1 else 0 end,
                   stars_4 = stars_4 - case when :oldRating = 4 then 1 else 0 end + case when :newRating = 4 then 1 else 0 end,
                   stars_5 = stars_5 - case when :oldRating = 5 then 1 else 0 end + case when :newRating = 5 then 1 else 0 end,
                   version = version + 1,
                   updated_at = :now
             where id = :productId
            returning rating_sum as ratingSum, rating_count as ratingCount, version as version
            """)
    RatingTotals changeRating(
            @Param("productId") UUID productId,
            @Param("oldRating") int oldRating,
            @Param("newRating") int newRating,
            @Param("now") Instant now);

    /** The first page of the Buyer's Reviews, newest first. */
    @Query("select r from Review r where r.buyerId = :buyerId order by r.createdAt desc, r.id desc")
    List<Review> firstPageOfBuyer(@Param("buyerId") UUID buyerId, Limit limit);

    /** The Buyer's Reviews after the cursor {@code (createdAt, id)}, newest first. */
    @Query("""
            select r from Review r
            where r.buyerId = :buyerId and (r.createdAt < :at or (r.createdAt = :at and r.id < :id))
            order by r.createdAt desc, r.id desc
            """)
    List<Review> pageOfBuyerAfter(
            @Param("buyerId") UUID buyerId, @Param("at") Instant at, @Param("id") UUID id, Limit limit);

    /**
     * The first page of the Product's Reviews of these {@code ratings}, newest first; {@code withImages} keeps those
     * with a photo.
     */
    @Query("""
            select r from Review r
            where r.productId = :productId and r.rating in :ratings and (:withImages = false or r.imageCount > 0)
            order by r.createdAt desc, r.id desc
            """)
    List<Review> firstPageOfProduct(
            @Param("productId") UUID productId,
            @Param("ratings") Collection<Integer> ratings,
            @Param("withImages") boolean withImages,
            Limit limit);

    /** As {@link #firstPageOfProduct}, after the cursor {@code (createdAt, id)}. */
    @Query("""
            select r from Review r
            where r.productId = :productId and r.rating in :ratings and (:withImages = false or r.imageCount > 0)
              and (r.createdAt < :at or (r.createdAt = :at and r.id < :id))
            order by r.createdAt desc, r.id desc
            """)
    List<Review> pageOfProductAfter(
            @Param("productId") UUID productId,
            @Param("ratings") Collection<Integer> ratings,
            @Param("withImages") boolean withImages,
            @Param("at") Instant at,
            @Param("id") UUID id,
            Limit limit);

    /** The Product's rating totals, or empty while it has none. */
    @Query(nativeQuery = true, value = """
            select rating_sum as ratingSum, rating_count as ratingCount, stars_1 as stars1, stars_2 as stars2,
                   stars_3 as stars3, stars_4 as stars4, stars_5 as stars5
            from product_rating_stats where id = :productId
            """)
    Optional<RatingBreakdown> breakdownOf(@Param("productId") UUID productId);
}
