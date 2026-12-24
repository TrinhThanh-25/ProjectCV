package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Checkouts. */
public interface CheckoutRepository extends JpaRepository<Checkout, UUID> {}
