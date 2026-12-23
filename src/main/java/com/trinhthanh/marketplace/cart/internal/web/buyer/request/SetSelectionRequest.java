package com.trinhthanh.marketplace.cart.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;

/** Select or deselect one Cart item, or all of them. */
public record SetSelectionRequest(@NotNull Boolean selected) {}
