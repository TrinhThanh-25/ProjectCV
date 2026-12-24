package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Checkouts. */
public interface CheckoutRepository extends JpaRepository<Checkout, UUID> {

    /** The code of the Platform voucher the Checkout used; empty when it used none. */
    @Query("select c.platformVoucherCode from Checkout c where c.id = :id")
    Optional<String> platformVoucherCodeOf(@Param("id") UUID id);
}
