package com.trinhthanh.marketplace.inventory.internal.repository;

import com.trinhthanh.marketplace.inventory.internal.entity.Stock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Stock rows. Every write is one statement that carries its own guard (concurrency.md#conditional-updates). */
public interface StockRepository extends JpaRepository<Stock, UUID> {

    /** A native insert, so a row with an assigned ID is not first looked up. */
    @Modifying
    @Query(value = """
            insert into stocks (variant_id, available, reserved, updated_at)
            values (:variantId, :onHand, 0, :now)
            """, nativeQuery = true)
    void insert(@Param("variantId") UUID variantId, @Param("onHand") int onHand, @Param("now") Instant now);

    /**
     * Sets {@code available = onHand - reserved} unless {@code reserved} is above {@code onHand}. Zero rows means the
     * guard failed (or the Variant has no Stock).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Stock s set s.available = :onHand - s.reserved, s.version = s.version + 1, s.updatedAt = :now
            where s.variantId = :variantId and s.reserved <= :onHand
            """)
    int setOnHand(@Param("variantId") UUID variantId, @Param("onHand") int onHand, @Param("now") Instant now);

    /**
     * Moves {@code quantity} from available to reserved unless less is available (concurrency.md#stock). Zero rows
     * means the guard failed (or the Variant has no Stock).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Stock s set s.available = s.available - :quantity, s.reserved = s.reserved + :quantity,
                s.version = s.version + 1, s.updatedAt = :now
            where s.variantId = :variantId and s.available >= :quantity
            """)
    int reserve(@Param("variantId") UUID variantId, @Param("quantity") int quantity, @Param("now") Instant now);

    /**
     * Drops {@code reserved} by {@code quantity} for good (Shipping): On-hand falls, available stays. Zero rows means
     * the Reservation was not held (or the Variant has no Stock).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Stock s set s.reserved = s.reserved - :quantity, s.version = s.version + 1, s.updatedAt = :now
            where s.variantId = :variantId and s.reserved >= :quantity
            """)
    int commit(@Param("variantId") UUID variantId, @Param("quantity") int quantity, @Param("now") Instant now);

    /**
     * Moves {@code quantity} from reserved back to available (Cancellation). Zero rows means the Reservation was not
     * held (or the Variant has no Stock).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Stock s set s.available = s.available + :quantity, s.reserved = s.reserved - :quantity,
                s.version = s.version + 1, s.updatedAt = :now
            where s.variantId = :variantId and s.reserved >= :quantity
            """)
    int release(@Param("variantId") UUID variantId, @Param("quantity") int quantity, @Param("now") Instant now);

    /** The Stock as {@code [available, version]}, read in the transaction that wrote it. */
    @Query("select s.available, s.version from Stock s where s.variantId = :variantId")
    List<Object[]> snapshot(@Param("variantId") UUID variantId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Stock s where s.variantId = :variantId")
    int deleteByVariantId(@Param("variantId") UUID variantId);

    /** Each Variant's On-hand quantity as {@code [variantId, onHand]}. */
    @Query("select s.variantId, s.available + s.reserved from Stock s where s.variantId in :variantIds")
    List<Object[]> onHand(@Param("variantIds") Collection<UUID> variantIds);

    /** Each Variant's available quantity as {@code [variantId, available]}. */
    @Query("select s.variantId, s.available from Stock s where s.variantId in :variantIds")
    List<Object[]> available(@Param("variantIds") Collection<UUID> variantIds);
}
