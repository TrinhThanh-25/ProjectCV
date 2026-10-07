package com.example.demo.cart.controller;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartItemSelectionRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartSelectionRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.service.CartService;
import jakarta.validation.Valid;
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

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.getCart(getUserId(jwt)));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addCartItem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(cartService.addCartItem(getUserId(jwt), request));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateCartItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long itemId,
            @Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(cartService.updateCartItem(getUserId(jwt), itemId, request));
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> deleteCartItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long itemId) {
        return ResponseEntity.ok(cartService.deleteCartItem(getUserId(jwt), itemId));
    }

    @PutMapping("/items/{itemId}/selection")
    public ResponseEntity<CartResponse> updateItemSelection(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long itemId,
            @Valid @RequestBody CartItemSelectionRequest request) {
        return ResponseEntity.ok(
                cartService.updateItemSelection(getUserId(jwt), itemId, request)
        );
    }

    @PutMapping("/selection")
    public ResponseEntity<CartResponse> updateAllSelections(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartSelectionRequest request) {
        return ResponseEntity.ok(cartService.updateAllSelections(getUserId(jwt), request));
    }

    @PutMapping("/platform-voucher")
    public ResponseEntity<CartResponse> applyPlatformVoucher(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartPlatformVoucherRequest request) {
        return ResponseEntity.ok(cartService.applyPlatformVoucher(getUserId(jwt), request));
    }

    @DeleteMapping("/platform-voucher")
    public ResponseEntity<CartResponse> removePlatformVoucher(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.removePlatformVoucher(getUserId(jwt)));
    }

    @PutMapping("/shops/{shopId}/voucher")
    public ResponseEntity<CartResponse> applyShopVoucher(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long shopId,
            @Valid @RequestBody CartShopVoucherRequest request) {
        return ResponseEntity.ok(
                cartService.applyShopVoucher(getUserId(jwt), shopId, request)
        );
    }

    @DeleteMapping("/shops/{shopId}/voucher")
    public ResponseEntity<CartResponse> removeShopVoucher(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long shopId) {
        return ResponseEntity.ok(cartService.removeShopVoucher(getUserId(jwt), shopId));
    }

    // TODO: Implement checkout endpoint
    @PostMapping("/checkout")
    public ResponseEntity<CartResponse> checkout(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(cartService.checkout(getUserId(jwt)));
    }

    private Long getUserId(Jwt jwt) {
        return Long.valueOf(jwt.getClaim("userId").toString());
    }
}
