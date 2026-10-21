package com.example.demo.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.shop.enums.ShopStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class ProductStatisticsServiceIT extends ServiceIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ProductStatisticsService service;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @ParameterizedTest(name = "shop status={0} → active products={1}")
    @CsvSource({ "ACTIVE, 1", "CLOSED, 0" })
    void getProductCountForShop_shouldCountOnlyActiveShopProducts(ShopStatus status, int expected) {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update("UPDATE shops SET shop_status=? WHERE id=?", status.name(), catalog.shopId());

        assertThat(service.getProductCountForShop(catalog.shopId())).isEqualTo(expected);
    }
}
