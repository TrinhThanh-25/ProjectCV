package com.example.demo.cart.validator;

import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

public class CartValidatorTest {

    private CartValidator validator;

    @BeforeEach
    void setUp() {
        validator = new CartValidator();
    }

    @ParameterizedTest(name = "selected items={0} → checkout rejected")
    @NullAndEmptySource
    void validateCartForCheckout_shouldRejectCheckout_whenSelectionIsNullOrEmpty(
        List<CartItem> selectedItems
    ) {
        assertThrows(NoSelectedCartItemsException.class, () ->
            validator.validateCartForCheckout(selectedItems)
        );
    }

    @Test
    void validateCartForCheckout_shouldAcceptCart_whenSelectedItemsExist() {
        List<CartItem> selectedItems = List.of(selectedCartItem());

        assertDoesNotThrow(() -> validator.validateCartForCheckout(selectedItems));
    }
}
