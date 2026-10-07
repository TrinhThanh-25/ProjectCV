package com.example.demo.engagement.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.catalog.dto.response.ProductResponse;
import com.example.demo.engagement.service.WishlistService;

@RestController
@RequestMapping("/api/me/wishlist")
@PreAuthorize("hasAuthority('WISHLIST_MANAGE')")
public class WishlistController {
    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getWishlist(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        List<ProductResponse> responses = wishlistService.getWishlist(userId);
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/products/{productId}")
    public ResponseEntity<ProductResponse> addProduct(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        ProductResponse response = wishlistService.addProduct(userId, productId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/products/{productId}")
    public ResponseEntity<Void> removeProduct(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long productId) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        wishlistService.removeProduct(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
