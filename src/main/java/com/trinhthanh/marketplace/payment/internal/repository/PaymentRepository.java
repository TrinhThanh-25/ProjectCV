package com.trinhthanh.marketplace.payment.internal.repository;

import com.trinhthanh.marketplace.payment.internal.entity.Payment;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Payments with their lines. */
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** Each listed Order's line as {@code [orderId, method, lineStatus]}, in one query. */
    @Query("""
            select l.orderId, l.payment.method, l.status from PaymentLine l
            where l.orderId in :orderIds
            """)
    List<Object[]> linesOf(@Param("orderIds") Collection<UUID> orderIds);

    /** Moves the Order's line from UNPAID to PAID, guarded by the status (concurrency.md#conditional-updates). */
    @Modifying
    @Query(value = """
            update payment_lines set status = :paid, paid_at = :now, updated_at = :now
            where order_id = :orderId and status = :unpaid
            """, nativeQuery = true)
    int collect(
            @Param("orderId") UUID orderId,
            @Param("now") Instant now,
            @Param("paid") String paid,
            @Param("unpaid") String unpaid);

    /** Moves the Order's line from UNPAID to VOIDED, guarded by the status. */
    @Modifying
    @Query(value = """
            update payment_lines set status = :voided, updated_at = :now
            where order_id = :orderId and status = :unpaid
            """, nativeQuery = true)
    int voidLine(
            @Param("orderId") UUID orderId,
            @Param("now") Instant now,
            @Param("voided") String voided,
            @Param("unpaid") String unpaid);
}
