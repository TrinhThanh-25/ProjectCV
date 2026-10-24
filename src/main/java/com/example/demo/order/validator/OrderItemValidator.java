package com.example.demo.order.validator;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InvalidProductPriceException;
import com.example.demo.catalog.util.ProductVariantUtils;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidOrderStateException;
import java.math.BigDecimal;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class OrderItemValidator {

    public void validateReviewableOrderItem(OrderItem orderItem) {
        OrderStatus status = orderItem.getOrder().getOrderStatus();
        if (status != OrderStatus.DELIVERED && status != OrderStatus.COMPLETED) {
            throw new OrderItemNotReviewableException(
                "Only items from delivered or completed orders can be reviewed"
            );
        }
    }

    public void validateShop(Order order, ProductVariant variant) {
        if (!Objects.equals(variant.getProduct().getShop().getId(), order.getShop().getId())) {
            throw new InvalidOrderStateException("Order item must belong to the order's shop");
        }
    }

    public void validatePrice(BigDecimal price) {
        if (!ProductVariantUtils.isValidPrice(price)) {
            throw new InvalidProductPriceException("Product variant price is invalid");
        }
    }
}
