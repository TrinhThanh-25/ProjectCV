package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Checkouts. */
public interface CheckoutRepository extends JpaRepository<Checkout, UUID> {

    /** Locks the Checkout's row until the transaction ends, so two cancels of its last Orders take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Checkout c where c.id = :id")
    Optional<Checkout> findForUpdate(@Param("id") UUID id);

    /** The code of the Platform voucher the Checkout used; empty when it used none. */
    @Query("select c.platformVoucherCode from Checkout c where c.id = :id")
    Optional<String> platformVoucherCodeOf(@Param("id") UUID id);
}
