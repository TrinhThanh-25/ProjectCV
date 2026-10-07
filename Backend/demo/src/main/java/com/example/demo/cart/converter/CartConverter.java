package com.example.demo.cart.converter;

import java.util.List;
import org.springframework.stereotype.Component;

import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.entity.Cart;

@Component
public class CartConverter {

    public CartResponse toResponse(Cart cart) {
        CartResponse cartResponse = new CartResponse();
        cartResponse.setId(cart.getId());
        if (cart.getPlatformVoucher() != null) {
            cartResponse.setPlatformVoucherId(cart.getPlatformVoucher().getId());
        }
        return cartResponse;
    }

    public List<CartResponse> toResponseList(List<Cart> carts) {
        return carts.stream().map(this::toResponse).toList();
    }

}
