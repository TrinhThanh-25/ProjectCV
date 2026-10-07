package com.example.demo.order.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.converter.OrderConverter;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.shipping.service.ShippingService;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderConverter orderConverter;
    private final ShippingService shippingService;
    private final PaymentService paymentService;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderConverter orderConverter,
            ShippingService shippingService,
            PaymentService paymentService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderConverter = orderConverter;
        this.shippingService = shippingService;
        this.paymentService = paymentService;
    }

    @Override
    public List<OrderSummaryResponse> getOrdersForUser(Long userId) {
        List<Order> orders = orderRepository.findByCheckoutUserIdOrderByPlacedAtDescIdDesc(userId);
        return orderConverter.toSummaryResponseList(orders);
    }

    @Override
    public OrderResponse getOrder(Long userId, Long orderId) {
        Order order = getRequiredOrderForUser(userId, orderId);
        OrderResponse response = orderConverter.toResponse(order);
        response.setShipments(shippingService.getShipmentsForOrder(order.getId()));
        response.setPayment(paymentService.getLatestPaymentForOrder(order.getId()));
        return response;
    }

    @Override
    public Order getRequiredOrderForUser(Long userId, Long orderId) {
        return orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    @Override
    public OrderItem getReviewableOrderItem(Long userId, Long orderId, Long orderItemId) {
        OrderItem orderItem = orderItemRepository.findByOrderCheckoutUserIdAndOrderIdAndId(
                        userId,
                        orderId,
                        orderItemId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order item not found"
                ));
        OrderStatus orderStatus = orderItem.getOrder().getOrderStatus();
        if (orderStatus != OrderStatus.DELIVERED && orderStatus != OrderStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only items from delivered or completed orders can be reviewed"
            );
        }
        return orderItem;
    }

    @Override
    public long getSoldQuantityForProduct(Long productId) {
        Long quantity = orderItemRepository.sumQuantityByProductIdAndOrderStatus(
                productId,
                OrderStatus.COMPLETED
        );
        return quantity == null ? 0L : quantity;
    }

    @Override
    public void payForOrder(Long userId, Long orderId) {
        Order order = getRequiredOrderForUser(userId, orderId);
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending orders can be paid for"
            );
        }
        // call payment online gateway to process payment
        // if failed, still pending but set expiration time to 5 minutes later.
        // if successful, set payment status to SUCCESS and minus stock quantity of each product variant, minus voucher quantity, and set order status to PAID 
    }
}
