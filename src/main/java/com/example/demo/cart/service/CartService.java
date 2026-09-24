package com.example.demo.cart.service;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartResponse;
import java.util.List;

public interface CartService {
    CartResponse getCart(Long userId);

    List<CartItemResponse> getCartItems(Long userId);

    CartItemResponse addCartItem(Long userId, CartItemRequest cartItemRequest);

    CartItemResponse updateCartItem(Long userId, Long itemId, CartItemRequest cartItemRequest);

    void deleteCartItem(Long userId, Long itemId);
}
