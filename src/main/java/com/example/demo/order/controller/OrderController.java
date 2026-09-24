package com.example.demo.order.controller;

import com.example.demo.order.dto.request.OrderRequest;
import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.service.OrderService;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.payment.service.RefundService;
import com.example.demo.returnrequest.dto.response.ReturnRequestResponse;
import com.example.demo.returnrequest.service.ReturnRequestService;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.service.ShippingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/orders")
public class OrderController {
    private final OrderService orderService;
    private final ShippingService shipmentService;
    private final ReturnRequestService returnRequestService;
    private final RefundService refundService;

    public OrderController(
            OrderService orderService,
            ShippingService shipmentService,
            ReturnRequestService returnRequestService,
            RefundService refundService) {
        this.orderService = orderService;
        this.shipmentService = shipmentService;
        this.returnRequestService = returnRequestService;
        this.refundService = refundService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody OrderRequest orderRequest) {
        Long userId = null;
        OrderResponse orderResponse = orderService.createOrder(userId, orderRequest);
        return ResponseEntity.ok(orderResponse);
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getOrders() {
        Long userId = null;
        List<OrderResponse> orderResponses = orderService.getOrders(userId);
        return ResponseEntity.ok(orderResponses);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long orderId) {
        Long userId = null;
        OrderResponse orderResponse = orderService.getOrderById(userId, orderId);
        return ResponseEntity.ok(orderResponse);
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Long orderId) {
        Long userId = null;
        OrderResponse orderResponse = orderService.cancelOrder(userId, orderId);
        return ResponseEntity.ok(orderResponse);
    }

    @GetMapping("/{orderId}/items")
    public ResponseEntity<List<OrderItemResponse>> getOrderItems(
            @PathVariable Long orderId) {
        Long userId = null;
        List<OrderItemResponse> orderItemResponses = orderService.getOrderItems(userId, orderId);
        return ResponseEntity.ok(orderItemResponses);
    }

    @GetMapping("/{orderId}/shipments")
    public ResponseEntity<List<ShipmentResponse>> getOrderShipments(
            @PathVariable Long orderId) {
        Long userId = null;
        List<ShipmentResponse> shipmentResponses =
                shipmentService.getOrderShipments(userId, orderId);
        return ResponseEntity.ok(shipmentResponses);
    }

    @GetMapping("/{orderId}/return-requests")
    public ResponseEntity<List<ReturnRequestResponse>> getOrderReturnRequests(
            @PathVariable Long orderId) {
        Long userId = null;
        List<ReturnRequestResponse> returnRequestResponses =
                returnRequestService.getOrderReturnRequests(userId, orderId);
        return ResponseEntity.ok(returnRequestResponses);
    }

    @GetMapping("/{orderId}/refunds")
    public ResponseEntity<List<RefundResponse>> getOrderRefunds(
            @PathVariable Long orderId) {
        Long userId = null;
        List<RefundResponse> refundResponses = refundService.getOrderRefunds(userId, orderId);
        return ResponseEntity.ok(refundResponses);
    }

}
