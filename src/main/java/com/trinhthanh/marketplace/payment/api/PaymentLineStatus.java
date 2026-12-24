package com.trinhthanh.marketplace.payment.api;

/** Where one Order's share of a Payment stands. {@code VOIDED} arrives with its first caller. */
public enum PaymentLineStatus {
    UNPAID,
    PAID
}
