package com.example.demo.order.validator;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.order.exception.OrderNotPayableException;
import com.example.demo.order.exception.ReceiptNotAllowedException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderValidator {

    public void validateSavedCheckout(Order order) {
        if (order.getCheckout() == null || order.getCheckout().getId() == null) {
            throw new InvalidCheckoutStateException(
                "Checkout must be saved before saving an order"
            );
        }
    }

    public void validateOrderItems(List<OrderItem> orderItems) {
        if (orderItems.isEmpty()) {
            throw new InvalidOrderStateException("Order must contain order items");
        }
    }

    public void validateSelectedCartItems(List<CartItem> cartItems) {
        if (cartItems.isEmpty()) {
            throw new NoSelectedCartItemsException("Order must contain selected cart items");
        }
    }

    public void validateItemsForMerchandiseTotal(List<OrderItem> items) {
        if (items == null || items.isEmpty()) {
            throw new InvalidOrderStateException(
                "Order must contain order items to calculate merchandise total"
            );
        }
    }

    public void validatePayableOrder(Order order) {
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            throw new OrderNotPayableException("Only pending orders can be paid for");
        }
    }

    public void validateReceiptConfirmation(Order order) {
        if (order.getOrderStatus() != OrderStatus.SHIPPED && order.getOrderStatus() != OrderStatus.DELIVERED) {
            throw new ReceiptNotAllowedException("Only shipped or delivered orders can be confirmed received");
        }
    }

    public void validatePlatformDiscount(Order order, BigDecimal discount) {
        if (
            discount == null ||
            discount.signum() < 0 ||
            discount.compareTo(order.getMerchandiseTotal().subtract(order.getDiscountTotal())) > 0
        ) {
            throw new InvalidOrderTotalException(
                "Platform discount must not exceed eligible merchandise"
            );
        }
    }
}
