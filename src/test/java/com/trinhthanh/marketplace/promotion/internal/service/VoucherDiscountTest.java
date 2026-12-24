package com.trinhthanh.marketplace.promotion.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.promotion.internal.entity.enums.DiscountType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The pure discount rule (vouchers NFR 6). */
class VoucherDiscountTest {

    private static BigDecimal d(long v) {
        return BigDecimal.valueOf(v);
    }

    @Test
    @DisplayName("A percentage is rounded down to a whole dong")
    void percentageRoundsDown() {
        assertThat(VoucherDiscount.of(DiscountType.PERCENTAGE, d(10), d(0), null, d(12_345)))
                .isEqualByComparingTo("1234");
    }

    @Test
    @DisplayName("The maximum discount caps a percentage")
    void maxDiscountCaps() {
        assertThat(VoucherDiscount.of(DiscountType.PERCENTAGE, d(50), d(0), d(30_000), d(200_000)))
                .isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("A fixed amount is capped by its base")
    void fixedCappedByBase() {
        assertThat(VoucherDiscount.of(DiscountType.FIXED_AMOUNT, d(80_000), d(0), null, d(50_000)))
                .isEqualByComparingTo("50000");
    }

    @Test
    @DisplayName("A fixed amount below the base is the amount")
    void fixedBelowBase() {
        assertThat(VoucherDiscount.of(DiscountType.FIXED_AMOUNT, d(20_000), d(0), null, d(50_000)))
                .isEqualByComparingTo("20000");
    }

    @Test
    @DisplayName("Minimum spend is inclusive: the base at it qualifies, one dong below gives 0")
    void minimumSpendBoundary() {
        assertThat(VoucherDiscount.of(DiscountType.FIXED_AMOUNT, d(10_000), d(200_000), null, d(200_000)))
                .isEqualByComparingTo("10000");
        assertThat(VoucherDiscount.of(DiscountType.FIXED_AMOUNT, d(10_000), d(200_000), null, d(199_999)))
                .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("A zero or negative base gives 0, even with no minimum spend")
    void nonPositiveBase() {
        assertThat(VoucherDiscount.of(DiscountType.FIXED_AMOUNT, d(10_000), d(0), null, d(0)))
                .isEqualByComparingTo("0");
        assertThat(VoucherDiscount.of(DiscountType.PERCENTAGE, d(10), d(0), null, d(-5)))
                .isEqualByComparingTo("0");
    }
}
