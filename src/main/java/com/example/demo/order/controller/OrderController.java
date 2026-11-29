package com.example.demo.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.example.demo.order.application.OrderCommandApplicationService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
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

    private static final Map<String, String> SORT_FIELDS =
            Map.of(
                    "id",
                    "id",
                    "placedAt",
                    "placedAt",
                    "payableTotal",
                    "payableTotal",
                    "orderNumber",
                    "orderNumber");

    private final OrderService orderService;

    private final OrderCommandApplicationService orderCommands;

    public OrderController(OrderService orderService, OrderCommandApplicationService orderCommands) {
        this.orderCommands = orderCommands;
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<OrderSummaryResponse>> getOrdersForUser(
            @AuthenticationPrincipal Jwt jwt,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
                    com.example.demo.order.dto.request.OrderFilter filter,
            @PageableDefault(size = 20, sort = "placedAt", direction = Sort.Direction.DESC)
                    Pageable pageable,
            @RequestParam MultiValueMap<String, String> parameters) {
        Long userId = JwtUtils.getUserId(jwt);
        com.example.demo.common.validation.FilterParameters.validate(
                parameters,
                com.example.demo.common.validation.FilterParameters.allowed(
                        "status", "tab", "placedFrom", "placedTo", "shopId", "paymentStatus"),
                java.util.Set.of("sort", "status"));
        filter.validate();
        PageResponse<OrderSummaryResponse> orderResponses = orderService.getOrdersForUser(
            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
        );
        return ResponseEntity.ok(orderResponses);
    }

    @GetMapping("/tab-counts")
    public ResponseEntity<java.util.Map<com.example.demo.order.enums.OrderTab, Long>> tabCounts(
            @AuthenticationPrincipal Jwt jwt,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.ModelAttribute
                    com.example.demo.order.dto.request.OrderFilter filter,
            @RequestParam MultiValueMap<String, String> parameters) {
        com.example.demo.common.validation.FilterParameters.validate(
                parameters,
                java.util.Set.of("placedFrom", "placedTo", "shopId", "paymentStatus"),
                java.util.Set.of());
        return ResponseEntity.ok(orderService.getTabCounts(JwtUtils.getUserId(jwt),filter));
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

    @PostMapping("/{orderId}/confirm-receipt")
    public ResponseEntity<Void> confirmReceipt(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId) {
        orderService.confirmReceipt(JwtUtils.getUserId(jwt), orderId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            parameters =
                    @Parameter(
                            name = "Idempotency-Key",
                            in = ParameterIn.HEADER,
                            required = true,
                            description =
                                    "Reuse the same key for the same logical command; success-only"
                                        + " replay",
                            schema =
                                    @Schema(
                                            type = "string",
                                            minLength = 1,
                                            maxLength = 128,
                                            pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(
            responseCode = "200",
            description = "Original committed empty success",
            content = @Content)
    @PostMapping("/{orderId}/pay")
    @PreAuthorize("hasAuthority('ORDER_MANAGE') and hasAuthority('PAYMENT_MANAGE')")
    public ResponseEntity<byte[]> payForOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId,
            @RequestHeader HttpHeaders headers) {
        return orderCommands.pay(JwtUtils.getUserId(jwt), orderId, headers);
    }
}
