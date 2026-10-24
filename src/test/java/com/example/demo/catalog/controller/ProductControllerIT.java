package com.example.demo.catalog.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

class ProductControllerIT extends ApiIntegrationSupport {

    @Test
    void getProducts_shouldPreserveExplicitMultiFieldSortDirections() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        jdbc.update("UPDATE products SET product_name='Same name' WHERE id IN (?,?)", first.productId(), second.productId());

        mvc.perform(get("/api/products").cookie(accessToken(first.ownerId()))
                .param("size", "1").param("sort", "productName,asc", "id,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(second.productId()))
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void getProducts_shouldApplySortTieBreakerAndReturnRequestedPageMetadata() throws Exception {
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        ProductFixtures.Catalog third = products.catalog();
        jdbc.update("UPDATE products SET product_name='Z product' WHERE id=?", first.productId());
        jdbc.update("UPDATE products SET product_name='A product' WHERE id IN (?,?)",
            second.productId(), third.productId());

        mvc.perform(get("/api/products").cookie(accessToken(first.ownerId()))
                .param("page", "1").param("size", "1").param("sort", "productName,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(third.productId()))
            .andExpect(jsonPath("$.content[0].productName").value("A product"))
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.size").value(1))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(3))
            .andExpect(jsonPath("$.first").value(false))
            .andExpect(jsonPath("$.last").value(false));
    }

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
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(active.productId()))
            .andExpect(jsonPath("$.content[0].minPrice").value(100));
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
            .andExpect(jsonPath("$.imageIds.length()").value(2));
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
