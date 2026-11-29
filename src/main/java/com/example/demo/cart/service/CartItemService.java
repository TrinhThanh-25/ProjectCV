package com.example.demo.cart.service;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import java.util.List;

public interface CartItemService {
    CartItem getCartItemEntity(Long userId, Long itemId);

    void addCartItem(Cart cart, ProductVariant variant, CartItemRequest request);

    void deleteCartItem(CartItem cartItem);

    void updateQuantity(CartItem cartItem, Integer quantity);

    CartItem changeVariant(CartItem cartItem, Long targetProductVariantId);

    List<CartItem> getSelectedCartItemEntitiesForShop(Long userId, Long shopId);
}
