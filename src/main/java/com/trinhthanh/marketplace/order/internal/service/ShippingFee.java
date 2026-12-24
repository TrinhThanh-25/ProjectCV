package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;

/** The flat fee added to every Order of a Checkout ({@code marketplace.order.shipping-fee}). */
public record ShippingFee(Money perOrder) {}
