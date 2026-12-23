package com.trinhthanh.marketplace.cart.internal.repository;

import com.trinhthanh.marketplace.cart.internal.entity.CartItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Cart items. Every read is scoped to the caller's User ID, so another User's item is simply not found. */
public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    List<CartItem> findByUserId(UUID userId);

    long countByUserId(UUID userId);

    Optional<CartItem> findByIdAndUserId(UUID id, UUID userId);

    Optional<CartItem> findByUserIdAndVariantId(UUID userId, UUID variantId);
}
