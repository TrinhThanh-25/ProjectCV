package com.trinhthanh.marketplace.inventory.internal.repository;

import com.trinhthanh.marketplace.inventory.internal.entity.Reservation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reservations, one set per Order. */
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {}
