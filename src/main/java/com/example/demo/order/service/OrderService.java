package com.example.demo.order.service;

import com.example.demo.cart.entity.Cart;
import com.example.demo.common.response.PageResponse;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.Address;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;

public interface OrderService {
    PageResponse<OrderSummaryResponse> getOrdersForUser(Long userId, Pageable pageable);

    PageResponse<OrderSummaryResponse> getOrdersForUser(Long userId, Pageable pageable, com.example.demo.order.dto.request.OrderFilter filter);
    java.util.Map<com.example.demo.order.enums.OrderTab,Long> getTabCounts(Long userId, com.example.demo.order.dto.request.OrderFilter filter);

    OrderResponse getOrder(Long userId, Long orderId);

    Order getOrderEntity(Long userId, Long orderId);

    void payForOrder(Long userId, Long orderId);

    void confirmReceipt(Long userId, Long orderId);

    Order createOrder(
        Checkout checkout,
        Cart cart,
        Shop shop,
        Address deliveryAddress,
        BigDecimal shippingFee
    );

    Order saveOrder(Order order, Cart cart, PaymentRequest paymentRequest);

    void applyPlatformDiscount(Order order, BigDecimal discount);
}
