package com.example.demo.shop.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class ShopControllerIT extends ApiIntegrationSupport {

    @Test
    void getShop_shouldIncludePersistedFollowAndCatalogStatistics() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user();
        engagement.follow(user, catalog.shopId(), Instant.now().minus(1, ChronoUnit.DAYS));

        mvc.perform(get("/api/shops/{id}", catalog.shopId()).cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(catalog.shopId()))
            .andExpect(jsonPath("$.following").value(true))
            .andExpect(jsonPath("$.followerCount").value(1))
            .andExpect(jsonPath("$.productCount").value(1));
    }

    @Test
    void getShopProducts_shouldReturnOnlyRequestedShopsProducts() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        products.catalog();

        mvc.perform(
            get("/api/shops/{id}/products", first.shopId()).cookie(accessToken(first.ownerId()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(first.productId()));
    }

    @Test
    void getShop_shouldReturnNotFound_whenShopIsClosed() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", catalog.shopId());

        mvc.perform(
            get("/api/shops/{id}", catalog.shopId()).cookie(accessToken(catalog.ownerId()))
        ).andExpect(status().isNotFound());
    }
}
