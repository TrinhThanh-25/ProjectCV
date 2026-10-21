package com.example.demo.cart.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.entity.Cart;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartRepositoryIT extends RepositoryIntegrationSupport {

    @Autowired
    CartRepository repository;

    @Test
    void findByUserId_shouldFetchItemsInventoryProductAndShopForOwner() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        CartFixtures carts = new CartFixtures(entityManager, transactionManager);
        Long cartId = carts.cart(catalog.ownerId());
        carts.item(cartId, catalog.variantId(), 2, true);
        flushAndClear();

        Cart cart = repository.findByUserId(catalog.ownerId()).orElseThrow();

        assertThat(cart.getId()).isEqualTo(cartId);
        assertThat(cart.getCartItems()).hasSize(1);
        assertThat(
            Hibernate.isInitialized(
                cart.getCartItems().getFirst().getProductVariant().getInventory()
            )
        ).isTrue();
        assertThat(
            Hibernate.isInitialized(
                cart.getCartItems().getFirst().getProductVariant().getProduct().getShop()
            )
        ).isTrue();
    }

    @Test
    void findByUserId_shouldNotReturnAnotherUsersCart() {
        UserFixtures users = new UserFixtures(entityManager, transactionManager);
        new CartFixtures(entityManager, transactionManager).cart(users.user());
        Long other = users.user();
        flushAndClear();

        assertThat(repository.findByUserId(other)).isEmpty();
    }

    @Test
    void findWithShopVouchersById_shouldFetchSelectionsVoucherAndShop() {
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
        flushAndClear();

        Cart cart = repository.findWithShopVouchersById(cartId).orElseThrow();

        assertThat(cart.getShopVouchers()).hasSize(1);
        assertThat(
            Hibernate.isInitialized(cart.getShopVouchers().getFirst().getShopVoucher().getShop())
        ).isTrue();
        assertThat(cart.getShopVouchers().getFirst().getShopVoucher().getId()).isEqualTo(voucherId);
    }
}
