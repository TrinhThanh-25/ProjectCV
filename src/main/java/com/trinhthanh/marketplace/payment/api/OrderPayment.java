package com.trinhthanh.marketplace.payment.api;

/** How one Order is paid and where its line stands, for the Order detail views. */
public record OrderPayment(PaymentMethod method, PaymentLineStatus lineStatus) {}
