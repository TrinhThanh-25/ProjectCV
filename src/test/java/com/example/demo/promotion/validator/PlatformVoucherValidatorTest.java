package com.example.demo.promotion.validator;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.checkout;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.promotion.VoucherTestData.activePlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.upcomingPlatformVoucher;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.exception.InvalidVoucherConfigurationException;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherNotApplicableException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.exception.VoucherRedemptionConflictException;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlatformVoucherValidatorTest {

    private final PlatformVoucherValidator validator = new PlatformVoucherValidator();

    @ParameterizedTest(name = "discount={0} must be positive")
    @ValueSource(strings = { "0", "-1" })
    void validateAppliedDiscount_shouldRejectNonPositiveDiscount(BigDecimal discount) {
        assertThrows(VoucherNotApplicableException.class, () ->
            validator.validateAppliedDiscount(discount)
        );
    }

    @Test
    void validateAppliedDiscount_shouldAcceptPositiveDiscount() {
        assertDoesNotThrow(() -> validator.validateAppliedDiscount(BigDecimal.ONE));
    }

    @Test
    void validateExistingRedemption_shouldAcceptSameVoucher() {
        PlatformVoucher voucher = platformVoucher();
        PlatformVoucherRedemption redemption = new PlatformVoucherRedemption();
        redemption.setPlatformVoucher(voucher);

        assertDoesNotThrow(() -> validator.validateExistingRedemption(redemption, voucher));
    }

    @Test
    void validateExistingRedemption_shouldRejectDifferentVoucher() {
        PlatformVoucher voucher = platformVoucher();
        PlatformVoucherRedemption redemption = new PlatformVoucherRedemption();
        redemption.setPlatformVoucher(voucher);
        PlatformVoucher other = platformVoucher();
        other.setId(99L);

        assertThrows(VoucherRedemptionConflictException.class, () ->
            validator.validateExistingRedemption(redemption, other)
        );
    }

    @Test
    void validateSavedCheckout_shouldAcceptCheckoutWithUserAndSavedOrders() {
        Checkout checkout = checkout();
        Order order = order();
        order.setCheckout(checkout);
        checkout.setOrders(List.of(order));

        assertDoesNotThrow(() -> validator.validateSavedCheckout(checkout));
    }

    @Test
    void validateSavedCheckout_shouldRejectMissingCheckout() {
        assertThrows(InvalidCheckoutStateException.class, () ->
            validator.validateSavedCheckout(null)
        );
    }

    @Test
    void validateSavedCheckout_shouldRejectOrderWithDifferentCheckout() {
        Checkout checkout = checkout();
        Order order = order();
        order.setCheckout(checkout);
        checkout.setOrders(List.of(order));
        order.setCheckout(new Checkout());

        assertThrows(InvalidCheckoutStateException.class, () ->
            validator.validateSavedCheckout(checkout)
        );
    }

    @Test
    void validateSavedCheckout_shouldRejectEmptyOrders() {
        Checkout checkout = checkout();
        Order order = order();
        order.setCheckout(checkout);
        checkout.setOrders(List.of(order));
        checkout.setOrders(List.of());

        assertThrows(InvalidCheckoutStateException.class, () ->
            validator.validateSavedCheckout(checkout)
        );
    }

    @Test
    void validateActive_shouldAcceptActiveVoucher() {
        assertDoesNotThrow(() -> validator.validateActive(activePlatformVoucher()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void validateActive_shouldRejectVoucherOutsideValidityPeriod(
        String scenario,
        PlatformVoucher voucher
    ) {
        assertThrows(VoucherInactiveException.class, () -> validator.validateActive(voucher));
    }

    @ParameterizedTest(name = "limit={0}, used={1} → quota available")
    @CsvSource(value = { "10, 9", "NULL, 100" }, nullValues = "NULL")
    void validateQuota_shouldAcceptRemainingOrUnlimitedQuota(Integer limit, int used) {
        PlatformVoucher voucher = platformVoucher();
        voucher.setUsageLimit(limit);

        assertDoesNotThrow(() -> validator.validateQuota(voucher, used));
    }

    @Test
    void validateQuota_shouldRejectExhaustedQuota() {
        PlatformVoucher voucher = platformVoucher();

        assertThrows(VoucherQuotaExceededException.class, () ->
            validator.validateQuota(voucher, 10)
        );
    }

    @Test
    void validateDiscountConfiguration_shouldAcceptValidVoucher() {
        assertDoesNotThrow(() -> validator.validateDiscountConfiguration(platformVoucher()));
    }

    @Test
    void validateDiscountConfiguration_shouldRejectMissingVoucher() {
        assertThrows(InvalidVoucherConfigurationException.class, () ->
            validator.validateDiscountConfiguration(null)
        );
    }

    @Test
    void validateDiscountConfiguration_shouldRejectPercentageOverOneHundred() {
        PlatformVoucher voucher = platformVoucher();
        voucher.setDiscountValue(money("101"));

        assertThrows(InvalidVoucherConfigurationException.class, () ->
            validator.validateDiscountConfiguration(voucher)
        );
    }

    @Test
    void validateOrderTotals_shouldAcceptValidTotals() {
        assertDoesNotThrow(() -> validator.validateOrderTotals(order()));
    }

    @Test
    void validateOrderTotals_shouldRejectMissingOrder() {
        assertThrows(InvalidOrderTotalException.class, () -> validator.validateOrderTotals(null));
    }

    @ParameterizedTest(name = "discount total={0} must stay within merchandise total")
    @ValueSource(strings = { "101", "-1" })
    void validateOrderTotals_shouldRejectInvalidDiscountTotal(BigDecimal discount) {
        Order order = order();
        order.setDiscountTotal(discount);

        assertThrows(InvalidOrderTotalException.class, () -> validator.validateOrderTotals(order));
    }

    static Stream<Arguments> inactiveVouchers() {
        return Stream.of(
            Arguments.of("voucher has not started", upcomingPlatformVoucher()),
            Arguments.of("voucher expired", expiredPlatformVoucher())
        );
    }

    @ParameterizedTest(name = "checkout representation={0}")
    @MethodSource("checkoutsWithoutOrders")
    void validateCheckoutForDiscount_shouldRejectCheckout_whenOrdersAreMissing(Checkout checkout) {
        assertThrows(InvalidCheckoutStateException.class, () -> validator.validateCheckoutForDiscount(checkout));
    }

    @Test
    void validateCheckoutForDiscount_shouldAllowUnsavedCheckoutWithOrders() {
        Checkout checkout = new Checkout();
        checkout.setOrders(List.of(new Order()));

        assertDoesNotThrow(() -> validator.validateCheckoutForDiscount(checkout));
    }

    private static Stream<Checkout> checkoutsWithoutOrders() {
        return Stream.of(null, new Checkout(), Checkout.builder().orders(List.of()).build());
    }
}
