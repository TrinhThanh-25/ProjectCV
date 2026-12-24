package com.trinhthanh.marketplace.order.internal.web.admin.controller;

import com.trinhthanh.marketplace.order.internal.service.AdminOrderQueryService;
import com.trinhthanh.marketplace.order.internal.web.admin.request.AdminOrderListParams;
import com.trinhthanh.marketplace.order.internal.web.admin.response.AdminOrderDetailResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderSummaryResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What an Admin reads about Orders. Every route under {@code /api/v1/admin} needs {@code ADMIN} (SecurityConfiguration). */
@RestController
@RequestMapping("/api/v1/admin/orders")
class AdminOrderController {

    private final AdminOrderQueryService queries;
    private final ImageUrls imageUrls;

    AdminOrderController(AdminOrderQueryService queries, ImageUrls imageUrls) {
        this.queries = queries;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of Orders of any status, newest first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: an unknown status, a malformed ID or a page or size out of range",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @GetMapping
    OffsetPage<OrderSummaryResponse> list(
            @Valid @ParameterObject AdminOrderListParams params, @ParameterObject OffsetPageRequest page) {
        return queries.list(params.status(), params.shopId(), params.buyerId(), page)
                .map(view -> OrderSummaryResponse.from(view, imageUrls));
    }

    @ApiResponse(responseCode = "200", description = "The Order with its Buyer's User ID")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "FORBIDDEN: not an Admin", content = @Content)
    @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND", content = @Content)
    @GetMapping("/{id}")
    AdminOrderDetailResponse detail(@PathVariable UUID id) {
        return AdminOrderDetailResponse.from(queries.detail(id), imageUrls);
    }
}
