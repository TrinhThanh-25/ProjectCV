package com.example.demo.order.validator;

import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.order.OrderTestData.orderItem;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InvalidProductPriceException;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidOrderStateException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class OrderItemValidatorTest {

    private final OrderItemValidator validator = new OrderItemValidator();

    @ParameterizedTest(name = "order status={0} → review allowed")
    @EnumSource(value = OrderStatus.class, names = { "DELIVERED", "COMPLETED" })
    void validateReviewableOrderItem_shouldAcceptDeliveredOrCompletedOrder(OrderStatus status) {
        OrderItem item = orderItem();
        item.getOrder().setOrderStatus(status);

        assertDoesNotThrow(() -> validator.validateReviewableOrderItem(item));
    }

    @ParameterizedTest(name = "order status={0} → review rejected")
    @EnumSource(
        value = OrderStatus.class,
        names = { "DELIVERED", "COMPLETED" },
        mode = EnumSource.Mode.EXCLUDE
    )
    void validateReviewableOrderItem_shouldRejectUndeliveredOrder(OrderStatus status) {
        OrderItem item = orderItem();
        item.getOrder().setOrderStatus(status);

        assertThrows(OrderItemNotReviewableException.class, () ->
            validator.validateReviewableOrderItem(item)
        );
    }

    @Test
    void validateShop_shouldAcceptMatchingShop() {
        assertDoesNotThrow(() -> validator.validateShop(order(), variant()));
    }

    @Test
    void validateShop_shouldRejectDifferentShop() {
        ProductVariant variant = variant();
        variant.getProduct().getShop().setId(99L);

        assertThrows(InvalidOrderStateException.class, () ->
            validator.validateShop(order(), variant)
        );
    }

    @ParameterizedTest(name = "price={0} → accepted")
    @ValueSource(strings = { "0", "1" })
    void validatePrice_shouldAcceptNonNegativePrice(BigDecimal price) {
        assertDoesNotThrow(() -> validator.validatePrice(price));
    }

    @ParameterizedTest(name = "price={0} → rejected")
    @NullSource
    @ValueSource(strings = "-1")
    void validatePrice_shouldRejectMissingOrNegativePrice(BigDecimal price) {
        assertThrows(InvalidProductPriceException.class, () -> validator.validatePrice(price));
    }
}
