package com.trinhthanh.marketplace.shop.internal.repository;

import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import com.trinhthanh.marketplace.shop.internal.entity.enums.ShopStatus;
import jakarta.persistence.LockModeType;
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

/** Shops. The Seller's own Shop is always found by its owner, never by an ID from the request. */
public interface ShopRepository extends JpaRepository<Shop, UUID> {

    Optional<Shop> findByOwnerId(UUID ownerId);

    /** Like {@link #findByOwnerId}, locking the row until the transaction ends: a write that follows runs after any other write to this Shop. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shop s where s.ownerId = :ownerId")
    Optional<Shop> findLockedByOwnerId(@Param("ownerId") UUID ownerId);

    @Query("select s.id from Shop s where s.slug = :slug and s.status = :status")
    Optional<UUID> findIdBySlugAndStatus(@Param("slug") String slug, @Param("status") ShopStatus status);

    boolean existsByOwnerId(UUID ownerId);

    /** Every slug that is {@code base} or {@code base-<something>}: one query to find the lowest free suffix. */
    @Query("select s.slug from Shop s where s.slug = :base or s.slug like concat(:base, '-%')")
    List<String> slugsOfBase(@Param("base") String base);

    /** One page for the Admin. {@code pattern} is a LIKE pattern ('%' for any name), A null {@code status} matches any. */
    @Query(
            value =
                    "select s from Shop s where lower(s.name) like :pattern escape '\\' and (:status is null or s.status = :status)",
            countQuery =
                    "select count(s) from Shop s where lower(s.name) like :pattern escape '\\' and (:status is null or s.status = :status)")
    Page<Shop> search(
            @Param("pattern") String pattern, @Param("status") @Nullable ShopStatus status, Pageable pageable);
}
