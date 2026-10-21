package com.example.demo.catalog.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

class ProductControllerIT extends ApiIntegrationSupport {

    @Test
    void getProducts_shouldReturnActiveProductCardsWithCurrentPrices() throws Exception {
        ProductFixtures.Catalog active = products.catalog();
        ProductFixtures.Catalog inactive = products.catalog();
        jdbc.update(
            "UPDATE products SET product_status='INACTIVE' WHERE id=?",
            inactive.productId()
        );

        mvc.perform(get("/api/products").cookie(accessToken(active.ownerId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(active.productId()))
            .andExpect(jsonPath("$[0].minPrice").value(100));
    }

    @Test
    void getProduct_shouldReturnDetailWithVariantsStockAndImages() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();

        mvc.perform(
            get("/api/products/{id}", catalog.productId()).cookie(accessToken(catalog.ownerId()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(catalog.productId()))
            .andExpect(jsonPath("$.shop.id").value(catalog.shopId()))
            .andExpect(jsonPath("$.variants[0].id").value(catalog.variantId()))
            .andExpect(jsonPath("$.availableStock").value(8))
            .andExpect(jsonPath("$.imageUrls.length()").value(2));
    }

    @Test
    void getProductVariants_shouldReturnInventoryDerivedAvailability() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();

        mvc.perform(
            get("/api/products/{id}/variants", catalog.productId()).cookie(
                accessToken(catalog.ownerId())
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].availableStock").value(8))
            .andExpect(jsonPath("$[0].purchasable").value(true));
    }

    @Test
    void getProduct_shouldReturnNotFound_whenProductIsInactive() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update(
            "UPDATE products SET product_status='INACTIVE' WHERE id=?",
            catalog.productId()
        );

        mvc.perform(
            get("/api/products/{id}", catalog.productId()).cookie(accessToken(catalog.ownerId()))
        ).andExpect(status().isNotFound());
    }

    @Test
    void getProducts_shouldReturnUnauthorized_whenCookieIsInvalid() throws Exception {
        mvc.perform(get("/api/products").cookie(new Cookie("access_token", "invalid"))).andExpect(
            status().isUnauthorized()
        );
    }
}
