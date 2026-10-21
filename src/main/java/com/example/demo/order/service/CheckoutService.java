package com.example.demo.order.service;

import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.order.entity.Checkout;
import com.example.demo.user.entity.Address;

public interface CheckoutService {
    Checkout createCheckout(Cart cart, CheckoutRequest checkoutRequest, Address deliveryAddress);
}
