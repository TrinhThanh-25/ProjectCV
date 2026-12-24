package com.trinhthanh.marketplace.order.internal.service;

import java.time.Duration;

/** How long after Shipping an Order the Buyer hasn't confirmed is completed by the platform (Auto-completion). */
public record AutoCompleteAfter(Duration value) {}
