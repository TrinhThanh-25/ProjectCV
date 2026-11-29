package com.example.demo.order.service;

import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.order.OrderTestData.checkout;
import static com.example.demo.testdata.order.OrderTestData.completedOrder;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.order.OrderTestData.orderItem;
import static com.example.demo.testdata.order.OrderTestData.pendingOrder;
import static com.example.demo.testdata.payment.PaymentTestData.codPaymentRequest;
import static com.example.demo.testdata.payment.PaymentTestData.pendingPayment;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static com.example.demo.testdata.user.AddressTestData.address;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import com.example.demo.cart.service.CartItemService;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.converter.OrderConverter;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.order.exception.OrderNotPayableException;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.order.service.impl.OrderServiceImpl;
import com.example.demo.order.validator.OrderValidator;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.exception.InvalidPaymentStateException;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.promotion.service.ShopVoucherRedemptionService;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.service.ShippingService;
import com.example.demo.user.entity.Address;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    EntityManager entityManager;

    @Mock
    OrderRepository orderRepository;

    @Mock
    OrderConverter orderConverter;

    @Mock
    ShippingService shippingService;

    @Mock
    PaymentService paymentService;

    @Mock
    ProductVariantService productVariantService;

    @Mock
    CartItemService cartItemService;

    @Mock
    OrderItemService orderItemService;

    @Mock
    ShopVoucherRedemptionService shopVoucherRedemptionService;

    private OrderServiceImpl service;

    @BeforeEach
    void setup() {
        service = new OrderServiceImpl(
            orderRepository,
            orderConverter,
            shippingService,
            paymentService,
            productVariantService,
            cartItemService,
            orderItemService,
            shopVoucherRedemptionService,
            new OrderValidator()
        );
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void getOrdersForUser_shouldReturnOrderSummaries() {
        Order order = order();
        when(orderRepository.findByCheckoutUserId(1L, pageable())).thenReturn(
            page(List.of(order))
        );
        List<OrderSummaryResponse> responses = List.of(new OrderSummaryResponse());
        when(orderConverter.toSummaryResponseList(List.of(order))).thenReturn(responses);

        assertThat(service.getOrdersForUser(1L, pageable()).content()).containsExactlyElementsOf(responses);
    }

    @Test
    void getOrder_shouldReturnOrderDetailsWithPaymentAndShipments() {
        Order order = order();
        givenOwnedOrder(order);
        List<ShipmentResponse> shipments = List.of(new ShipmentResponse());
        PaymentResponse payment = new PaymentResponse();
        when(shippingService.getShipmentsForOrder(6L)).thenReturn(shipments);
        when(paymentService.getLatestPaymentForOrder(6L)).thenReturn(payment);
        OrderResponse response = new OrderResponse();
        when(orderConverter.toResponse(order, shipments, payment)).thenReturn(response);

        assertThat(service.getOrder(1L, 6L)).isSameAs(response);
    }

    @Test
    void getOrderEntity_shouldRejectMissingOwnedOrder() {
        assertThrows(ResourceNotFoundException.class, () -> service.getOrderEntity(99L, 6L));
    }

    @Test
    void getOrderEntity_shouldReturnOwnedOrder() {
        Order order = order();
        givenOwnedOrder(order);

        assertThat(service.getOrderEntity(1L, 6L)).isSameAs(order);
    }

    @Test
    void payForOrder_shouldKeepReservedStockAfterPayment() {
        Order order = pendingOrder(2);
        givenLockedOrder(order);
        service.payForOrder(1L, 6L);
        InOrder sequence = inOrder(paymentService, productVariantService);
        sequence.verify(paymentService).processPaymentForOrder(order);
        verifyNoInteractions(productVariantService);

        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void payForOrder_shouldPreserveStock_whenPaymentFails() {
        Order order = pendingOrder(2);
        givenLockedOrder(order);
        doThrow(new InvalidPaymentStateException("Already paid"))
            .when(paymentService)
            .processPaymentForOrder(order);

        assertThrows(InvalidPaymentStateException.class, () -> service.payForOrder(1L, 6L));

        verifyNoInteractions(productVariantService);
        verify(productVariantService, never()).reduceStock(anyLong(), anyInt());
    }

    @Test
    void payForOrder_shouldRejectPayment_whenOrderIsNotPending() {
        Order order = completedOrder();
        givenLockedOrder(order);

        assertThrows(OrderNotPayableException.class, () -> service.payForOrder(1L, 6L));

        verifyNoInteractions(paymentService, productVariantService);
    }

    @Test
    void createOrder_shouldCreatePendingOrderWithSnapshotsAndCalculatedTotals() {
        Cart cart = emptyCart();
        CartItem cartItem = selectedCartItem();
        cartItem.setCart(cart);
        cartItem.setQuantity(1);
        cart.getCartItems().add(cartItem);
        when(cartItemService.getSelectedCartItemEntitiesForShop(1L, 2L)).thenReturn(
            List.of(cartItem)
        );
        when(orderItemService.createOrderItem(any(), same(cartItem))).thenAnswer(invocation -> {
            OrderItem item = orderItem();
            item.setOrder(invocation.getArgument(0));
            item.setLineTotal(money("100"));
            return item;
        });
        when(shopVoucherRedemptionService.calculateAppliedDiscount(any(), isNull())).thenReturn(
            money("10")
        );
        Address address = address();
        address.setAddressText("HCM");
        Checkout checkout = checkout();
        Order order = service.createOrder(checkout, cart, shop(), address, money("5"));

        assertThat(order.getCheckout()).isSameAs(checkout);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getMerchandiseTotal()).isEqualTo(money("100"));
        assertThat(order.getDiscountTotal()).isEqualTo(money("10"));
        assertThat(order.getPayableTotal()).isEqualTo(money("95"));
        assertThat(order.getRecipientNameSnapshot()).isEqualTo("Alice");
        assertThat(order.getDeliveryAddressSnapshot()).isEqualTo("HCM");
        assertThat(order.getPlacedAt()).isNotNull();
        assertDoesNotThrow(() -> UUID.fromString(order.getOrderNumber()));
        assertThat(order.getOrderItems().getFirst().getOrder()).isSameAs(order);

        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_shouldRejectOrder_whenNoCartItemsAreSelected() {
        Cart cart = emptyCart();

        assertThrows(NoSelectedCartItemsException.class, () ->
            service.createOrder(checkout(), cart, shop(), address(), BigDecimal.ZERO)
        );

        verifyNoInteractions(orderItemService, orderRepository);
    }

    @Test
    void saveOrder_shouldPersistItemsPaymentAndVoucherWithSavedParent() {
        Order order = pendingOrder();
        Cart cart = emptyCart();
        PaymentRequest request = codPaymentRequest();
        when(orderRepository.saveAndFlush(order)).thenReturn(order);
        when(orderItemService.saveOrderItems(order.getOrderItems())).thenReturn(
            order.getOrderItems()
        );
        Payment payment = pendingPayment();
        payment.setOrder(order);
        when(paymentService.createPendingPaymentForOrder(order, request)).thenReturn(payment);

        assertThat(service.saveOrder(order, cart, request)).isSameAs(order);
        assertThat(order.getPayments()).isEqualTo(List.of(payment));

        InOrder sequence = inOrder(
            orderRepository,
            orderItemService,
            paymentService,
            shopVoucherRedemptionService
        );
        sequence.verify(orderRepository).saveAndFlush(order);
        sequence.verify(orderItemService).saveOrderItems(order.getOrderItems());
        sequence.verify(paymentService).createPendingPaymentForOrder(order, request);
        sequence.verify(shopVoucherRedemptionService).createShopVoucherRedemption(order, null);
    }

    @Test
    void applyPlatformDiscount_shouldUpdateOrderAndPendingPayment() {
        Order order = order();
        when(orderRepository.saveAndFlush(order)).thenReturn(order);
        service.applyPlatformDiscount(order, money("20"));
        service.applyPlatformDiscount(order, money("20"));

        assertThat(order.getPayableTotal()).isEqualTo(money("75.00"));
        assertThat(order.getDiscountTotal()).isEqualTo(money("10.00"));

        verify(paymentService, times(2)).updatePendingPaymentAmount(6L, money("75.00"));
    }

    @Test
    void applyPlatformDiscount_shouldRejectExcessiveDiscountWithoutSaving() {
        Order order = order();

        assertThrows(InvalidOrderTotalException.class, () ->
            service.applyPlatformDiscount(order, money("91"))
        );
        assertThat(order.getPayableTotal()).isEqualTo(money("95.00"));

        verifyNoInteractions(orderRepository, paymentService);
    }

    private void givenOwnedOrder(Order order) {
        when(orderRepository.findByCheckoutUserIdAndId(1L, order.getId())).thenReturn(Optional.of(order));
    }

    private void givenLockedOrder(Order order) {
        when(orderRepository.findForUpdateByCheckoutUserIdAndId(1L, order.getId())).thenReturn(Optional.of(order));
    }
}
