package com.example.demo.promotion.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class VoucherDiscountCalculatorTest {

    @Test
    void calculate_shouldRoundPercentageDiscountHalfUpToTwoDecimals() {
        BigDecimal discount = VoucherDiscountCalculator.calculate(
            new BigDecimal("10.05"),
            DiscountType.PERCENTAGE,
            BigDecimal.TEN,
            null,
            null
        );

        assertThat(discount).isEqualTo(new BigDecimal("1.01"));
    }

    @ParameterizedTest(name = "cap={0} → discount={1}")
    @CsvSource(value = { "3, 3", "NULL, 10" }, nullValues = "NULL")
    void calculate_shouldCapFixedDiscountAtMaximumAndSubtotal(BigDecimal cap, BigDecimal expected) {
        assertThat(
            expected.compareTo(
                VoucherDiscountCalculator.calculate(
                    BigDecimal.TEN,
                    DiscountType.FIXED_AMOUNT,
                    new BigDecimal("20"),
                    null,
                    cap
                )
            )
        ).isEqualTo(0);
    }

    @ParameterizedTest(name = "subtotal={0} → no discount")
    @ValueSource(strings = { "0", "-1" })
    void calculate_shouldReturnZero_whenSubtotalIsNonPositive(BigDecimal subtotal) {
        assertThat(
            VoucherDiscountCalculator.calculate(
                subtotal,
                DiscountType.FIXED_AMOUNT,
                BigDecimal.ONE,
                null,
                null
            )
        ).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void calculate_shouldReturnZero_whenSubtotalIsBelowMinimum() {
        assertThat(
            VoucherDiscountCalculator.calculate(
                BigDecimal.ONE,
                DiscountType.PERCENTAGE,
                BigDecimal.TEN,
                BigDecimal.TEN,
                null
            )
        ).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void calculate_shouldReturnZero_whenDiscountTypeIsMissing() {
        assertThat(
            VoucherDiscountCalculator.calculate(BigDecimal.TEN, null, BigDecimal.ONE, null, null)
        ).isEqualTo(BigDecimal.ZERO);
    }

    @ParameterizedTest(name = "discount value={0} → no discount")
    @NullSource
    @ValueSource(strings = "-1")
    void calculate_shouldReturnZero_whenDiscountValueIsMissingOrNegative(BigDecimal value) {
        assertThat(
            VoucherDiscountCalculator.calculate(
                BigDecimal.TEN,
                DiscountType.FIXED_AMOUNT,
                value,
                null,
                null
            )
        ).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void calculate_shouldReturnZero_whenDiscountCapIsNegative() {
        assertThat(
            VoucherDiscountCalculator.calculate(
                BigDecimal.TEN,
                DiscountType.FIXED_AMOUNT,
                BigDecimal.ONE,
                null,
                BigDecimal.ONE.negate()
            )
        ).isEqualTo(BigDecimal.ZERO);
    }
}
