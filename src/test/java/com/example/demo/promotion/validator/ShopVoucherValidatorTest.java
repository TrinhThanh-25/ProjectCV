package com.example.demo.promotion.validator;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.promotion.VoucherTestData.activeShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.upcomingShopVoucher;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.exception.InvalidVoucherConfigurationException;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherNotApplicableException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.exception.VoucherRedemptionConflictException;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShopVoucherValidatorTest {

    private final ShopVoucherValidator validator = new ShopVoucherValidator();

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
        ShopVoucher voucher = shopVoucher();
        ShopVoucherRedemption redemption = new ShopVoucherRedemption();
        redemption.setShopVoucher(voucher);

        assertDoesNotThrow(() -> validator.validateExistingRedemption(redemption, voucher));
    }

    @Test
    void validateExistingRedemption_shouldRejectDifferentVoucher() {
        ShopVoucher voucher = shopVoucher();
        ShopVoucherRedemption redemption = new ShopVoucherRedemption();
        redemption.setShopVoucher(voucher);
        ShopVoucher other = shopVoucher();
        other.setId(99L);

        assertThrows(VoucherRedemptionConflictException.class, () ->
            validator.validateExistingRedemption(redemption, other)
        );
    }

    @Test
    void validateSavedOrder_shouldAcceptSavedOrderAndCheckout() {
        assertDoesNotThrow(() -> validator.validateSavedOrder(order()));
    }

    @Test
    void validateSavedOrder_shouldRejectMissingOrder() {
        assertThrows(InvalidOrderStateException.class, () -> validator.validateSavedOrder(null));
    }

    @Test
    void validateSavedOrder_shouldRejectUnsavedCheckout() {
        Order order = order();
        order.getCheckout().setId(null);

        assertThrows(InvalidOrderStateException.class, () -> validator.validateSavedOrder(order));
    }

    @Test
    void validateActive_shouldAcceptActiveVoucher() {
        assertDoesNotThrow(() -> validator.validateActive(activeShopVoucher()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inactiveVouchers")
    void validateActive_shouldRejectVoucherOutsideValidityPeriod(
        String scenario,
        ShopVoucher voucher
    ) {
        assertThrows(VoucherInactiveException.class, () -> validator.validateActive(voucher));
    }

    @ParameterizedTest(name = "limit={0}, used={1} → quota available")
    @CsvSource(value = { "10, 9", "NULL, 100" }, nullValues = "NULL")
    void validateQuota_shouldAcceptRemainingOrUnlimitedQuota(Integer limit, int used) {
        ShopVoucher voucher = shopVoucher();
        voucher.setUsageLimit(limit);

        assertDoesNotThrow(() -> validator.validateQuota(voucher, used));
    }

    @Test
    void validateQuota_shouldRejectExhaustedQuota() {
        ShopVoucher voucher = shopVoucher();

        assertThrows(VoucherQuotaExceededException.class, () ->
            validator.validateQuota(voucher, 10)
        );
    }

    @Test
    void validateDiscountInput_shouldAcceptMatchingShopAndValidConfiguration() {
        Order order = order();
        ShopVoucher voucher = shopVoucher();

        assertDoesNotThrow(() -> validator.validateDiscountInput(order, voucher));
    }

    @Test
    void validateDiscountInput_shouldRejectDifferentShop() {
        Order order = order();
        ShopVoucher voucher = shopVoucher();
        voucher.getShop().setId(99L);

        assertThrows(VoucherNotApplicableException.class, () ->
            validator.validateDiscountInput(order, voucher)
        );
    }

    @Test
    void validateDiscountInput_shouldRejectInvalidConfiguration() {
        Order order = order();
        ShopVoucher voucher = shopVoucher();
        voucher.setDiscountValue(money("101"));

        assertThrows(InvalidVoucherConfigurationException.class, () ->
            validator.validateDiscountInput(order, voucher)
        );
    }

    @Test
    void validateDiscountInput_shouldRejectNegativeMerchandiseTotal() {
        Order order = order();
        ShopVoucher voucher = shopVoucher();
        order.setMerchandiseTotal(money("-1"));

        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validateDiscountInput(order, voucher)
        );
    }

    static Stream<Arguments> inactiveVouchers() {
        return Stream.of(
            Arguments.of("voucher has not started", upcomingShopVoucher()),
            Arguments.of("voucher expired", expiredShopVoucher())
        );
    }
}
