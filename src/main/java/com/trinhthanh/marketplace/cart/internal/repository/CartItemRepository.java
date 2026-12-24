package com.trinhthanh.marketplace.cart.internal.repository;

import com.trinhthanh.marketplace.cart.internal.entity.CartItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Cart items. Every read is scoped to the caller's User ID, so another User's item is simply not found. */
public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    List<CartItem> findByUserId(UUID userId);

    long countByUserId(UUID userId);

    Optional<CartItem> findByIdAndUserId(UUID id, UUID userId);

    Optional<CartItem> findByUserIdAndVariantId(UUID userId, UUID variantId);

    /** Deletes these items of the User in one statement; another User's ID matches nothing. */
    @Modifying(flushAutomatically = true)
    @Query("delete from CartItem i where i.userId = :userId and i.id in :ids")
    int deleteByUserIdAndIdIn(@Param("userId") UUID userId, @Param("ids") Collection<UUID> ids);
}
