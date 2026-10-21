package com.example.demo.order.service;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.order.validator.OrderItemValidator;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderItemServiceImpl implements OrderItemService {

    private final OrderItemValidator orderItemValidator;
    private final OrderItemRepository repository;
    private final ProductVariantService productVariantService;

    @Override
    @Transactional(readOnly = true)
    public OrderItem createOrderItem(Order order, CartItem cartItem) {
        ProductVariant variant = productVariantService.getProductVariantEntity(
            cartItem.getProductVariant().getId()
        );
        productVariantService.validateQuantity(variant, cartItem.getQuantity());
        orderItemValidator.validateShop(order, variant);
        BigDecimal price = variant.getSellingPrice();
        orderItemValidator.validatePrice(price);
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(cartItem.getQuantity()));
        return OrderItem.builder()
            .order(order)
            .productVariant(variant)
            .productNameSnapshot(variant.getProduct().getProductName())
            .variantOptionsSnapshot(variant.getOptionCombination())
            .imageUrlSnapshot(variant.getImageUrl())
            .unitPriceSnapshot(price)
            .quantity(cartItem.getQuantity())
            .lineTotal(subtotal)
            .build();
    }

    @Override
    @Transactional
    public List<OrderItem> saveOrderItems(List<OrderItem> orderItems) {
        return repository.saveAllAndFlush(orderItems);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderItem getOrderItemEntity(Long userId, Long orderId, Long orderItemId) {
        return repository
            .findByOrderCheckoutUserIdAndOrderIdAndId(userId, orderId, orderItemId)
            .orElseThrow(() -> new ResourceNotFoundException("Order item not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public long getSoldQuantityForProduct(Long productId) {
        Long quantity = repository.sumQuantityByProductIdAndOrderStatus(
            productId,
            OrderStatus.COMPLETED
        );
        return quantity == null ? 0L : quantity;
    }

    @Override
    public void validateReviewableOrderItem(OrderItem orderItem) {
        orderItemValidator.validateReviewableOrderItem(orderItem);
    }
}
