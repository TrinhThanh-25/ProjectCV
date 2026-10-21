package com.example.demo.order.converter;

import static com.example.demo.testdata.order.OrderTestData.order;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderConverterTest {

    @Mock
    private OrderItemConverter orderItemConverter;

    @Mock
    private ShopConverter shopConverter;

    @InjectMocks
    private OrderConverter converter;

    private final LocalDateTime placedAt = LocalDateTime.of(2025, 1, 2, 12, 0);

    @Test
    void toResponse_shouldMapAllTotalsSnapshotsAndNestedResponses() {
        Order order = populatedOrder();
        List<OrderItemResponse> items = List.of(
            OrderItemResponse.builder().id(7L).productNameSnapshot("Snapshot").build()
        );
        List<ShipmentResponse> shipments = List.of(
            ShipmentResponse.builder().id(8L).trackingNumber("TRACK").build()
        );
        PaymentResponse payment = PaymentResponse.builder()
            .id(9L)
            .amount(new BigDecimal("95"))
            .build();
        when(orderItemConverter.toResponseList(order.getOrderItems())).thenReturn(items);

        OrderResponse result = converter.toResponse(order, shipments, payment);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                OrderResponse.builder()
                    .id(6L)
                    .orderNumber("ORDER-6")
                    .placedAt(placedAt)
                    .orderStatus(OrderStatus.PENDING)
                    .merchandiseTotal(new BigDecimal("100.00"))
                    .discountTotal(new BigDecimal("10.00"))
                    .shippingFee(new BigDecimal("5.00"))
                    .payableTotal(new BigDecimal("95.00"))
                    .recipientNameSnapshot("Alice")
                    .recipientPhoneSnapshot("0901234567")
                    .deliveryAddressSnapshot("HCM")
                    .checkoutId(5L)
                    .shopId(2L)
                    .items(items)
                    .shipments(shipments)
                    .payment(payment)
                    .build()
            );
    }

    @Test
    void toResponse_shouldDefaultMissingAssociationsWithoutInventingNestedData() {
        OrderResponse result = converter.toResponse(new Order(), List.of(), null);

        assertThat(result.getCheckoutId()).isNull();
        assertThat(result.getShopId()).isNull();
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getShipments()).isEmpty();
        assertThat(result.getPayment()).isNull();
    }

    @Test
    void toSummaryResponse_shouldMapIdentityStatusTotalAndConvertedItemsAndShop() {
        Order order = populatedOrder();
        List<OrderItemResponse> items = List.of(OrderItemResponse.builder().id(7L).build());
        ShopSummaryResponse shop = ShopSummaryResponse.builder()
            .id(2L)
            .shopName("Demo shop")
            .build();
        when(orderItemConverter.toResponseList(order.getOrderItems())).thenReturn(items);
        when(shopConverter.toSummaryResponse(order.getShop(), null, null, null, null)).thenReturn(
            shop
        );

        OrderSummaryResponse result = converter.toSummaryResponse(order);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                OrderSummaryResponse.builder()
                    .id(6L)
                    .orderNumber("ORDER-6")
                    .orderStatus(OrderStatus.PENDING)
                    .payableTotal(new BigDecimal("95.00"))
                    .items(items)
                    .shop(shop)
                    .build()
            );
    }

    @Test
    void toSummaryResponseList_shouldMapOrdersInInputOrder() {
        Order first = Order.builder()
            .id(9L)
            .orderNumber("FIRST")
            .orderStatus(OrderStatus.PENDING)
            .payableTotal(BigDecimal.TEN)
            .build();
        Order second = Order.builder()
            .id(2L)
            .orderNumber("SECOND")
            .orderStatus(OrderStatus.PENDING)
            .payableTotal(BigDecimal.ONE)
            .build();

        List<OrderSummaryResponse> result = converter.toSummaryResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    OrderSummaryResponse.builder()
                        .id(9L)
                        .orderNumber("FIRST")
                        .orderStatus(OrderStatus.PENDING)
                        .payableTotal(BigDecimal.TEN)
                        .items(List.of())
                        .build(),
                    OrderSummaryResponse.builder()
                        .id(2L)
                        .orderNumber("SECOND")
                        .orderStatus(OrderStatus.PENDING)
                        .payableTotal(BigDecimal.ONE)
                        .items(List.of())
                        .build()
                )
            );
    }

    @Test
    void toSummaryResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toSummaryResponseList(List.of())).isEmpty();
    }

    private Order populatedOrder() {
        Order order = order();
        order.setOrderNumber("ORDER-6");
        order.setPlacedAt(placedAt);
        order.setRecipientNameSnapshot("Alice");
        order.setRecipientPhoneSnapshot("0901234567");
        order.setDeliveryAddressSnapshot("HCM");
        order.setOrderItems(List.of(OrderItem.builder().id(7L).build()));
        return order;
    }
}
