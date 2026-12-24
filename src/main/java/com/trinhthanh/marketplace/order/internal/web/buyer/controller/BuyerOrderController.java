package com.trinhthanh.marketplace.order.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.order.internal.service.BuyerCancelReason;
import com.trinhthanh.marketplace.order.internal.service.BuyerOrderQueryService;
import com.trinhthanh.marketplace.order.internal.service.BuyerOrderTransitionService;
import com.trinhthanh.marketplace.order.internal.service.OrderCursor;
import com.trinhthanh.marketplace.order.internal.web.buyer.request.BuyerCancelRequest;
import com.trinhthanh.marketplace.order.internal.web.buyer.request.OrderListParams;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderCountResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderDetailResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderSummaryResponse;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.util.ReflectionUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Orders. Only the caller's own Orders are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/orders")
class BuyerOrderController {

    /** The handler method, which {@link MethodArgumentNotValidException} wants to name. */
    private static final Method LIST = Objects.requireNonNull(ReflectionUtils.findMethod(
            BuyerOrderController.class, "list", OrderListParams.class, KeysetPageRequest.class));

    private final BuyerOrderQueryService queries;
    private final BuyerOrderTransitionService transitions;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    BuyerOrderController(
            BuyerOrderQueryService queries,
            BuyerOrderTransitionService transitions,
            CurrentUserApi currentUser,
            ImageUrls imageUrls) {
        this.queries = queries;
        this.transitions = transitions;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "One page of the caller's Orders, newest first")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: an unknown status, a size out of range or a bad cursor",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    KeysetPage<OrderSummaryResponse> list(
            @Valid @ParameterObject OrderListParams params, @ParameterObject KeysetPageRequest page)
            throws MethodArgumentNotValidException {
        String cursor = page.cursor();
        if (cursor != null) {
            try {
                OrderCursor.decode(cursor);
            } catch (IllegalArgumentException e) {
                BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "page");
                result.addError(new FieldError("page", "cursor", "is not a cursor"));
                throw new MethodArgumentNotValidException(new MethodParameter(LIST, 1), result);
            }
        }
        return queries.list(currentUser.id(), params.status(), page)
                .map(view -> OrderSummaryResponse.from(view, imageUrls));
    }

    @ApiResponse(
            responseCode = "200",
            description = "A count for every status but EXPIRED, zero included, in the lifecycle's order")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping("/counts")
    List<OrderCountResponse> counts() {
        return queries.counts(currentUser.id()).stream()
                .map(OrderCountResponse::from)
                .toList();
    }

    @ApiResponse(responseCode = "200", description = "The Order with its items, steps, Payment line and Shipping")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND: unknown, or another Buyer's", content = @Content)
    @GetMapping("/{id}")
    OrderDetailResponse detail(@PathVariable UUID id) {
        return OrderDetailResponse.from(queries.detail(currentUser.id(), id), imageUrls);
    }

    @ApiResponse(responseCode = "204", description = "The Order is CANCELLED (also when it already was)")
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED: an unknown reason or a note over 500 characters",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "ORDER_NOT_FOUND: unknown, another Buyer's or not yet paid",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "ORDER_INVALID_TRANSITION: the Seller has already confirmed the Order",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) @Nullable BuyerCancelRequest request) {
        BuyerCancelRequest details = request == null ? new BuyerCancelRequest(null, null) : request;
        BuyerCancelReason reason = details.reason();
        transitions.cancel(currentUser.id(), id, reason == null ? null : reason.reason(), details.note());
    }

    @ApiResponse(responseCode = "204", description = "The Order is COMPLETED (also when it already was)")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "ORDER_NOT_FOUND: unknown, another Buyer's or not yet paid",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "ORDER_INVALID_TRANSITION: the Order is not shipped",
            content = @Content)
    @Idempotent
    @PostMapping("/{id}/confirm-receipt")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmReceipt(@PathVariable UUID id) {
        transitions.confirmReceipt(currentUser.id(), id);
    }
}
