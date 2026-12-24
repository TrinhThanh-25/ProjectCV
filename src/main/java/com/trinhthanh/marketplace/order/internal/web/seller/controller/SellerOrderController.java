package com.trinhthanh.marketplace.order.internal.web.seller.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.order.internal.service.SellerOrderQueryService;
import com.trinhthanh.marketplace.order.internal.web.buyer.request.OrderListParams;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderCountResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderDetailResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderSummaryResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's Shop's Orders. Every route under {@code /api/v1/seller} needs {@code SELLER} (SecurityConfiguration);
 * the Shop is the caller's own, and the Orders carry the recipient copy but never the Buyer's User ID or email.
 */
@RestController
@RequestMapping("/api/v1/seller/orders")
class SellerOrderController {

    private final SellerOrderQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    SellerOrderController(SellerOrderQueryService queries, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.queries = queries;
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
}
