package com.example.demo.order.validator;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.checkout;
import static com.example.demo.testdata.order.OrderTestData.order;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CheckoutValidatorTest {

    private final CheckoutValidator validator = new CheckoutValidator();

    @Test
    void validatePlatformAllocation_shouldAcceptDiscountEqualToMerchandise() {
        assertDoesNotThrow(() ->
            validator.validatePlatformAllocation(
                List.of(BigDecimal.TEN),
                BigDecimal.TEN,
                BigDecimal.TEN
            )
        );
    }

    @Test
    void validatePlatformAllocation_shouldRejectNegativeBase() {
        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validatePlatformAllocation(
                List.of(money("-1")),
                BigDecimal.TEN,
                BigDecimal.ONE
            )
        );
    }

    @ParameterizedTest(name = "discount={0}, merchandise=10 → rejected allocation")
    @NullSource
    @ValueSource(strings = { "11", "-1" })
    void validatePlatformAllocation_shouldRejectInvalidDiscount(BigDecimal discount) {
        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validatePlatformAllocation(List.of(BigDecimal.TEN), BigDecimal.TEN, discount)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("checkoutsWithoutOrders")
    void validateOrders_shouldRejectCheckout_whenOrdersAreMissing(
        String scenario,
        Checkout checkout
    ) {
        assertThrows(InvalidCheckoutStateException.class, () -> validator.validateOrders(checkout));
    }

    @Test
    void validateOrders_shouldAcceptCheckout_whenOrdersExist() {
        Checkout checkout = checkout();
        checkout.setOrders(List.of(order()));

        assertDoesNotThrow(() -> validator.validateOrders(checkout));
    }

    @Test
    void validateOrderPayableTotal_shouldRejectMissingOrder() {
        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validateOrderPayableTotal(null)
        );
    }

    @ParameterizedTest(name = "payable total={0} → rejected")
    @NullSource
    @ValueSource(strings = "-1")
    void validateOrderPayableTotal_shouldRejectMissingOrNegativeTotal(BigDecimal total) {
        Order order = order();
        order.setPayableTotal(total);

        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validateOrderPayableTotal(order)
        );
    }

    @Test
    void validateOrderPayableTotal_shouldAcceptZero() {
        Order order = order();
        order.setPayableTotal(BigDecimal.ZERO);

        assertDoesNotThrow(() -> validator.validateOrderPayableTotal(order));
    }

    @Test
    void validateAppliedDiscount_shouldAcceptDiscountEqualToSubtotal() {
        assertDoesNotThrow(() -> validator.validateAppliedDiscount(BigDecimal.TEN, BigDecimal.TEN));
    }

    @ParameterizedTest(name = "discount={0}, subtotal=10 → rejected")
    @NullSource
    @ValueSource(strings = { "-1", "11" })
    void validateAppliedDiscount_shouldRejectInvalidDiscount(BigDecimal discount) {
        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validateAppliedDiscount(discount, BigDecimal.TEN)
        );
    }

    static Stream<Arguments> checkoutsWithoutOrders() {
        Checkout empty = checkout();
        empty.setOrders(List.of());
        return Stream.of(
            Arguments.of("missing checkout", null),
            Arguments.of("missing orders", checkout()),
            Arguments.of("empty orders", empty)
        );
    }
}
