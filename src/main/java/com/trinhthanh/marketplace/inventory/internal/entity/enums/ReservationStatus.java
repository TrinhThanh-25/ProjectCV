package com.trinhthanh.marketplace.inventory.internal.entity.enums;

/** Where a Reservation stands. Only {@code ACTIVE} rows are released or committed. */
public enum ReservationStatus {
    ACTIVE,
    RELEASED,
    COMMITTED
}
