package com.example.demo.promotion.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class VoucherUtilsTest {

    @ParameterizedTest(name = "{0} → active={3}")
    @MethodSource("validityPeriods")
    void isActive_shouldRequireCurrentTimeWithinOpenOrBoundedPeriod(
        String scenario,
        Instant from,
        Instant until,
        boolean expected
    ) {
        assertThat(VoucherUtils.isActive(from, until)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("periodsWithoutCountdown")
    void getRemainingSeconds_shouldReturnNull_whenVoucherIsNotActiveAndExpiring(
        String scenario,
        Instant from,
        Instant until
    ) {
        assertThat(VoucherUtils.getRemainingSeconds(from, until)).isNull();
    }

    @Test
    void getRemainingSeconds_shouldReturnBoundedCountdown_whenVoucherIsActiveAndExpiring() {
        Long remaining = VoucherUtils.getRemainingSeconds(
            null,
            Instant.now().plusSeconds(90)
        );

        assertThat(remaining).isNotNull();
        assertThat(remaining >= 0 && remaining <= 90).isTrue();
    }

    @ParameterizedTest(name = "expiry offset in nanoseconds={0} → notExpired={1}")
    @CsvSource(value = { "NULL, true", "0, false", "-1, false" }, nullValues = "NULL")
    void isNotExpired_shouldExcludeExactBoundaryAndSupportNoExpiry(Long offset, boolean expected) {
        Instant now = Instant.now();
        Instant until = offset == null ? null : now.plusNanos(offset);

        assertThat(VoucherUtils.isNotExpired(until, now)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "limit={0}, used={1} → remaining={2}")
    @CsvSource(
        value = { "NULL, 100, true", "2, 1, true", "2, 2, false", "0, 0, false" },
        nullValues = "NULL"
    )
    void hasRemainingUsage_shouldCompareUsageWithLimitOrAllowUnlimitedUsage(
        Integer limit,
        long used,
        boolean expected
    ) {
        assertThat(VoucherUtils.hasRemainingUsage(limit, used)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "remaining limit={0} → usable={1}")
    @CsvSource(value = { "NULL, true", "1, true", "0, false" }, nullValues = "NULL")
    void hasRemainingUsage_shouldRequirePositiveOrUnlimitedRemainingLimit(
        Integer limit,
        boolean expected
    ) {
        assertThat(VoucherUtils.hasRemainingUsage(limit)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "subtotal={0}, minimum={1} → eligible={2}")
    @CsvSource(value = { "0, NULL, false", "1, 10, false", "10, 10, true" }, nullValues = "NULL")
    void meetsMinimumSpend_shouldRequirePositiveSubtotalAtLeastMinimumSpend(
        BigDecimal subtotal,
        BigDecimal minimum,
        boolean expected
    ) {
        assertThat(VoucherUtils.meetsMinimumSpend(subtotal, minimum)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "availability={0} → eligible={1}")
    @CsvSource(value = { "NULL, false", "false, false", "true, true" }, nullValues = "NULL")
    void isEligible_shouldRequireExplicitAvailability_whenSubtotalIsEligible(
        Boolean available,
        boolean expected
    ) {
        assertThat(VoucherUtils.isEligible(BigDecimal.TEN, null, available)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "type={0}, value={1}, minimum={2}, cap={3}")
    @CsvSource(
        value = { "PERCENTAGE, 100, 0, 0", "FIXED_AMOUNT, 101, NULL, NULL" },
        nullValues = "NULL"
    )
    void isDiscountConfigurationValid_shouldAcceptValidPercentageOrFixedConfiguration(
        DiscountType type,
        BigDecimal value,
        BigDecimal minimum,
        BigDecimal cap
    ) {
        assertThat(VoucherUtils.isDiscountConfigurationValid(type, value, minimum, cap)).isTrue();
    }

    @Test
    void isDiscountConfigurationValid_shouldRequireDiscountType() {
        assertThat(
            VoucherUtils.isDiscountConfigurationValid(null, BigDecimal.ONE, null, null)
        ).isFalse();
    }

    @ParameterizedTest(name = "discount value={0} must be positive")
    @NullSource
    @ValueSource(strings = { "0", "-1" })
    void isDiscountConfigurationValid_shouldRequirePositiveDiscountValue(BigDecimal value) {
        assertThat(
            VoucherUtils.isDiscountConfigurationValid(DiscountType.PERCENTAGE, value, null, null)
        ).isFalse();
    }

    @Test
    void isDiscountConfigurationValid_shouldRejectPercentageAboveOneHundred() {
        assertThat(
            VoucherUtils.isDiscountConfigurationValid(
                DiscountType.PERCENTAGE,
                new BigDecimal("101"),
                null,
                null
            )
        ).isFalse();
    }

    @Test
    void isDiscountConfigurationValid_shouldRejectNegativeMinimumSpend() {
        assertThat(
            VoucherUtils.isDiscountConfigurationValid(
                DiscountType.FIXED_AMOUNT,
                BigDecimal.ONE,
                BigDecimal.ONE.negate(),
                null
            )
        ).isFalse();
    }

    @Test
    void isDiscountConfigurationValid_shouldRejectNegativeMaximumDiscount() {
        assertThat(
            VoucherUtils.isDiscountConfigurationValid(
                DiscountType.FIXED_AMOUNT,
                BigDecimal.ONE,
                null,
                BigDecimal.ONE.negate()
            )
        ).isFalse();
    }

    static Stream<Arguments> validityPeriods() {
        Instant now = Instant.now();
        return Stream.of(
            Arguments.of("no validity bounds", null, null, true),
            Arguments.of("within validity period", now.minus(1, ChronoUnit.DAYS), now.plus(1, ChronoUnit.DAYS), true),
            Arguments.of("starts tomorrow", now.plus(1, ChronoUnit.DAYS), null, false),
            Arguments.of("expired yesterday", null, now.minus(1, ChronoUnit.DAYS), false)
        );
    }

    static Stream<Arguments> periodsWithoutCountdown() {
        Instant now = Instant.now();
        return Stream.of(
            Arguments.of("no expiry", null, null),
            Arguments.of("not yet active", now.plus(1, ChronoUnit.DAYS), now.plus(2, ChronoUnit.DAYS)),
            Arguments.of("already expired", null, now.minus(1, ChronoUnit.DAYS))
        );
    }
}
