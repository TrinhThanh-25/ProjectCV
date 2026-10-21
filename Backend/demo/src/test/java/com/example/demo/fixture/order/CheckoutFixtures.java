package com.example.demo.fixture.order;

import com.example.demo.cart.entity.Cart;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.user.entity.Address;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.springframework.transaction.PlatformTransactionManager;

/** JPA setup for CheckoutService arguments, not an implementation of CartService tests. */
public final class CheckoutFixtures extends JpaFixtureSupport {

    private final CartFixtures carts;

    public CheckoutFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
        carts = new CartFixtures(entityManager, transactionManager);
    }

    public Long cart(Long userId) {
        return carts.cart(userId);
    }

    public void item(Long cartId, Long variantId, int quantity, boolean selected) {
        carts.item(cartId, variantId, quantity, selected);
    }

    public void platformVoucher(Long cartId, Long voucherId) {
        persistFixture(() -> {
            Cart cart = entityManager.find(Cart.class, cartId);
            cart.setPlatformVoucher(entityManager.getReference(PlatformVoucher.class, voucherId));
            return cart;
        });
    }

    public void shopVoucher(Long cartId, Long voucherId) {
        carts.shopVoucher(cartId, voucherId);
    }

    public record Input(Cart cart, Address address) {}

    public Input input(Long cartId, Long addressId) {
        return persistFixture(() -> {
            Cart cart = entityManager.find(Cart.class, cartId);
            Hibernate.initialize(cart.getUser());
            Hibernate.initialize(cart.getPlatformVoucher());
            cart.getCartItems().forEach(item ->
                Hibernate.initialize(item.getProductVariant().getProduct().getShop())
            );
            cart.getShopVouchers().forEach(selection ->
                Hibernate.initialize(selection.getShopVoucher().getShop())
            );
            return new Input(cart, entityManager.find(Address.class, addressId));
        });
    }
}
