package com.example.demo.cart.converter;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.entity.CartItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CartItemConverter {

    public CartItem toEntity(CartItemRequest cartItemRequest) {
        CartItem cartItem = new CartItem();
        cartItem.setQuantity(cartItemRequest.getQuantity());
        cartItem.setAddedAt(cartItemRequest.getAddedAt());
        return cartItem;
    }

    public CartItemResponse toResponse(CartItem cartItem) {
        CartItemResponse cartItemResponse = new CartItemResponse();
        cartItemResponse.setId(cartItem.getId());
        cartItemResponse.setQuantity(cartItem.getQuantity());
        cartItemResponse.setAddedAt(cartItem.getAddedAt());
        cartItemResponse.setCartId(cartItem.getCart() == null ? null : cartItem.getCart().getId());
        cartItemResponse.setProductVariantId(
            cartItem.getProductVariant() == null ? null : cartItem.getProductVariant().getId()
        );
        return cartItemResponse;
    }

    public List<CartItemResponse> toResponseList(List<CartItem> cartItems) {
        return cartItems.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CartItemRequest cartItemRequest,
            CartItem cartItem
    ) {
        cartItem.setQuantity(cartItemRequest.getQuantity());
        cartItem.setAddedAt(cartItemRequest.getAddedAt());
    }
}
