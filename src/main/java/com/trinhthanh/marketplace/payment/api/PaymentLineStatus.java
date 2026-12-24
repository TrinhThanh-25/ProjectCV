package com.trinhthanh.marketplace.payment.api;

/** Where one Order's share of a Payment stands. The refund statuses arrive with MoMo. */
public enum PaymentLineStatus {
    UNPAID,
    PAID,
    VOIDED
}
