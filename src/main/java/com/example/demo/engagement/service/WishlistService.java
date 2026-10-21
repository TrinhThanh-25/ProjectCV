package com.example.demo.engagement.service;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import java.util.List;

public interface WishlistService {
    List<ProductCardResponse> getWishlist(Long userId);

    ProductCardResponse addProduct(Long userId, Long productId);

    void removeProduct(Long userId, Long productId);
}
