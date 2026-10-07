package com.example.demo.order.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.service.OrderService;

@RestController
@RequestMapping("/api/me/orders")
@PreAuthorize("hasAuthority('ORDER_MANAGE')")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<List<OrderSummaryResponse>> getOrdersForUser(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        List<OrderSummaryResponse> orderResponses = orderService.getOrdersForUser(userId);
        return ResponseEntity.ok(orderResponses);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        OrderResponse orderResponse = orderService.getOrder(userId, orderId);
        return ResponseEntity.ok(orderResponse);
    }

    @GetMapping("/{orderId}/pay")
    public ResponseEntity<Void> payForOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        orderService.payForOrder(userId, orderId);
        return ResponseEntity.ok().build();
    }

}
