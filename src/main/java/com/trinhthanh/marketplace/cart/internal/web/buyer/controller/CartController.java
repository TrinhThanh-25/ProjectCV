package com.trinhthanh.marketplace.cart.internal.web.buyer.controller;

import com.trinhthanh.marketplace.cart.internal.service.CartQueryService;
import com.trinhthanh.marketplace.cart.internal.service.CartService;
import com.trinhthanh.marketplace.cart.internal.service.CartVoucherService;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.AddCartItemRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.ApplyVoucherRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.ChangeVariantRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.SetQuantityRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.request.SetSelectionRequest;
import com.trinhthanh.marketplace.cart.internal.web.buyer.response.CartResponse;
import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Cart. Only the caller's own items are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/cart")
class CartController {

    private final CartService cart;
    private final CartVoucherService vouchers;
    private final CartQueryService queries;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    CartController(
            CartService cart,
            CartVoucherService vouchers,
            CartQueryService queries,
            CurrentUserApi currentUser,
            ImageUrls imageUrls) {
        this.cart = cart;
        this.vouchers = vouchers;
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
                    "CART_VARIANT_UNAVAILABLE, CART_VARIANT_OUT_OF_STOCK, CART_OWN_PRODUCT, CART_QUANTITY_EXCEEDS_STOCK or CART_FULL",
            content = @Content)
    @Idempotent
    @PostMapping("/items")
    CartResponse add(@Valid @RequestBody AddCartItemRequest request) {
        return CartResponse.from(cart.add(currentUser.id(), request.variantId(), request.quantity()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Cart after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "CART_ITEM_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "422", description = "CART_QUANTITY_EXCEEDS_STOCK", content = @Content)
    @Idempotent
    @PutMapping("/items/{itemId}/quantity")
    CartResponse setQuantity(@PathVariable UUID itemId, @Valid @RequestBody SetQuantityRequest request) {
        return CartResponse.from(cart.setQuantity(currentUser.id(), itemId, request.quantity()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Cart after the switch; the same Variant changes nothing")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "CART_ITEM_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "CART_VARIANT_OF_OTHER_PRODUCT, CART_VARIANT_UNAVAILABLE or CART_VARIANT_OUT_OF_STOCK",
            content = @Content)
    @Idempotent
    @PutMapping("/items/{itemId}/variant")
    CartResponse changeVariant(@PathVariable UUID itemId, @Valid @RequestBody ChangeVariantRequest request) {
        return CartResponse.from(cart.changeVariant(currentUser.id(), itemId, request.variantId()), imageUrls);
    }

    @ApiResponse(responseCode = "204", description = "The item is removed")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "CART_ITEM_NOT_FOUND", content = @Content)
    @Idempotent
    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID itemId) {
        cart.remove(currentUser.id(), itemId);
    }

    @ApiResponse(responseCode = "200", description = "The Cart after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "CART_ITEM_NOT_FOUND", content = @Content)
    @Idempotent
    @PutMapping("/items/{itemId}/selection")
    CartResponse select(@PathVariable UUID itemId, @Valid @RequestBody SetSelectionRequest request) {
        return CartResponse.from(cart.select(currentUser.id(), itemId, request.selected()), imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "The Cart after the change; an empty Cart is fine")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @Idempotent
    @PutMapping("/selection")
    CartResponse selectAll(@Valid @RequestBody SetSelectionRequest request) {
        return CartResponse.from(cart.selectAll(currentUser.id(), request.selected()), imageUrls);
    }

    @ApiResponse(
            responseCode = "200",
            description = "The Cart with the Platform voucher applied; it replaces any earlier one")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description =
                    "PROMOTION_VOUCHER_NOT_IN_WALLET, PROMOTION_VOUCHER_NOT_ACTIVE, PROMOTION_MIN_SPEND_NOT_MET or PROMOTION_USAGE_EXHAUSTED",
            content = @Content)
    @PutMapping("/platform-voucher")
    CartResponse applyPlatformVoucher(@Valid @RequestBody ApplyVoucherRequest request) {
        return CartResponse.from(vouchers.applyPlatform(currentUser.id(), request.voucherId()), imageUrls);
    }

    @ApiResponse(
            responseCode = "200",
            description = "The Cart without a Platform voucher; the same when none was applied")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @DeleteMapping("/platform-voucher")
    CartResponse removePlatformVoucher() {
        return CartResponse.from(vouchers.removePlatform(currentUser.id()), imageUrls);
    }

    @ApiResponse(
            responseCode = "200",
            description = "The Cart with the Shop voucher applied; it replaces any earlier one")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description =
                    "CART_SHOP_NOT_IN_CART, PROMOTION_VOUCHER_NOT_ACTIVE, PROMOTION_MIN_SPEND_NOT_MET or PROMOTION_USAGE_EXHAUSTED",
            content = @Content)
    @PutMapping("/shops/{shopId}/voucher")
    CartResponse applyShopVoucher(@PathVariable UUID shopId, @Valid @RequestBody ApplyVoucherRequest request) {
        return CartResponse.from(vouchers.applyShop(currentUser.id(), shopId, request.voucherId()), imageUrls);
    }

    @ApiResponse(
            responseCode = "200",
            description = "The Cart without the Shop's voucher; the same when none was applied")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @DeleteMapping("/shops/{shopId}/voucher")
    CartResponse removeShopVoucher(@PathVariable UUID shopId) {
        return CartResponse.from(vouchers.removeShop(currentUser.id(), shopId), imageUrls);
    }
}
