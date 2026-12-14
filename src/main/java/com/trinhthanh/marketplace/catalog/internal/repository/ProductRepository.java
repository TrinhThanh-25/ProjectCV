package com.trinhthanh.marketplace.catalog.internal.repository;

import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Products. Every read and write is scoped to the caller's Shop, so another Shop's Product is simply not found. */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndShopId(UUID id, UUID shopId);

    /**
     * Locks the Product's row until the transaction ends, so writes to one Product run one at a time
     * (concurrency.md#conditional-updates). Call inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id and p.shopId = :shopId")
    Optional<Product> lockByIdAndShopId(@Param("id") UUID id, @Param("shopId") UUID shopId);

    /** Stamps the first publication time once: the guard is in the statement (ADR-0029). Detaches loaded Products. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.firstPublishedAt = :at where p.id = :id and p.firstPublishedAt is null")
    int stampFirstPublication(@Param("id") UUID id, @Param("at") Instant at);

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

    /** Each listed Product's first Image, as {@code [productId, imageId]}: one query for the whole page. */
    @Query("select p.id, i from Product p join p.imageIds i where index(i) = 0 and p.id in :ids")
    List<Object[]> firstImages(@Param("ids") Collection<UUID> ids);
}
