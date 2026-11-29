package com.example.demo.cart.controller;

import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.cart.application.CartCommandApplicationService;
import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.service.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/cart")
@PreAuthorize("hasAuthority('CART_MANAGE')")
public class CartController {

    private final CartService cartService;

    private final CartCommandApplicationService cartCommands;

    public CartController(CartService cartService, CartCommandApplicationService cartCommands) {
        this.cartService = cartService;
        this.cartCommands = cartCommands;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.getCart(JwtUtils.getUserId(jwt)));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addCartItem(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CartItemRequest request
    ) {
        return ResponseEntity.ok(cartService.addCartItem(JwtUtils.getUserId(jwt), request));
    }

    @PutMapping("/items/{itemId}/quantity")
    public ResponseEntity<CartResponse> updateQuantity(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable @Positive Long itemId,
        @Valid @RequestBody UpdateCartItemQuantityRequest request
    ) {
        return ResponseEntity.ok(cartService.updateCartItemQuantity(JwtUtils.getUserId(jwt), itemId, request));
    }

    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
        required = true, description = "Reuse the same key for the same logical command; success-only replay",
        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(responseCode = "200", description = "Original committed success",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ChangeCartItemVariantResponse.class)))
    @PostMapping("/items/{itemId}/change-variant")
    public ResponseEntity<byte[]> changeVariant(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable @Positive Long itemId,
        @Valid @RequestBody ChangeCartItemVariantRequest request,
        @RequestHeader HttpHeaders headers
    ) {
        return cartCommands.changeVariant(JwtUtils.getUserId(jwt), itemId, request, headers);
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<Void> deleteCartItem(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long itemId
    ) {
        cartService.deleteCartItem(JwtUtils.getUserId(jwt), itemId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/items/{itemId}/selection")
    public ResponseEntity<CartResponse> updateItemSelection(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long itemId,
        @Valid @RequestBody SelectionRequest request
    ) {
        return ResponseEntity.ok(
            cartService.updateItemSelection(JwtUtils.getUserId(jwt), itemId, request)
        );
    }

    @PutMapping("/selection")
    public ResponseEntity<CartResponse> updateAllSelections(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody SelectionRequest request
    ) {
        return ResponseEntity.ok(cartService.updateAllSelections(JwtUtils.getUserId(jwt), request));
    }

    @PutMapping("/platform-voucher")
    public ResponseEntity<CartResponse> applyPlatformVoucher(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CartPlatformVoucherRequest request
    ) {
        return ResponseEntity.ok(
            cartService.applyPlatformVoucher(JwtUtils.getUserId(jwt), request)
        );
    }

    @DeleteMapping("/platform-voucher")
    public ResponseEntity<CartResponse> removePlatformVoucher(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.removePlatformVoucher(JwtUtils.getUserId(jwt)));
    }

    @PutMapping("/shops/{shopId}/voucher")
    public ResponseEntity<CartResponse> applyShopVoucher(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId,
        @Valid @RequestBody CartShopVoucherRequest request
    ) {
        return ResponseEntity.ok(
            cartService.applyShopVoucher(JwtUtils.getUserId(jwt), shopId, request)
        );
    }

    @DeleteMapping("/shops/{shopId}/voucher")
    public ResponseEntity<CartResponse> removeShopVoucher(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long shopId
    ) {
        return ResponseEntity.ok(cartService.removeShopVoucher(JwtUtils.getUserId(jwt), shopId));
    }

    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
        required = true, description = "Reuse the same key for the same logical command; success-only replay",
        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(responseCode = "200", description = "Original committed success",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = CartResponse.class)))
    @PostMapping("/checkout")
    public ResponseEntity<byte[]> checkout(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CheckoutRequest request,
        @RequestHeader HttpHeaders headers
    ) {
        return cartCommands.checkout(JwtUtils.getUserId(jwt), request, headers);
    }
}
