package com.example.demo.cart.converter;

import com.example.demo.cart.dto.request.CartRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.entity.Cart;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CartConverter {

    public Cart toEntity(CartRequest cartRequest) {
        Cart cart = new Cart();
        cart.setUpdatedAt(cartRequest.getUpdatedAt());
        return cart;
    }

    public CartResponse toResponse(Cart cart) {
        CartResponse cartResponse = new CartResponse();
        cartResponse.setId(cart.getId());
        cartResponse.setUpdatedAt(cart.getUpdatedAt());
        cartResponse.setUserId(cart.getUser() == null ? null : cart.getUser().getId());
        return cartResponse;
    }

    public List<CartResponse> toResponseList(List<Cart> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CartRequest cartRequest,
            Cart cart
    ) {
        cart.setUpdatedAt(cartRequest.getUpdatedAt());
    }
}
