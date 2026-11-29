package com.example.demo.order.service;

import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.common.StatisticsTestData.entityCount;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.order.OrderTestData.orderItem;
import static com.example.demo.testdata.order.OrderTestData.reviewableOrderItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InvalidProductPriceException;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.order.service.impl.OrderItemServiceImpl;
import com.example.demo.order.validator.OrderItemValidator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderItemServiceImplTest {

    @Mock
    OrderItemRepository orderItemRepository;

    @Mock
    ProductVariantService productVariantService;

    private OrderItemServiceImpl service;

    @BeforeEach
    void setup() {
        service = new OrderItemServiceImpl(
            new OrderItemValidator(),
            orderItemRepository,
            productVariantService
        );
    }

    @Test
    void createOrderItem_shouldSnapshotCurrentVariantPrice() {
        ProductVariant current = variant();
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(current);
        CartItem cartItem = selectedCartItem();
        cartItem.setQuantity(3);
        Order order = order();
        OrderItem item = service.createOrderItem(order, cartItem);

        assertThat(item.getOrder()).isSameAs(order);
        assertThat(item.getProductVariant()).isSameAs(current);
        assertThat(item.getProductNameSnapshot()).isEqualTo("Demo product");
        assertThat(item.getVariantOptionsSnapshot()).isEqualTo("Blue / M");
        assertThat(item.getImageSnapshot()).isSameAs(current.getImage());
        assertThat(item.getUnitPriceSnapshot()).isEqualTo(money("100.00"));
        assertThat(item.getLineTotal()).isEqualTo(money("300.00"));

        verify(productVariantService).validateQuantity(current, Integer.valueOf(3));
        verifyNoInteractions(orderItemRepository);
    }

    @Test
    void createOrderItem_shouldRejectDifferentShop() {
        ProductVariant current = variant();
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(current);
        CartItem cartItem = selectedCartItem();
        cartItem.setQuantity(1);
        current.getProduct().getShop().setId(99L);

        assertThrows(InvalidOrderStateException.class, () ->
            service.createOrderItem(order(), cartItem)
        );
    }

    @Test
    void createOrderItem_shouldRejectMissingPrice() {
        ProductVariant current = variant();
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(current);
        CartItem cartItem = selectedCartItem();
        cartItem.setQuantity(1);
        current.setSellingPrice(null);

        assertThrows(InvalidProductPriceException.class, () ->
            service.createOrderItem(order(), cartItem)
        );
    }

    @Test
    void saveOrderItems_shouldPersistItems() {
        List<OrderItem> items = List.of(orderItem());
        when(orderItemRepository.saveAllAndFlush(items)).thenReturn(items);

        assertThat(service.saveOrderItems(items)).isSameAs(items);
    }

    @Test
    void getOrderItemEntity_shouldReturnOwnedItem() {
        OrderItem item = orderItem();
        item.setId(9L);
        when(orderItemRepository.findByOrderCheckoutUserIdAndOrderIdAndId(1L, 6L, 9L)).thenReturn(
            Optional.of(item)
        );

        assertThat(service.getOrderItemEntity(1L, 6L, 9L)).isSameAs(item);
    }

    @Test
    void getOrderItemEntity_shouldRejectForeignItem() {
        assertThrows(ResourceNotFoundException.class, () -> service.getOrderItemEntity(2L, 6L, 9L));
    }

    @ParameterizedTest(name = "completed quantity={0} → sold quantity={1}")
    @CsvSource(value = { "NULL, 0", "7, 7" }, nullValues = "NULL")
    void getSoldQuantityForProduct_shouldReturnCompletedQuantityWithZeroDefault(
        Long quantity,
        long expected
    ) {
        when(
            orderItemRepository.sumQuantitiesByProductIds(List.of(3L), OrderStatus.COMPLETED)
        ).thenReturn(quantity == null ? List.of() : List.of(entityCount(3L, quantity)));

        assertThat(service.getSoldQuantityForProduct(3L)).isEqualTo(expected);
    }

    @Test
    void validateReviewableOrderItem_shouldRejectPendingOrder() {
        OrderItem item = orderItem();

        assertThrows(OrderItemNotReviewableException.class, () ->
            service.validateReviewableOrderItem(item)
        );
    }

    @Test
    void validateReviewableOrderItem_shouldAcceptDeliveredOrder() {
        OrderItem item = reviewableOrderItem();

        assertDoesNotThrow(() -> service.validateReviewableOrderItem(item));
    }

    @Test
    void getSoldQuantitiesForProducts_shouldReturnCompletedSalesByProductId() {
        when(orderItemRepository.sumQuantitiesByProductIds(List.of(3L, 4L), OrderStatus.COMPLETED))
            .thenReturn(List.of(entityCount(3L, 12L)));

        assertThat(service.getSoldQuantitiesForProducts(List.of(3L, 4L)))
            .containsExactlyEntriesOf(Map.of(3L, 12L));
    }

    @Test
    void getSoldQuantitiesForProducts_shouldAvoidQueries_whenIdsAreEmpty() {
        assertThat(service.getSoldQuantitiesForProducts(List.of())).isEmpty();
        verifyNoInteractions(orderItemRepository);
    }
}
