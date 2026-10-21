package com.example.demo.cart.service;

import com.example.demo.cart.entity.Cart;
import com.example.demo.promotion.entity.ShopVoucher;

public interface CartShopVoucherService {
    void removeExistingShopVoucherForShop(Cart cart, Long shopId);

    void applyShopVoucherToCart(Cart cart, ShopVoucher shopVoucher);
}
