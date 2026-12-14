package com.trinhthanh.marketplace.shop.internal.repository;

import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Shops. The Seller's own Shop is always found by its owner, never by an ID from the request. */
public interface ShopRepository extends JpaRepository<Shop, UUID> {

    Optional<Shop> findByOwnerId(UUID ownerId);

    boolean existsByOwnerId(UUID ownerId);

    /** Every slug that is {@code base} or {@code base-<something>}: one query to find the lowest free suffix. */
    @Query("select s.slug from Shop s where s.slug = :base or s.slug like concat(:base, '-%')")
    List<String> slugsOfBase(@Param("base") String base);
}
