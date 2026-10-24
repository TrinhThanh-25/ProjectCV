package com.example.demo.cart.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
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
        return ResponseEntity.ok(cartService.getCart(JwtUtils.getUserId(jwt)));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addCartItem(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CartItemRequest request
    ) {
        return ResponseEntity.ok(cartService.addCartItem(JwtUtils.getUserId(jwt), request));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateCartItem(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long itemId,
        @Valid @RequestBody CartItemRequest request
    ) {
        return ResponseEntity.ok(
            cartService.updateCartItem(JwtUtils.getUserId(jwt), itemId, request)
        );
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

    @PostMapping("/checkout")
    public ResponseEntity<CartResponse> checkout(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CheckoutRequest request
    ) {
        return ResponseEntity.ok(cartService.checkout(JwtUtils.getUserId(jwt), request));
    }
}
