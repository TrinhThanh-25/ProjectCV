package com.example.demo.engagement.controller;

import com.example.demo.engagement.dto.response.WishlistResponse;
import com.example.demo.engagement.service.WishlistService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/wishlist")
public class WishlistController {
    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<List<WishlistResponse>> getWishlist() {
        Long userId = null;
        List<WishlistResponse> responses = wishlistService.getWishlist(userId);
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/products/{productId}")
    public ResponseEntity<WishlistResponse> addProduct(
            @PathVariable Long productId) {
        Long userId = null;
        WishlistResponse response = wishlistService.addProduct(userId, productId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/products/{productId}")
    public ResponseEntity<Void> removeProduct(
            @PathVariable Long productId) {
        Long userId = null;
        wishlistService.removeProduct(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
