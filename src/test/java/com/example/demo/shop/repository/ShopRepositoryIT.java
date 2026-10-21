package com.example.demo.shop.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.shop.enums.ShopStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShopRepositoryIT extends RepositoryIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ShopRepository repository;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void findByOwnerId_shouldReturnOwnersShop() {
        ProductFixtures.Catalog graph = products.catalog();

        assertThat(repository.findByOwnerId(graph.ownerId()).orElseThrow().getId()).isEqualTo(
            graph.shopId()
        );
    }

    @Test
    void findByOwnerId_shouldReturnEmpty_whenOwnerHasNoShop() {
        assertThat(repository.findByOwnerId(-1L).isEmpty()).isTrue();
    }

    @Test
    void findByIdAndShopStatus_shouldReturnActiveShop() {
        ProductFixtures.Catalog graph = products.catalog();

        assertThat(
            repository.findByIdAndShopStatus(graph.shopId(), ShopStatus.ACTIVE).isPresent()
        ).isTrue();
    }

    @Test
    void findByIdAndShopStatus_shouldExcludeClosedShop() {
        ProductFixtures.Catalog graph = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", graph.shopId());

        assertThat(
            repository.findByIdAndShopStatus(graph.shopId(), ShopStatus.ACTIVE).isEmpty()
        ).isTrue();
    }
}
