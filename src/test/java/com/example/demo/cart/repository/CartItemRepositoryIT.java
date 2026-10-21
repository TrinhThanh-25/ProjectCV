package com.example.demo.cart.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.user.UserFixtures;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartItemRepositoryIT extends RepositoryIntegrationSupport {

    @Autowired
    CartItemRepository repository;

    private CartFixtures carts;

    private ProductFixtures.Catalog catalog;

    private Long itemId;

    @BeforeEach
    void setUp() {
        carts = new CartFixtures(entityManager, transactionManager);
        catalog = new ProductFixtures(entityManager, transactionManager).catalog();
        Long cartId = carts.cart(catalog.ownerId());
        itemId = carts.item(cartId, catalog.variantId(), 2, true);
        flushAndClear();
    }

    @Test
    void findByCartUserIdAndId_shouldFetchInventoryForOwnedItem() {
        CartItem item = repository.findByCartUserIdAndId(catalog.ownerId(), itemId).orElseThrow();

        assertThat(item.getId()).isEqualTo(itemId);
        assertThat(Hibernate.isInitialized(item.getProductVariant().getInventory())).isTrue();
    }

    @Test
    void findByCartUserIdAndId_shouldRejectForeignItem() {
        Long other = new UserFixtures(entityManager, transactionManager).user();

        assertThat(repository.findByCartUserIdAndId(other, itemId)).isEmpty();
    }

    @Test
    void findByCartUserId_shouldReturnOnlyOwnersItems() {
        assertThat(repository.findByCartUserId(catalog.ownerId()))
            .extracting(CartItem::getId)
            .containsExactly(itemId);
    }

    @Test
    void findByCartUserIdAndProductVariantId_shouldMatchVariantAndFetchInventory() {
        CartItem item = repository
            .findByCartUserIdAndProductVariantId(catalog.ownerId(), catalog.variantId())
            .orElseThrow();

        assertThat(item.getId()).isEqualTo(itemId);
        assertThat(Hibernate.isInitialized(item.getProductVariant().getInventory())).isTrue();
    }

    @Test
    void findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue_shouldReturnOnlyRequestedShopItems() {
        ProductFixtures.Catalog other = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        Long cartId = repository
            .findByCartUserIdAndId(catalog.ownerId(), itemId)
            .orElseThrow()
            .getCart()
            .getId();
        carts.item(cartId, other.variantId(), 1, true);
        flushAndClear();

        assertThat(
            repository.findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue(
                catalog.ownerId(),
                catalog.shopId()
            )
        )
            .extracting(CartItem::getId)
            .containsExactly(itemId);
    }

    @Test
    void findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue_shouldFilterSelectionAndShop() {
        entityManager.find(CartItem.class, itemId).setIsSelected(false);
        flushAndClear();
        List<CartItem> items =
            repository.findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue(
                catalog.ownerId(),
                catalog.shopId()
            );

        assertThat(items).isEmpty();
    }
}
