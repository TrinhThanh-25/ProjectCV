package com.example.demo.engagement.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.common.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface WishlistService {
    PageResponse<ProductCardResponse> getWishlist(Long userId, Pageable pageable);

    PageResponse<com.example.demo.engagement.dto.response.WishlistProductResponse> getWishlist(Long userId, Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter);

    ProductCardResponse addProduct(Long userId, Long productId);

    void removeProduct(Long userId, Long productId);
}
