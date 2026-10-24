package com.example.demo.order.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.service.OrderService;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/orders")
@PreAuthorize("hasAuthority('ORDER_MANAGE')")
public class OrderController {

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "id", "placedAt", "placedAt", "payableTotal", "payableTotal", "orderNumber", "orderNumber"
    );

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<OrderSummaryResponse>> getOrdersForUser(
        @AuthenticationPrincipal Jwt jwt,
        @PageableDefault(size = 20, sort = "placedAt", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        PageResponse<OrderSummaryResponse> orderResponses = orderService.getOrdersForUser(
            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
        );
        return ResponseEntity.ok(orderResponses);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long orderId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        OrderResponse orderResponse = orderService.getOrder(userId, orderId);
        return ResponseEntity.ok(orderResponse);
    }

    @PostMapping("/{orderId}/pay")
    @PreAuthorize("hasAuthority('ORDER_MANAGE') and hasAuthority('PAYMENT_MANAGE')")
    public ResponseEntity<Void> payForOrder(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long orderId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        orderService.payForOrder(userId, orderId);
        return ResponseEntity.ok().build();
    }
}
