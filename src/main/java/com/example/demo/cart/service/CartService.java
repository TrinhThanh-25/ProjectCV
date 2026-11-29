package com.example.demo.cart.service;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.user.entity.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public interface CartService {
    CartResponse getCart(Long userId);

    CartResponse addCartItem(Long userId, @NotNull @Valid CartItemRequest cartItemRequest);

    CartResponse updateCartItemQuantity(Long userId, Long itemId, UpdateCartItemQuantityRequest request);

    ChangeCartItemVariantResponse changeCartItemVariant(Long userId, Long itemId, ChangeCartItemVariantRequest request);

    void deleteCartItem(Long userId, Long itemId);

    CartResponse updateItemSelection(Long userId, Long itemId, SelectionRequest selectionRequest);

    CartResponse updateAllSelections(Long userId, SelectionRequest selectionRequest);

    CartResponse applyPlatformVoucher(Long userId, CartPlatformVoucherRequest voucherRequest);

    CartResponse removePlatformVoucher(Long userId);

    CartResponse applyShopVoucher(Long userId, Long shopId, CartShopVoucherRequest voucherRequest);

    CartResponse removeShopVoucher(Long userId, Long shopId);
    
    void createCartForUser(User user);

    CartResponse checkout(Long userId, CheckoutRequest checkoutRequest);
}
