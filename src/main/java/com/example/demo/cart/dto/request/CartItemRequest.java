package com.example.demo.cart.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartItemRequest {

    @NotNull
    @Positive
    private Integer quantity;

    @NotNull
    @Positive
    private Long productVariantId;
}
