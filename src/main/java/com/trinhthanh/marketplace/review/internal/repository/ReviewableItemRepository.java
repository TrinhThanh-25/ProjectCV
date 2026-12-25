package com.trinhthanh.marketplace.review.internal.repository;

import com.trinhthanh.marketplace.review.internal.entity.ReviewableItem;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Reviewable Order items. Every read is scoped to the Buyer's ID, so another Buyer's item is never reachable. */
public interface ReviewableItemRepository extends JpaRepository<ReviewableItem, UUID> {

    /**
     * Records an Order item unless it is recorded already, in one statement: a repeated event writes nothing. Returns the
     * number of rows written (0 or 1).
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into reviewable_items (id, order_id, buyer_id, shop_id, product_id, variant_id, product_name,
                                          option_values, image_id, completed_at, window_ends_at, created_at, updated_at)
            values (:id, :orderId, :buyerId, :shopId, :productId, :variantId, :productName,
                    :optionValues, :imageId, :completedAt, :windowEndsAt, :now, :now)
            on conflict (id) do nothing
            """)
    int recordIfAbsent(
            @Param("id") UUID id,
            @Param("orderId") UUID orderId,
            @Param("buyerId") UUID buyerId,
            @Param("shopId") UUID shopId,
            @Param("productId") UUID productId,
            @Param("variantId") UUID variantId,
            @Param("productName") String productName,
            @Param("optionValues") String[] optionValues,
            @Param("imageId") @org.jspecify.annotations.Nullable UUID imageId,
            @Param("completedAt") Instant completedAt,
            @Param("windowEndsAt") Instant windowEndsAt,
            @Param("now") Instant now);

    /** The Buyer's own item, or empty for an unknown or someone else's. */
    Optional<ReviewableItem> findByIdAndBuyerId(UUID id, UUID buyerId);

    /** The first page of the Buyer's items whose window is still open, soonest deadline first. */
    @Query("""
            select r from ReviewableItem r
            where r.buyerId = :buyerId and r.windowEndsAt > :now
              and not exists (select 1 from Review v where v.orderItemId = r.id)
            order by r.windowEndsAt, r.id
            """)
    List<ReviewableItem> firstPage(@Param("buyerId") UUID buyerId, @Param("now") Instant now, Limit limit);

    /** The open items after the cursor {@code (windowEndsAt, id)}, soonest deadline first. */
    @Query("""
            select r from ReviewableItem r
            where r.buyerId = :buyerId and r.windowEndsAt > :now
              and not exists (select 1 from Review v where v.orderItemId = r.id)
              and (r.windowEndsAt > :at or (r.windowEndsAt = :at and r.id > :id))
            order by r.windowEndsAt, r.id
            """)
    List<ReviewableItem> pageAfter(
            @Param("buyerId") UUID buyerId,
            @Param("now") Instant now,
            @Param("at") Instant at,
            @Param("id") UUID id,
            Limit limit);
}
