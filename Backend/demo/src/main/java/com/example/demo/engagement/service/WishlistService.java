package com.example.demo.engagement.service;

import com.example.demo.engagement.dto.response.WishlistResponse;
import java.util.List;

public interface WishlistService {
    List<WishlistResponse> getWishlist(Long userId);

    WishlistResponse addProduct(Long userId, Long productId);

    void removeProduct(Long userId, Long productId);
}
