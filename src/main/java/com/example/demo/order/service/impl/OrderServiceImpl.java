package com.example.demo.order.service.impl;

import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.service.CartItemService;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.order.converter.OrderConverter;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.order.service.OrderService;
import com.example.demo.order.validator.OrderValidator;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.order.exception.ReceiptNotAllowedException;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.service.ShopVoucherRedemptionService;
import com.example.demo.shipping.service.ShippingService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.Address;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderServiceImpl implements OrderService {

    @PersistenceContext
    private EntityManager entityManager;

    private final OrderValidator orderValidator;
    private final OrderRepository orderRepository;
    private final OrderConverter orderConverter;
    private final ShippingService shippingService;
    private final PaymentService paymentService;
    private final ProductVariantService productVariantService;
    private final CartItemService cartItemService;
    private final OrderItemService orderItemService;
    private final ShopVoucherRedemptionService shopVoucherRedemptionService;

    public OrderServiceImpl(
        OrderRepository orderRepository,
        OrderConverter orderConverter,
        ShippingService shippingService,
        PaymentService paymentService,
        ProductVariantService productVariantService,
        CartItemService cartItemService,
        OrderItemService orderItemService,
        ShopVoucherRedemptionService shopVoucherRedemptionService,
        OrderValidator orderValidator
    ) {
        this.orderValidator = orderValidator;
        this.orderRepository = orderRepository;
        this.orderConverter = orderConverter;
        this.shippingService = shippingService;
        this.paymentService = paymentService;
        this.productVariantService = productVariantService;
        this.cartItemService = cartItemService;
        this.orderItemService = orderItemService;
        this.shopVoucherRedemptionService = shopVoucherRedemptionService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> getOrdersForUser(Long userId, Pageable pageable) {
        Page<Order> orders = orderRepository.findByCheckoutUserId(userId, pageable);
        if (orders.hasContent()) {
            orderRepository.findWithOrderItemsByIdIn(orders.getContent().stream().map(Order::getId).toList());
        }
        return PageConverter.toResponse(orders, orderConverter.toSummaryResponseList(orders.getContent()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> getOrdersForUser(
            Long userId, Pageable pageable, com.example.demo.order.dto.request.OrderFilter filter) {
        filter.validate();
        Page<Order> orders =
                orderRepository.findAll(
                        com.example.demo.order.repository.query.OrderSpecifications.scoped(
                                userId, filter, null),
                        pageable);
        if(orders.hasContent())orderRepository.findWithOrderItemsByIdIn(orders.stream().map(Order::getId).toList());
        return PageConverter.toResponse(orders,orderConverter.toSummaryResponseList(orders.getContent()));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<com.example.demo.order.enums.OrderTab, Long> getTabCounts(
            Long userId, com.example.demo.order.dto.request.OrderFilter filter) {
        filter.validate();var counts=new java.util.LinkedHashMap<com.example.demo.order.enums.OrderTab,Long>();
        for (var tab : com.example.demo.order.enums.OrderTab.values())
            counts.put(
                    tab,
                    orderRepository.count(
                            com.example.demo.order.repository.query.OrderSpecifications.scoped(
                                    userId, filter, tab)));
        return counts;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long userId, Long orderId) {
        Order order = getOrderEntity(userId, orderId);
        return orderConverter.toResponse(
            order,
            shippingService.getShipmentsForOrder(order.getId()),
            paymentService.getLatestPaymentForOrder(order.getId())
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Order getOrderEntity(Long userId, Long orderId) {
        return getOrderEntity(orderRepository.findByCheckoutUserIdAndId(userId, orderId));
    }

    @Override
    @Transactional
    public void payForOrder(Long userId, Long orderId) {
        Order order = lockPayForOrderResources(userId, orderId);
        paymentService.processPaymentForOrder(order);
    }

    @Override
    @Transactional
    public void confirmReceipt(Long userId, Long orderId) {
        Order order = getOrderEntity(orderRepository.findForUpdateByCheckoutUserIdAndId(userId, orderId));
        entityManager.refresh(order);
        if (order.getOrderStatus() == OrderStatus.COMPLETED) {
            return;
        }
        orderValidator.validateReceiptConfirmation(order);
        if (paymentService.getLatestPaymentForOrder(orderId).getPaymentStatus() != PaymentStatus.SUCCESS) {
            throw new ReceiptNotAllowedException("Payment must succeed before confirming receipt");
        }
        reduceStockQuantity(order);
        order.setOrderStatus(OrderStatus.COMPLETED);
        orderRepository.saveAndFlush(order);
    }

    private Order lockPayForOrderResources(Long userId, Long orderId) {
        Order order = getOrderEntity(
            orderRepository.findForUpdateByCheckoutUserIdAndId(userId, orderId)
        );
        entityManager.refresh(order);
        orderValidator.validatePayableOrder(order);
        return order;
    }

    @Override
    @Transactional(readOnly = true)
    public Order createOrder(
        Checkout checkout,
        Cart cart,
        Shop shop,
        Address deliveryAddress,
        BigDecimal shippingFee
    ) {
        Long shopId = shop.getId();
        List<CartItem> cartItemsForShop = cartItemService.getSelectedCartItemEntitiesForShop(
            cart.getUser().getId(),
            shopId
        );
        ShopVoucher shopVoucher = getShopVoucherForOrder(cart, shopId);

        Order order = Order.builder()
            .checkout(checkout)
            .orderNumber(UUID.randomUUID().toString())
            .placedAt(Instant.now())
            .orderStatus(OrderStatus.PENDING)
            .shippingFee(shippingFee)
            .recipientNameSnapshot(deliveryAddress.getRecipientName())
            .recipientPhoneSnapshot(deliveryAddress.getRecipientPhone())
            .deliveryAddressSnapshot(deliveryAddress.getAddressText())
            .shop(shop)
            .build();
        List<OrderItem> orderItems = createListOrderItems(order, cartItemsForShop);
        orderValidator.validateOrderItems(orderItems);
        order.setOrderItems(orderItems);

        BigDecimal merchandiseTotal = calculateMerchandiseTotal(order);
        order.setMerchandiseTotal(merchandiseTotal);
        BigDecimal discountTotal = shopVoucherRedemptionService.calculateAppliedDiscount(
            order,
            shopVoucher
        );
        order.setDiscountTotal(discountTotal);
        order.setPayableTotal(calculatePayableTotal(merchandiseTotal, discountTotal, shippingFee));
        return order;
    }

    @Override
    @Transactional
    public Order saveOrder(Order order, Cart cart, PaymentRequest paymentRequest) {
        orderValidator.validateSavedCheckout(order);
        Order savedOrder = orderRepository.saveAndFlush(order);
        savedOrder.setOrderItems(orderItemService.saveOrderItems(savedOrder.getOrderItems()));
        savedOrder.setPayments(createListPayments(savedOrder, paymentRequest));
        shopVoucherRedemptionService.createShopVoucherRedemption(
            savedOrder,
            getShopVoucherForOrder(cart, savedOrder.getShop().getId())
        );
        return savedOrder;
    }

    @Override
    @Transactional
    public void applyPlatformDiscount(Order order, BigDecimal discount) {
        orderValidator.validatePlatformDiscount(order, discount);
        // Shop discount stays in discountTotal; platform usage has its checkout-level snapshot.
        order.setPayableTotal(calculatePayableTotal(order.getMerchandiseTotal(),
            order.getDiscountTotal(), order.getShippingFee()).subtract(discount));
        Order savedOrder = orderRepository.saveAndFlush(order);
        paymentService.updatePendingPaymentAmount(savedOrder.getId(), savedOrder.getPayableTotal());
    }

    private Order getOrderEntity(Optional<Order> order) {
        return order.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private ShopVoucher getShopVoucherForOrder(Cart cart, Long shopId) {
        return cart
            .getShopVouchers()
            .stream()
            .map(selection -> selection.getShopVoucher())
            .filter(voucher -> Objects.equals(voucher.getShop().getId(), shopId))
            .findFirst()
            .orElse(null);
    }

    private void reduceStockQuantity(Order order) {
        for (OrderItem orderItem : order.getOrderItems().stream()
            .sorted(Comparator.comparing(item -> item.getProductVariant().getId())).toList()) {
            productVariantService.reduceStock(
                orderItem.getProductVariant().getId(),
                orderItem.getQuantity()
            );
        }
    }

    private List<OrderItem> createListOrderItems(Order order, List<CartItem> cartItems) {
        orderValidator.validateSelectedCartItems(cartItems);
        List<OrderItem> items = new ArrayList<>();
        for (CartItem cartItem : cartItems) {
            items.add(orderItemService.createOrderItem(order, cartItem));
        }
        return items;
    }

    private List<Payment> createListPayments(Order order, PaymentRequest paymentRequest) {
        return new ArrayList<>(
            List.of(paymentService.createPendingPaymentForOrder(order, paymentRequest))
        );
    }

    private BigDecimal calculateMerchandiseTotal(Order order) {
        List<OrderItem> items = order.getOrderItems();
        orderValidator.validateItemsForMerchandiseTotal(items);
        return items.stream().map(OrderItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calculatePayableTotal(
        BigDecimal merchandiseTotal,
        BigDecimal discountTotal,
        BigDecimal shippingFee
    ) {
        return merchandiseTotal.subtract(discountTotal).add(shippingFee);
    }
}
