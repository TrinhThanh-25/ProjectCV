package com.example.demo.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class OrderItemServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    @Autowired
    OrderItemService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
    }

    @Test
    void createOrderItem_shouldPersistCurrentCatalogSnapshots() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        jdbc.update("DELETE FROM order_items WHERE id=?", purchase.itemId());
        Order order = orders.orderEntity(purchase.orderId());
        CartItem cartItem = new CartItem();
        cartItem.setProductVariant(
            entityManager.find(ProductVariant.class, purchase.catalog().variantId())
        );
        cartItem.setQuantity(1);
        OrderItem item = service.createOrderItem(order, cartItem);
        order.setOrderItems(List.of(item));
        OrderItem saved = service.saveOrderItems(List.of(item)).getFirst();
        Long itemId = saved.getId();
        OrderItem loaded = service.getOrderItemEntity(
            purchase.userId(),
            purchase.orderId(),
            itemId
        );

        assertThat(loaded.getProductNameSnapshot()).isEqualTo("Test product");
        assertThat(loaded.getVariantOptionsSnapshot()).isEqualTo("Blue / M");
        assertThat(new BigDecimal("100").compareTo(loaded.getLineTotal())).isEqualTo(0);
    }

    @Test
    void getOrderItemEntity_shouldRejectForeignOwner() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        jdbc.update("DELETE FROM order_items WHERE id=?", purchase.itemId());
        Order order = orders.orderEntity(purchase.orderId());
        CartItem cartItem = new CartItem();
        cartItem.setProductVariant(
            entityManager.find(ProductVariant.class, purchase.catalog().variantId())
        );
        cartItem.setQuantity(1);
        OrderItem item = service.createOrderItem(order, cartItem);
        order.setOrderItems(List.of(item));
        OrderItem saved = service.saveOrderItems(List.of(item)).getFirst();
        Long itemId = saved.getId();

        assertThrows(ResourceNotFoundException.class, () ->
            service.getOrderItemEntity(-1L, purchase.orderId(), itemId)
        );
    }

    @ParameterizedTest(name = "order status={0} → sold quantity={1}")
    @CsvSource({ "COMPLETED, 2", "PENDING, 0" })
    void getSoldQuantityForProduct_shouldCountOnlyCompletedOrders(
        OrderStatus status,
        int expected
    ) {
        OrderFixtures.Purchase purchase = orders.purchase(status);

        assertThat(service.getSoldQuantityForProduct(purchase.catalog().productId())).isEqualTo(
            expected
        );
    }

    @Test
    void validateReviewableOrderItem_shouldAcceptCompletedOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);

        assertDoesNotThrow(() ->
            service.validateReviewableOrderItem(
                service.getOrderItemEntity(purchase.userId(), purchase.orderId(), purchase.itemId())
            )
        );
    }

    @Test
    void validateReviewableOrderItem_shouldRejectPendingOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);

        assertThrows(OrderItemNotReviewableException.class, () ->
            service.validateReviewableOrderItem(
                service.getOrderItemEntity(purchase.userId(), purchase.orderId(), purchase.itemId())
            )
        );
    }
}
