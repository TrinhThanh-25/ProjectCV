package com.example.demo.cart.dto.response;

public record ChangeCartItemVariantResponse(Long sourceItemId, Long resultingItemId,
    boolean merged, CartResponse cart) {}
