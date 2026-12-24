package com.trinhthanh.marketplace.order.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

/**
 * Check out the selected Cart items. {@code paymentMethod} accepts only {@code COD} until {@code momo-payment}; a
 * string, so that any other value is a validation failure rather than an unreadable body.
 */
public record CheckoutRequest(
        @NotNull UUID addressId,
        @NotNull @Pattern(regexp = "^COD$") String paymentMethod) {}
