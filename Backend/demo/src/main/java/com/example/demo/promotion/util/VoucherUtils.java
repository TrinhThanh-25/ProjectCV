package com.example.demo.promotion.util;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

public final class VoucherUtils {

    private VoucherUtils() {}

    public static boolean isActive(LocalDateTime validFrom, LocalDateTime validUntil) {
        LocalDateTime now = LocalDateTime.now();
        return (
            (validFrom == null || !validFrom.isAfter(now)) &&
            (validUntil == null || !validUntil.isBefore(now))
        );
    }

    public static Long getRemainingSeconds(LocalDateTime validFrom, LocalDateTime validUntil) {
        if (validUntil == null || !isActive(validFrom, validUntil)) {
            return null;
        }
        return Math.max(Duration.between(LocalDateTime.now(), validUntil).getSeconds(), 0L);
    }

    public static boolean isNotExpired(LocalDateTime validUntil, LocalDateTime now) {
        return validUntil == null || !validUntil.isBefore(now);
    }

    public static boolean hasRemainingUsage(Integer usageLimit, long usedCount) {
        return usageLimit == null || usedCount < usageLimit;
    }

    public static boolean hasRemainingUsage(Integer remainingUsage) {
        return remainingUsage == null || remainingUsage > 0;
    }

    public static boolean meetsMinimumSpend(BigDecimal subtotal, BigDecimal minimumSpend) {
        return (
            subtotal.signum() > 0 && (minimumSpend == null || subtotal.compareTo(minimumSpend) >= 0)
        );
    }

    public static boolean isEligible(
        BigDecimal subtotal,
        BigDecimal minimumSpend,
        Boolean available
    ) {
        return Boolean.TRUE.equals(available) && meetsMinimumSpend(subtotal, minimumSpend);
    }

    public static boolean isDiscountConfigurationValid(
        DiscountType type,
        BigDecimal value,
        BigDecimal minimumSpend,
        BigDecimal maximumDiscount
    ) {
        return (
            type != null &&
            value != null &&
            value.signum() > 0 &&
            (type != DiscountType.PERCENTAGE || value.compareTo(BigDecimal.valueOf(100)) <= 0) &&
            (minimumSpend == null || minimumSpend.signum() >= 0) &&
            (maximumDiscount == null || maximumDiscount.signum() >= 0)
        );
    }
}
