package com.trinhthanh.marketplace.payment.internal.repository;

import com.trinhthanh.marketplace.payment.internal.entity.Payment;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
