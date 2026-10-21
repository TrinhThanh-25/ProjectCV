package com.example.demo.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProductRepositoryIT extends RepositoryIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ProductRepository repository;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void countByShopIdAndProductStatusAndShopShopStatus_shouldCountActiveProducts() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();

        assertThat(
            repository.countByShopIdAndProductStatusAndShopShopStatus(
                first.shopId(),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).isEqualTo(1);
    }

    @Test
    void findByProductStatusAndShopShopStatus_shouldExcludeSuspendedShops() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='SUSPENDED' WHERE id=?", other.shopId());

        assertThat(
            repository
                .findByProductStatusAndShopShopStatus(ProductStatus.ACTIVE, ShopStatus.ACTIVE)
                .stream()
                .noneMatch(p -> p.getId().equals(other.productId()))
        ).isTrue();
    }

    @Test
    void findByProductStatusAndShopShopStatusAndShopId_shouldReturnOnlyRequestedShopProducts() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();
        List<Long> ids = repository
            .findByProductStatusAndShopShopStatusAndShopId(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE,
                first.shopId()
            )
            .stream()
            .map(Product::getId)
            .toList();

        assertThat(ids).isEqualTo(List.of(first.productId()));
    }

    @Test
    void findByProductStatusAndShopShopStatusAndShopId_shouldProvideImages_whenSessionIsClosed() {
        ProductFixtures.Catalog graph = products.catalog();
        Product product = repository
            .findByProductStatusAndShopShopStatusAndShopId(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE,
                graph.shopId()
            )
            .getFirst();

        assertThat(Hibernate.isInitialized(product.getImageUrls())).isTrue();

        entityManager.detach(product);

        assertThat(product.getImageUrls().size()).isEqualTo(2);
    }

    @Test
    void findByIdAndProductStatusAndShopShopStatus_shouldExcludeInactiveProduct() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();
        jdbc.update("UPDATE products SET product_status='INACTIVE' WHERE id=?", first.productId());

        assertThat(
            repository
                .findByIdAndProductStatusAndShopShopStatus(
                    first.productId(),
                    ProductStatus.ACTIVE,
                    ShopStatus.ACTIVE
                )
                .isEmpty()
        ).isTrue();
    }

    @Test
    void findDetailByIdAndProductStatusAndShopShopStatus_shouldIncludeShopCategoryAndOrderedImages() {
        ProductFixtures.Catalog graph = products.catalog();
        Product product = repository
            .findDetailByIdAndProductStatusAndShopShopStatus(
                graph.productId(),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
            .orElseThrow();

        assertThat(Hibernate.isInitialized(product.getShop())).isTrue();
        assertThat(Hibernate.isInitialized(product.getCategory())).isTrue();
        assertThat(Hibernate.isInitialized(product.getImageUrls())).isTrue();

        entityManager.detach(product);

        assertThat(product.getImageUrls()).isEqualTo(
            List.of("https://example.test/first.png", "https://example.test/second.png")
        );
        assertThat(product.getShop().getId()).isEqualTo(graph.shopId());
    }
}
