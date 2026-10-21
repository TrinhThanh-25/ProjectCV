package com.example.demo.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.exception.InvalidInventoryStateException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProductVariantServiceIT extends ServiceIntegrationSupport {

    private ProductFixtures products;

    @Autowired
    ProductVariantService service;

    @BeforeEach
    void setUpFixtures() {
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void reserveStock_shouldPersistIncreasedReservation() {
        ProductFixtures.Catalog graph = products.catalog();
        service.reserveStock(graph.variantId(), 3);

        assertThat(
            service.getProductVariantEntity(graph.variantId()).getInventory().getReservedQuantity()
        ).isEqualTo(5);
    }

    @Test
    void reserveStock_shouldRejectReservation_whenAllStockWasConsumed() {
        ProductFixtures.Catalog graph = products.catalog();
        jdbc.update(
            "UPDATE inventories SET reserved_quantity=10 WHERE product_variant_id=?",
            graph.variantId()
        );
        service.reduceStock(graph.variantId(), 10);

        assertThrows(InsufficientStockException.class, () ->
            service.reserveStock(graph.variantId(), 1)
        );
    }

    @Test
    void reduceStock_shouldPersistOnHandAndReservedQuantities() {
        ProductFixtures.Catalog graph = products.catalog();
        service.reserveStock(graph.variantId(), 3);
        service.reduceStock(graph.variantId(), 2);
        ProductVariant variant = service.getProductVariantEntity(graph.variantId());

        assertThat(variant.getInventory().getOnHandQuantity()).isEqualTo(8);
        assertThat(variant.getInventory().getReservedQuantity()).isEqualTo(3);
    }

    @Test
    void reduceStock_shouldConsumeFullyReservedStock() {
        ProductFixtures.Catalog graph = products.catalog();
        jdbc.update(
            "UPDATE inventories SET reserved_quantity=10 WHERE product_variant_id=?",
            graph.variantId()
        );
        service.reduceStock(graph.variantId(), 10);

        assertThat(
            service.getAvailableStock(service.getProductVariantEntity(graph.variantId()))
        ).isEqualTo(0);
    }

    @Test
    void releaseReservedStock_shouldPersistReleasedReservation() {
        ProductFixtures.Catalog graph = products.catalog();
        service.reserveStock(graph.variantId(), 3);
        service.reduceStock(graph.variantId(), 2);
        service.releaseReservedStock(graph.variantId(), 3);

        assertThat(
            service.getProductVariantEntity(graph.variantId()).getInventory().getReservedQuantity()
        ).isEqualTo(0);
    }

    @Test
    void releaseReservedStock_shouldPreserveInventory_whenReleaseExceedsReservation() {
        ProductFixtures.Catalog graph = products.catalog();

        assertThrows(InvalidInventoryStateException.class, () ->
            service.releaseReservedStock(graph.variantId(), 3)
        );
        assertThat(
            service.getProductVariantEntity(graph.variantId()).getInventory().getReservedQuantity()
        ).isEqualTo(2);
    }
}
