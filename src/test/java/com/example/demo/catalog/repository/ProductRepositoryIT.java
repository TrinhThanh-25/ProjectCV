package com.example.demo.catalog.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class ProductRepositoryIT extends RepositoryIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ProductRepository repository;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void findByProductStatusAndShopShopStatus_shouldPageSortedVisibleProductsWithAccurateTotals() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        ProductFixtures.Catalog hidden = products.catalog();
        jdbc.update("UPDATE products SET product_name='Same name' WHERE id IN (?,?)", first.productId(), second.productId());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", hidden.shopId());
        flushAndClear();
        Sort sort = Sort.by(Sort.Order.desc("productName"), Sort.Order.asc("id"));

        Page<Product> firstPage = repository.findByProductStatusAndShopShopStatus(
            ProductStatus.ACTIVE, ShopStatus.ACTIVE, PageRequest.of(0, 1, sort));
        Page<Product> secondPage = repository.findByProductStatusAndShopShopStatus(
            ProductStatus.ACTIVE, ShopStatus.ACTIVE, PageRequest.of(1, 1, sort));

        assertThat(firstPage.getContent()).extracting(Product::getId).containsExactly(first.productId());
        assertThat(secondPage.getContent()).extracting(Product::getId).containsExactly(second.productId());
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(secondPage.isLast()).isTrue();
    }

    @Test
    void countProductsByShopIds_shouldCountActiveProducts() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();

        assertThat(
            repository.countProductsByShopIds(
                List.of(first.shopId()),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).singleElement().satisfies(count -> {
            assertThat(count.getId()).isEqualTo(first.shopId());
            assertThat(count.getCount()).isEqualTo(1L);
        });
    }

    @Test
    void countProductsByShopIds_shouldExcludeInactiveProductsAndInactiveShops() {
        ProductFixtures.Catalog active = products.catalog();
        ProductFixtures.Catalog inactive = products.catalog();
        ProductFixtures.Catalog closed = products.catalog();
        jdbc.update("UPDATE products SET product_status='INACTIVE' WHERE id=?", inactive.productId());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", closed.shopId());
        flushAndClear();

        assertThat(repository.countProductsByShopIds(
            List.of(active.shopId(), inactive.shopId(), closed.shopId()),
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE
        )).singleElement().satisfies(count -> {
            assertThat(count.getId()).isEqualTo(active.shopId());
            assertThat(count.getCount()).isEqualTo(1L);
        });
    }

    @Test
    void findByProductStatusAndShopShopStatus_shouldExcludeSuspendedShops() {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog other = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='SUSPENDED' WHERE id=?", other.shopId());

        assertThat(
            repository
                .findByProductStatusAndShopShopStatus(ProductStatus.ACTIVE, ShopStatus.ACTIVE, pageable())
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
                first.shopId(), pageable()
            )
            .stream()
            .map(Product::getId)
            .toList();

        assertThat(ids).isEqualTo(List.of(first.productId()));
    }

    @Test
    void findWithImagesByIdIn_shouldProvideImages_whenSessionIsClosed() {
        ProductFixtures.Catalog graph = products.catalog();
        Product product = repository
            .findWithImagesByIdIn(List.of(graph.productId()))
            .getFirst();

        assertThat(Hibernate.isInitialized(product.getImages())).isTrue();

        entityManager.detach(product);

        assertThat(product.getImages().size()).isEqualTo(2);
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
        assertThat(Hibernate.isInitialized(product.getImages())).isTrue();

        entityManager.detach(product);

        assertThat(product.getImages()).extracting("id").containsExactlyElementsOf(
            jdbc.queryForList("SELECT image_upload_id FROM product_images WHERE product_id=? ORDER BY display_order",
                Long.class, graph.productId())
        );
        assertThat(product.getShop().getId()).isEqualTo(graph.shopId());
    }
}
