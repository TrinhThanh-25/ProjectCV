package com.example.demo.engagement.service;


import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WishlistServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    @Autowired
    WishlistService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void getWishlist_shouldListAddedProduct() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.addProduct(user, catalog.productId());

        assertThat(service.getWishlist(user, pageable()).content()).hasSize(1);
    }

    @Test
    void addProduct_shouldReturnPersistedProductCard() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        ProductCardResponse card = service.addProduct(user, catalog.productId());

        assertThat(card.getId()).isEqualTo(catalog.productId());
        assertThat(card.getPrimaryImageId()).isEqualTo(jdbc.queryForObject(
            "SELECT image_upload_id FROM product_images WHERE product_id=? AND display_order=0",
            Long.class, catalog.productId()));
    }

    @Test
    void addProduct_shouldPreserveExistingProduct() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.addProduct(user, catalog.productId());

        service.addProduct(user, catalog.productId());
        assertThat(service.getWishlist(user, pageable()).totalElements()).isEqualTo(1);
    }

    @Test
    void removeProduct_shouldRejectForeignWishlistEntry() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.addProduct(user, catalog.productId());

        assertThrows(ResourceNotFoundException.class, () ->
            service.removeProduct(-1L, catalog.productId())
        );
    }

    @Test
    void removeProduct_shouldRemoveOwnedEntry() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.addProduct(user, catalog.productId());
        service.removeProduct(user, catalog.productId());

        assertThat(service.getWishlist(user, pageable()).content()).isEmpty();
    }
}
