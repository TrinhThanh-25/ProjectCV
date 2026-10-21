package com.example.demo.cart.dto.request;

import com.example.demo.payment.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CheckoutRequest {

    @NotNull
    @Positive
    private Long addressId;

    @NotNull
    private PaymentMethod paymentMethod;
}
