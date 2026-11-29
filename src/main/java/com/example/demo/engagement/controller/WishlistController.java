package com.example.demo.engagement.controller;

import com.example.demo.auth.util.JwtUtils;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.service.WishlistService;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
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

    private static final Map<String, String> SORT_FIELDS =
            Map.of(
                    "id",
                    "product.id",
                    "addedAt",
                    "addedAt",
                    "productName",
                    "product.productName",
                    "price",
                    "price",
                    "rating",
                    "rating",
                    "soldCount",
                    "soldCount",
                    "reviewCount",
                    "reviewCount",
                    "firstPublishedAt",
                    "firstPublishedAt");

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<
                    PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse>>
            getWishlist(
                    @AuthenticationPrincipal Jwt jwt,
                    @jakarta.validation.Valid
                            @org.springframework.web.bind.annotation.ModelAttribute
                            com.example.demo.catalog.dto.request.ProductFilter filter,
                    @PageableDefault(size = 20, sort = "addedAt", direction = Sort.Direction.DESC)
                            Pageable pageable,
                    @RequestParam MultiValueMap<String, String> parameters) {
        Long userId = JwtUtils.getUserId(jwt);
        com.example.demo.common.validation.FilterParameters.validate(
                parameters,
                com.example.demo.common.validation.FilterParameters.allowed(
                        "minPrice", "maxPrice", "minRating", "inStock"),
                java.util.Set.of("sort"));
        filter.validate();
        PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse> responses = wishlistService.getWishlist(
            userId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters), filter
        );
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
