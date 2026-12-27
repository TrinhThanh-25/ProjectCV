package com.trinhthanh.marketplace.cart.internal.web.buyer.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Set a Cart item's quantity. The available quantity is checked on a raise only. */
public record SetQuantityRequest(@NotNull @Min(1) Integer quantity) {}
