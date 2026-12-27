package com.trinhthanh.marketplace.order.internal.web.seller.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.order.internal.service.SellerOrderQueryService;
import com.trinhthanh.marketplace.order.internal.service.SellerOrderTransitionService;
import com.trinhthanh.marketplace.order.internal.web.buyer.request.OrderListParams;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderCountResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderDetailResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderSummaryResponse;
import com.trinhthanh.marketplace.order.internal.web.seller.request.SellerCancelRequest;
import com.trinhthanh.marketplace.order.internal.web.seller.request.ShipRequest;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's Shop's Orders. Every route under {@code /api/v1/seller} needs {@code SELLER} (SecurityConfiguration);
 * the Shop is the caller's own, and the Orders carry the recipient copy but never the Buyer's User ID or email.
 */
@RestController
@RequestMapping("/api/v1/seller/orders")
class SellerOrderController {

    private final SellerOrderQueryService queries;
    private final SellerOrderTransitionService transitions;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    SellerOrderController(
            SellerOrderQueryService queries,
            SellerOrderTransitionService transitions,
            CurrentUserApi currentUser,
            ImageUrls imageUrls) {
        this.queries = queries;
        this.transitions = transitions;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of the Shop's paid Orders, newest first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: an unknown status or a page or size out of range",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @GetMapping
    OffsetPage<OrderSummaryResponse> list(
            @Valid @ParameterObject OrderListParams params, @ParameterObject OffsetPageRequest page) {
        return queries.list(currentUser.id(), params.status(), page)
                .map(view -> OrderSummaryResponse.from(view, imageUrls));
    }

    @ApiResponse(
            responseCode = "200",
            description = "A count for every status but AWAITING_PAYMENT and EXPIRED, zero included")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @GetMapping("/counts")
    List<OrderCountResponse> counts() {
        return queries.counts(currentUser.id()).stream()
                .map(OrderCountResponse::from)
                .toList();
    }

    @ApiResponse(responseCode = "200", description = "The Order with its items, recipient copy, steps and Shipping")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "SHOP_NOT_FOUND, or ORDER_NOT_FOUND: unknown, another Shop's or not yet paid",
            content = @Content)
    @GetMapping("/{id}")
    OrderDetailResponse detail(@PathVariable UUID id) {
        return OrderDetailResponse.from(queries.detail(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "204", description = "The Order is CONFIRMED (also when it already was)")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "SHOP_NOT_FOUND, or ORDER_NOT_FOUND: unknown, another Shop's or not yet paid",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "ORDER_INVALID_TRANSITION: the Order is not awaiting confirmation",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@PathVariable UUID id) {
        transitions.confirm(currentUser.id(), id);
    }

    @ApiResponse(responseCode = "204", description = "The Order is SHIPPED (also when it already was)")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: a value over 100 characters",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "SHOP_NOT_FOUND, or ORDER_NOT_FOUND: unknown, another Shop's or not yet paid",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "ORDER_INVALID_TRANSITION: the Order is not confirmed",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/ship")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void ship(@PathVariable UUID id, @Valid @RequestBody(required = false) @Nullable ShipRequest request) {
        ShipRequest details = request == null ? new ShipRequest(null, null) : request;
        transitions.ship(currentUser.id(), id, details.carrierName(), details.trackingNumber());
    }

    @ApiResponse(responseCode = "204", description = "The Order is CANCELLED (also when it already was)")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: no reason, an unknown one or a note over 500 characters",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not a Seller", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "SHOP_NOT_FOUND, or ORDER_NOT_FOUND: unknown, another Shop's or not yet paid",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "ORDER_INVALID_TRANSITION: the Order is already shipped or completed",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, @Valid @RequestBody SellerCancelRequest request) {
        transitions.cancel(currentUser.id(), id, request.reason().reason(), request.note());
    }
}
