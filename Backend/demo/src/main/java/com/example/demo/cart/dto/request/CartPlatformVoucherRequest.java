package com.example.demo.cart.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartPlatformVoucherRequest {

    @NotNull
    @Positive
    private Long platformVoucherId;
}
