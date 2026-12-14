package com.trinhthanh.marketplace.catalog.internal.repository;

import com.trinhthanh.marketplace.catalog.internal.entity.ProductOption;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** A Product's Options. Callers hold the Product's row lock, so a Product's Options never change under a read. */
public interface ProductOptionRepository extends JpaRepository<ProductOption, UUID> {

    /** The Product's Options in order, each with its values, in one query. */
    @Query("""
            select distinct o from ProductOption o left join fetch o.values
            where o.productId = :productId order by o.position
            """)
    List<ProductOption> findWithValues(@Param("productId") UUID productId);

    long countByProductId(UUID productId);

    /** The Option, only if it belongs to the Product. */
    Optional<ProductOption> findByIdAndProductId(UUID id, UUID productId);
}
