package com.example.demo.cart.service.impl;

import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.cart.repository.CartShopVoucherRepository;
import com.example.demo.cart.service.CartShopVoucherService;
import com.example.demo.promotion.entity.ShopVoucher;
import java.util.ArrayList;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartShopVoucherServiceImpl implements CartShopVoucherService {

    private final CartShopVoucherRepository repository;

    @Override
    @Transactional
    public void removeExistingShopVoucherForShop(Cart cart, Long shopId) {
        if (cart.getShopVouchers() != null) {
            cart.getShopVouchers().removeIf(selection ->
                Objects.equals(selection.getShopVoucher().getShop().getId(), shopId)
            );
            repository.flush();
        }
    }

    @Override
    @Transactional
    public void applyShopVoucherToCart(Cart cart, ShopVoucher shopVoucher) {
        CartShopVoucher cartShopVoucher = new CartShopVoucher();
        cartShopVoucher.setCart(cart);
        cartShopVoucher.setShopVoucher(shopVoucher);
        repository.save(cartShopVoucher);
        if (cart.getShopVouchers() == null) {
            cart.setShopVouchers(new ArrayList<>());
        }
        cart.getShopVouchers().add(cartShopVoucher);
    }
}
