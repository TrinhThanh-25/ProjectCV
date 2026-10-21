package com.example.demo.cart.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartShopVoucherRequest {

    @NotNull
    @Positive
    private Long shopVoucherId;
}
