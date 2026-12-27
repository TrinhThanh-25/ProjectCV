package com.trinhthanh.marketplace.inventory.internal.repository;

import com.trinhthanh.marketplace.inventory.internal.entity.Reservation;
import com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Reservations, one set per Order. */
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    /** The Order's Reservations in this status, in ascending Variant ID: the order Stock rows are locked in. */
    List<Reservation> findByOrderIdAndStatusOrderByVariantId(UUID orderId, ReservationStatus status);

    /** Moves one Reservation from {@code ACTIVE} to {@code RELEASED}. Zero rows means another caller did it first. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reservation r set r.status = com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus.RELEASED,
                r.updatedAt = :now
            where r.id = :id and r.status = com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus.ACTIVE
            """)
    int release(@Param("id") UUID id, @Param("now") Instant now);

    /** Moves one Reservation from {@code ACTIVE} to {@code COMMITTED}. Zero rows means another caller did it first. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reservation r set r.status = com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus.COMMITTED,
                r.updatedAt = :now
            where r.id = :id and r.status = com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus.ACTIVE
            """)
    int commit(@Param("id") UUID id, @Param("now") Instant now);
}
