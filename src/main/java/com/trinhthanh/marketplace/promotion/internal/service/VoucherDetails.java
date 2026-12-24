package com.trinhthanh.marketplace.promotion.internal.service;

import java.math.BigDecimal;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The editable terms of a Voucher, already validated by the web layer. {@code discountType} is a {@code DiscountType} name. Amounts are whole dong. */
public record VoucherDetails(
        String title,
        String discountType,
        BigDecimal value,
        BigDecimal minSpend,
        @Nullable BigDecimal maxDiscount,
        @Nullable Integer usageLimit,
        Instant validFrom,
        Instant validUntil) {}
