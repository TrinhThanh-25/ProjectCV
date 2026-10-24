package com.example.demo.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class ProductVariantRepositoryIT extends RepositoryIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ProductVariantRepository repository;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void findByProductIdIn_shouldFetchVariantInventory() {
        ProductFixtures.Catalog graph = products.catalog();
        flushAndClear();
        List<ProductVariant> listed = repository.findByProductIdIn(List.of(graph.productId()));

        assertThat(listed.size()).isEqualTo(1);
        assertThat(Hibernate.isInitialized(listed.getFirst().getInventory())).isTrue();
    }

    @Test
    void findByProductIdIn_shouldReturnOnlyVariantsOfRequestedProducts() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        products.catalog();
        flushAndClear();

        List<ProductVariant> variants = repository.findByProductIdIn(
            List.of(first.productId(), second.productId())
        );

        assertThat(variants).extracting(ProductVariant::getId)
            .containsExactlyInAnyOrder(first.variantId(), second.variantId());
        assertThat(variants).allSatisfy(variant -> {
            assertThat(Hibernate.isInitialized(variant.getInventory())).isTrue();
            assertThat(Hibernate.isInitialized(variant.getProduct().getShop())).isTrue();
        });
    }

    @Test
    void findByIdAndProductProductStatusAndProductShopShopStatus_shouldFetchInventoryProductAndShop() {
        ProductFixtures.Catalog graph = products.catalog();
        ProductVariant variant = repository
            .findByIdAndProductProductStatusAndProductShopShopStatus(
                graph.variantId(),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
            .orElseThrow();

        assertThat(Hibernate.isInitialized(variant.getInventory())).isTrue();
        assertThat(Hibernate.isInitialized(variant.getProduct().getShop())).isTrue();

        entityManager.detach(variant);

        assertThat(variant.getInventory().getAvailableQuantity()).isEqualTo(8);
    }

    @Test
    void findByIdAndProductProductStatusAndProductShopShopStatus_shouldExcludeInactiveProduct() {
        ProductFixtures.Catalog graph = products.catalog();
        jdbc.update("UPDATE products SET product_status='INACTIVE' WHERE id=?", graph.productId());

        assertThat(
            repository
                .findByIdAndProductProductStatusAndProductShopShopStatus(
                    graph.variantId(),
                    ProductStatus.ACTIVE,
                    ShopStatus.ACTIVE
                )
                .isEmpty()
        ).isTrue();
    }

    @Test
    void findByIdAndProductProductStatusAndProductShopShopStatus_shouldExcludeClosedShop() {
        ProductFixtures.Catalog graph = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", graph.shopId());

        assertThat(
            repository.findByIdAndProductProductStatusAndProductShopShopStatus(
                graph.variantId(),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).isEmpty();
    }

    @Test
    void updateInventory_shouldRejectReservation_whenReservedQuantityExceedsOnHand() {
        ProductFixtures.Catalog graph = products.catalog();

        assertThrows(DataIntegrityViolationException.class, () ->
            jdbc.update(
                "UPDATE inventories SET reserved_quantity=11 WHERE product_variant_id=?",
                graph.variantId()
            )
        );
    }
}
