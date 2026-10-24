package com.example.demo.catalog.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProductServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ProductService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void getProductsForShop_shouldExcludeInactiveProduct() {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update(
            "UPDATE products SET product_status='INACTIVE' WHERE id=?",
            catalog.productId()
        );

        assertThat(service.getProductsForShop(catalog.shopId(), pageable()).content()).isEmpty();
    }

    @Test
    void getProduct_shouldIncludeVariantsStockShopAndReviewStatistics() {
        ProductFixtures.Catalog catalog = products.catalog();
        OrderFixtures.Purchase purchase = orders.purchase(
            users.user(),
            catalog,
            OrderStatus.COMPLETED
        );
        reviews.review(purchase, 5);
        ProductDetailResponse detail = service.getProduct(catalog.productId());

        assertThat(new BigDecimal("100").compareTo(detail.getMinPrice())).isEqualTo(0);
        assertThat(new BigDecimal("100").compareTo(detail.getMaxPrice())).isEqualTo(0);
        assertThat(detail.getAvailableStock()).isEqualTo(8L);
        assertThat(detail.getSoldCount()).isEqualTo(2L);
        assertThat(detail.getRating()).isEqualTo(5.0);
        assertThat(detail.getShop().getId()).isEqualTo(catalog.shopId());
        assertThat(detail.getVariants().size()).isEqualTo(1);
        assertThat(detail.getImageIds().size()).isEqualTo(2);
        assertThat(detail.getCategory()).isNotNull();
    }

    @Test
    void getProduct_shouldRejectInactiveProduct() {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update(
            "UPDATE products SET product_status='INACTIVE' WHERE id=?",
            catalog.productId()
        );

        assertThrows(ResourceNotFoundException.class, () ->
            service.getProduct(catalog.productId())
        );
    }
}
