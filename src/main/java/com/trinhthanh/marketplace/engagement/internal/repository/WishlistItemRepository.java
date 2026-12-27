package com.trinhthanh.marketplace.engagement.internal.repository;

import com.trinhthanh.marketplace.engagement.internal.entity.WishlistItem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Wishlist items. Every read and write is scoped to the caller's User ID, so another User's item is never reachable. */
public interface WishlistItemRepository extends JpaRepository<WishlistItem, UUID> {

    boolean existsByUserIdAndProductId(UUID userId, UUID productId);

    /**
     * Saves a Product unless the User already has it, in one statement: parallel saves leave one row. Returns the number
     * of rows written (0 or 1).
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into wishlist_items (id, user_id, product_id, created_at, updated_at, created_by, updated_by, version)
            values (:id, :userId, :productId, :now, :now, :userId, :userId, 0)
            on conflict (user_id, product_id) do nothing
            """)
    int saveIfAbsent(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("productId") UUID productId,
            @Param("now") Instant now);

    /** Removes the item if there is one. Returns the number of rows deleted (0 or 1). */
    @Modifying
    @Query("delete from WishlistItem w where w.userId = :userId and w.productId = :productId")
    int deleteByUser(@Param("userId") UUID userId, @Param("productId") UUID productId);

    /** The first page of the User's items, newest first. */
    List<WishlistItem> findByUserIdOrderByCreatedAtDescIdDesc(UUID userId, Limit limit);

    /** The items after the cursor {@code (createdAt, id)}, newest first. */
    @Query("""
            select w from WishlistItem w
            where w.userId = :userId and (w.createdAt < :at or (w.createdAt = :at and w.id < :id))
            order by w.createdAt desc, w.id desc
            """)
    List<WishlistItem> pageAfter(
            @Param("userId") UUID userId, @Param("at") Instant at, @Param("id") UUID id, Limit limit);
}
