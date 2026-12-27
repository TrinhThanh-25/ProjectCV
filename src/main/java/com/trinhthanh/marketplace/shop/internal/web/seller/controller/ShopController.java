package com.trinhthanh.marketplace.shop.internal.web.seller.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shop.internal.service.ShopQueryService;
import com.trinhthanh.marketplace.shop.internal.service.ShopService;
import com.trinhthanh.marketplace.shop.internal.web.seller.request.ShopRequest;
import com.trinhthanh.marketplace.shop.internal.web.seller.response.ShopResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's own Shop. It is always resolved from the caller, never from an ID (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/seller/shop")
class ShopController {

    private final ShopService shops;
    private final ShopQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    ShopController(ShopService shops, ShopQueryService queries, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.shops = shops;
        this.queries = queries;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "201", description = "The created Shop")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "409", description = "SHOP_ALREADY_EXISTS or SHOP_NAME_TAKEN", content = @Content)
    @ApiResponse(responseCode = "422", description = "MEDIA_IMAGE_NOT_USABLE", content = @Content)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ShopResponse create(@Valid @RequestBody ShopRequest request, @Nullable IdempotentRequest key) {
        return ShopResponse.from(shops.create(currentUser.id(), request.details(), key), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The caller's Shop")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @GetMapping
    ShopResponse get() {
        return ShopResponse.from(queries.ownedBy(currentUser.id()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The updated Shop")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "SHOP_NAME_TAKEN", content = @Content)
    @ApiResponse(responseCode = "422", description = "MEDIA_IMAGE_NOT_USABLE", content = @Content)
    @Idempotent
    @PutMapping
    ShopResponse replace(@Valid @RequestBody ShopRequest request) {
        return ShopResponse.from(shops.replace(currentUser.id(), request.details()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Shop, now INACTIVE")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @Idempotent
    @PostMapping("/deactivate")
    ShopResponse deactivate() {
        return ShopResponse.from(shops.setActive(currentUser.id(), false), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Shop, now ACTIVE")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "ACCESS_DENIED: the caller is not a Seller", content = @Content)
    @ApiResponse(responseCode = "404", description = "SHOP_NOT_FOUND", content = @Content)
    @Idempotent
    @PostMapping("/reactivate")
    ShopResponse reactivate() {
        return ShopResponse.from(shops.setActive(currentUser.id(), true), imageUrls);
    }
}
