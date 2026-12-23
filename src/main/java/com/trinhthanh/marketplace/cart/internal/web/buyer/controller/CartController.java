package com.trinhthanh.marketplace.cart.internal.web.buyer.controller;

import com.trinhthanh.marketplace.cart.internal.service.CartQueryService;
import com.trinhthanh.marketplace.cart.internal.service.CartService;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.AddCartItemRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.response.CartResponse;
import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Cart. Only the caller's own items are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/cart")
class CartController {

    private final CartService cart;
    private final CartQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    CartController(CartService cart, CartQueryService queries, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.cart = cart;
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "The Cart, grouped by Shop, newest first")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    CartResponse get() {
        return CartResponse.from(queries.cart(currentUser.id()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Cart after the add")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description =
                    "CART_VARIANT_UNAVAILABLE, CART_VARIANT_OUT_OF_STOCK, CART_QUANTITY_EXCEEDS_STOCK or CART_FULL",
            content = @Content)
    @Idempotent
    @PostMapping("/items")
    CartResponse add(@Valid @RequestBody AddCartItemRequest request) {
        return CartResponse.from(cart.add(currentUser.id(), request.variantId(), request.quantity()), imageUrls);
    }
}
