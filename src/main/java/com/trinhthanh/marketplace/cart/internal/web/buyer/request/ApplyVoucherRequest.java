package com.trinhthanh.marketplace.cart.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The Voucher to apply to the Cart. */
public record ApplyVoucherRequest(@NotNull UUID voucherId) {}
