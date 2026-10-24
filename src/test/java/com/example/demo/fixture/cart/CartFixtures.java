package com.example.demo.fixture.cart;

import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.PlatformTransactionManager;

public final class CartFixtures extends JpaFixtureSupport {

    public CartFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long cart(Long userId) {
        return persistFixture(() -> {
            Cart cart = new Cart();
            cart.setUser(entityManager.getReference(User.class, userId));
            entityManager.persist(cart);
            return cart.getId();
        });
    }

    public Long item(Long cartId, Long variantId, int quantity, boolean selected) {
        return persistFixture(() -> {
            CartItem item = CartItem.builder()
                .cart(entityManager.getReference(Cart.class, cartId))
                .productVariant(entityManager.getReference(ProductVariant.class, variantId))
                .quantity(quantity)
                .isSelected(selected)
                .addedAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build();
            entityManager.persist(item);
            return item.getId();
        });
    }

    public Long shopVoucher(Long cartId, Long voucherId) {
        return persistFixture(() -> {
            CartShopVoucher selection = new CartShopVoucher();
            selection.setCart(entityManager.getReference(Cart.class, cartId));
            selection.setShopVoucher(entityManager.getReference(ShopVoucher.class, voucherId));
            entityManager.persist(selection);
            return selection.getId();
        });
    }
}
