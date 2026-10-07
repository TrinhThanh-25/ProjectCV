package com.example.demo.cart.service;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartItemSelectionRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartSelectionRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.user.entity.User;

public interface CartService {
    CartResponse getCart(Long userId);

    CartResponse addCartItem(Long userId, CartItemRequest cartItemRequest);

    CartResponse updateCartItem(Long userId, Long itemId, CartItemRequest cartItemRequest);

    CartResponse deleteCartItem(Long userId, Long itemId);

    CartResponse updateItemSelection(
            Long userId,
            Long itemId,
            CartItemSelectionRequest selectionRequest);

    CartResponse updateAllSelections(Long userId, CartSelectionRequest selectionRequest);

    CartResponse applyPlatformVoucher(Long userId, CartPlatformVoucherRequest voucherRequest);

    CartResponse removePlatformVoucher(Long userId);

    CartResponse applyShopVoucher(
            Long userId,
            Long shopId,
            CartShopVoucherRequest voucherRequest);

    CartResponse removeShopVoucher(Long userId, Long shopId);
    void createCartForUser(User user);

    CartResponse checkout(Long userId); //TODO

}
