package com.trinhthanh.marketplace.catalog.internal.repository;

import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Products. Every read and write is scoped to the caller's Shop, so another Shop's Product is simply not found. */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndShopId(UUID id, UUID shopId);

    /**
     * Locks the Product's row until the transaction ends, so writes to one Product run one at a time
     * (concurrency.md#conditional-updates), and bumps its {@code version}, so every write under the lock, even to an
     * Option or a Variant, gives the Product's snapshot a newer version. Call inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_FORCE_INCREMENT)
    @Query("select p from Product p where p.id = :id and p.shopId = :shopId")
    Optional<Product> lockByIdAndShopId(@Param("id") UUID id, @Param("shopId") UUID shopId);

    /** The Shop's Products, optionally of one status and with a case-insensitive part of the name (no wildcards). */
    @Query("""
            select p from Product p where p.shopId = :shopId
              and (:status is null or p.status = :status)
              and (:name is null or locate(lower(cast(:name as string)), lower(p.name)) > 0)""")
    Page<Product> search(
            @Param("shopId") UUID shopId,
            @Param("status") @Nullable ProductStatus status,
            @Param("name") @Nullable String name,
            Pageable pageable);

    /** Every slug that is {@code base} or {@code base-<something>}: one query to find the lowest free suffix. */
    @Query("select p.slug from Product p where p.slug = :base or p.slug like concat(:base, '-%')")
    List<String> slugsOfBase(@Param("base") String base);

    /** The Wishlist's facts about each listed Product as {@code [id, shopId, name, slug, status]}, in one query. */
    @Query("select p.id, p.shopId, p.name, p.slug, p.status from Product p where p.id in :ids")
    List<Object[]> wishlistRows(@Param("ids") Collection<UUID> ids);

    /** Each listed Product's first Image, as {@code [productId, imageId]}: one query for the whole page. */
    @Query("select p.id, i from Product p join p.imageIds i where index(i) = 0 and p.id in :ids")
    List<Object[]> firstImages(@Param("ids") Collection<UUID> ids);
}
