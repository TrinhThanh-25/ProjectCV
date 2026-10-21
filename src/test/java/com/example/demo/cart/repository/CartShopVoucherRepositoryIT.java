package com.example.demo.cart.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartShopVoucherRepositoryIT extends RepositoryIntegrationSupport {

    @Autowired
    CartShopVoucherRepository repository;

    @Test
    void findByCartIdAndShopVoucherId_shouldMatchBothCartAndVoucher() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        CartFixtures carts = new CartFixtures(entityManager, transactionManager);
        Long cartId = carts.cart(catalog.ownerId());
        VoucherFixtures vouchers = new VoucherFixtures(entityManager, transactionManager);
        Long voucherId = vouchers.shopVoucher(catalog.shopId(), 10);
        Long otherVoucherId = vouchers.shopVoucher(catalog.shopId(), 10);
        Long selectionId = carts.shopVoucher(cartId, voucherId);
        flushAndClear();

        assertThat(repository.findByCartIdAndShopVoucherId(cartId, voucherId))
            .map(CartShopVoucher::getId)
            .contains(selectionId);
        assertThat(repository.findByCartIdAndShopVoucherId(cartId, otherVoucherId)).isEmpty();
    }
}
