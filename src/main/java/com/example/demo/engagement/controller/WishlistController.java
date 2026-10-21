package com.example.demo.engagement.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.engagement.service.WishlistService;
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

@RestController
@RequestMapping("/api/me/wishlist")
@PreAuthorize("hasAuthority('WISHLIST_MANAGE')")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<List<ProductCardResponse>> getWishlist(@AuthenticationPrincipal Jwt jwt) {
        Long userId = JwtUtils.getUserId(jwt);
        List<ProductCardResponse> responses = wishlistService.getWishlist(userId);
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/products/{productId}")
    public ResponseEntity<ProductCardResponse> addProduct(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long productId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        ProductCardResponse response = wishlistService.addProduct(userId, productId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/products/{productId}")
    public ResponseEntity<Void> removeProduct(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long productId
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        wishlistService.removeProduct(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
