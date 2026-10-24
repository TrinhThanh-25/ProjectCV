package com.example.demo.cart.validator;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CartValidator {

    public CartValidator() {}

    public void validateCartForCheckout(List<CartItem> selectedItems) {
        if (selectedItems == null || selectedItems.isEmpty()) {
            throw new NoSelectedCartItemsException("Cart must contain selected items");
        }
    }
}
