package com.example.demo.order.validator;

import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.order.OrderTestData.orderItem;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.exception.NoSelectedCartItemsException;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.order.exception.OrderNotPayableException;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class OrderValidatorTest {

    private final OrderValidator validator = new OrderValidator();

    @Test
    void validateSavedCheckout_shouldAcceptPersistedCheckout() {
        assertDoesNotThrow(() -> validator.validateSavedCheckout(order()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsavedCheckouts")
    void validateSavedCheckout_shouldRejectMissingOrUnsavedCheckout(
        String scenario,
        Checkout checkout
    ) {
        Order order = order();
        order.setCheckout(checkout);

        assertThrows(InvalidCheckoutStateException.class, () ->
            validator.validateSavedCheckout(order)
        );
    }

    @Test
    void validateOrderItems_shouldRejectEmptyItems() {
        assertThrows(InvalidOrderStateException.class, () ->
            validator.validateOrderItems(List.of())
        );
    }

    @Test
    void validateOrderItems_shouldAcceptExistingItems() {
        assertDoesNotThrow(() -> validator.validateOrderItems(List.of(orderItem())));
    }

    @Test
    void validateSelectedCartItems_shouldRejectEmptySelection() {
        assertThrows(NoSelectedCartItemsException.class, () ->
            validator.validateSelectedCartItems(List.of())
        );
    }

    @Test
    void validateSelectedCartItems_shouldAcceptSelectedItems() {
        assertDoesNotThrow(() -> validator.validateSelectedCartItems(List.of(selectedCartItem())));
    }

    @ParameterizedTest(name = "items={0} → cannot calculate merchandise total")
    @NullAndEmptySource
    void validateItemsForMerchandiseTotal_shouldRejectMissingOrEmptyItems(List<OrderItem> items) {
        assertThrows(InvalidOrderStateException.class, () ->
            validator.validateItemsForMerchandiseTotal(items)
        );
    }

    @Test
    void validateItemsForMerchandiseTotal_shouldAcceptExistingItems() {
        assertDoesNotThrow(() -> validator.validateItemsForMerchandiseTotal(List.of(orderItem())));
    }

    @Test
    void validatePayableOrder_shouldAcceptPendingOrder() {
        assertDoesNotThrow(() -> validator.validatePayableOrder(order()));
    }

    @ParameterizedTest(name = "order status={0} → payment rejected")
    @EnumSource(value = OrderStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
    void validatePayableOrder_shouldRejectNonPendingOrder(OrderStatus status) {
        Order order = order();
        order.setOrderStatus(status);

        assertThrows(OrderNotPayableException.class, () -> validator.validatePayableOrder(order));
    }

    @ParameterizedTest(name = "platform discount={0}, net merchandise=90 → accepted")
    @ValueSource(strings = { "90", "0" })
    void validatePlatformDiscount_shouldAcceptDiscountWithinNetMerchandise(BigDecimal discount) {
        assertDoesNotThrow(() -> validator.validatePlatformDiscount(order(), discount));
    }

    @ParameterizedTest(name = "platform discount={0}, net merchandise=90 → rejected")
    @NullSource
    @ValueSource(strings = { "91", "-1" })
    void validatePlatformDiscount_shouldRejectInvalidDiscount(BigDecimal discount) {
        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validatePlatformDiscount(order(), discount)
        );
    }

    static Stream<Arguments> unsavedCheckouts() {
        return Stream.of(
            Arguments.of("missing checkout", null),
            Arguments.of("checkout without ID", new Checkout())
        );
    }
}
