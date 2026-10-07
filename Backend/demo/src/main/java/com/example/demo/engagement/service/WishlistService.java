package com.example.demo.engagement.service;

import com.example.demo.catalog.dto.response.ProductResponse;
import java.util.List;

public interface WishlistService {
    List<ProductResponse> getWishlist(Long userId);

    ProductResponse addProduct(Long userId, Long productId);

    void removeProduct(Long userId, Long productId);
}
