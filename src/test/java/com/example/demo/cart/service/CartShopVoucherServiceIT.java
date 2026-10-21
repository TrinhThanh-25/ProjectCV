package com.example.demo.cart.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.entity.Cart;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.promotion.entity.ShopVoucher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartShopVoucherServiceIT extends ServiceIntegrationSupport {

    @Autowired
    CartShopVoucherService service;

    @Autowired
    CartService cartService;

    @Test
    void removeExistingShopVoucherForShop_shouldDeleteOrphanSelectionOnCommit() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        CartFixtures carts = new CartFixtures(entityManager, transactionManager);
        Long cartId = carts.cart(catalog.ownerId());
        Long voucherId = new VoucherFixtures(entityManager, transactionManager).shopVoucher(
            catalog.shopId(),
            10
        );
        carts.shopVoucher(cartId, voucherId);

        cartService.removeShopVoucher(catalog.ownerId(), catalog.shopId());

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM cart_shop_vouchers WHERE cart_id=?",
                Integer.class,
                cartId
            )
        ).isZero();
    }

    @Test
    void applyShopVoucherToCart_shouldCommitSelectionForExistingCartAndVoucher() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        Long cartId = new CartFixtures(entityManager, transactionManager).cart(catalog.ownerId());
        Long voucherId = new VoucherFixtures(entityManager, transactionManager).shopVoucher(
            catalog.shopId(),
            10
        );

        Cart cart = inTransaction(() -> {
            Cart value = entityManager.find(Cart.class, cartId);
            value.getShopVouchers().size();
            return value;
        });
        ShopVoucher voucher = inTransaction(() -> entityManager.find(ShopVoucher.class, voucherId));
        service.applyShopVoucherToCart(cart, voucher);

        assertThat(
            jdbc.queryForObject(
                "SELECT shop_voucher_id FROM cart_shop_vouchers WHERE cart_id=?",
                Long.class,
                cartId
            )
        ).isEqualTo(voucherId);
    }
}
