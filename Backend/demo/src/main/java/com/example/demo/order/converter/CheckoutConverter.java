package com.example.demo.order.converter;

import com.example.demo.order.dto.request.CheckoutRequest;
import com.example.demo.order.dto.response.CheckoutResponse;
import com.example.demo.order.entity.Checkout;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CheckoutConverter {

    public Checkout toEntity(CheckoutRequest checkoutRequest) {
        Checkout checkout = new Checkout();
        checkout.setPlacedAt(checkoutRequest.getPlacedAt());
        checkout.setCurrency(checkoutRequest.getCurrency());
        checkout.setPayableTotal(checkoutRequest.getPayableTotal());
        checkout.setCheckoutStatus(checkoutRequest.getCheckoutStatus());
        return checkout;
    }

    public CheckoutResponse toResponse(Checkout checkout) {
        CheckoutResponse checkoutResponse = new CheckoutResponse();
        checkoutResponse.setId(checkout.getId());
        checkoutResponse.setPlacedAt(checkout.getPlacedAt());
        checkoutResponse.setCurrency(checkout.getCurrency());
        checkoutResponse.setPayableTotal(checkout.getPayableTotal());
        checkoutResponse.setCheckoutStatus(checkout.getCheckoutStatus());
        checkoutResponse.setUserId(checkout.getUser() == null ? null : checkout.getUser().getId());
        return checkoutResponse;
    }

    public List<CheckoutResponse> toResponseList(List<Checkout> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CheckoutRequest checkoutRequest,
            Checkout checkout
    ) {
        checkout.setPlacedAt(checkoutRequest.getPlacedAt());
        checkout.setCurrency(checkoutRequest.getCurrency());
        checkout.setPayableTotal(checkoutRequest.getPayableTotal());
        checkout.setCheckoutStatus(checkoutRequest.getCheckoutStatus());
    }
}
