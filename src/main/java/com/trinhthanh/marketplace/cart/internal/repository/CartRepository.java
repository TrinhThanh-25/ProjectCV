package com.trinhthanh.marketplace.cart.internal.repository;

import com.trinhthanh.marketplace.cart.internal.entity.Cart;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** The Cart headers. A User has at most one. */
public interface CartRepository extends JpaRepository<Cart, UUID> {

    @EntityGraph(attributePaths = "shopVouchers")
    Optional<Cart> findByUserId(UUID userId);
}
