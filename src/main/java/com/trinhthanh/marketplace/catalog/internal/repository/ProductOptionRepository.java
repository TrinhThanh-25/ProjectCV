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

    /** Whether the Product has an Option of this name in any case, other than {@code id}. The unique index is on lower(name). */
    boolean existsByProductIdAndNameIgnoreCaseAndIdNot(UUID productId, String name, UUID id);

    boolean existsByProductIdAndNameIgnoreCase(UUID productId, String name);

    /** The Option, only if it belongs to the Product. */
    Optional<ProductOption> findByIdAndProductId(UUID id, UUID productId);
}
