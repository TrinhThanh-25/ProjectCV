package com.example.demo.cart.controller;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.service.CartService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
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
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        Long userId = null;
        CartResponse cart = cartService.getCart(userId);
        return ResponseEntity.ok(cart);
    }

    @GetMapping("/items")
    public ResponseEntity<List<CartItemResponse>> getCartItems() {
        Long userId = null;
        List<CartItemResponse> cartItems = cartService.getCartItems(userId);
        return ResponseEntity.ok(cartItems);
    }

    @PostMapping("/items")
    public ResponseEntity<CartItemResponse> addCartItem(
            @Valid @RequestBody CartItemRequest cartItemRequest) {
        Long userId = null;
        CartItemResponse cartItem = cartService.addCartItem(userId, cartItemRequest);
        return ResponseEntity.ok(cartItem);
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartItemResponse> updateCartItem(
            @PathVariable Long itemId,
            @Valid @RequestBody CartItemRequest cartItemRequest) {
        Long userId = null;
        CartItemResponse updatedCartItem =
                cartService.updateCartItem(userId, itemId, cartItemRequest);
        return ResponseEntity.ok(updatedCartItem);
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<Void> deleteCartItem(
            @PathVariable Long itemId) {
        Long userId = null;
        cartService.deleteCartItem(userId, itemId);
        return ResponseEntity.noContent().build();
    }

}
