package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Listing the caller's Products (catalog-and-stock, ticket 02). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerProductListIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    SellerProductListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private static MockHttpServletRequestBuilder list(Tokens caller, String query) {
        return get("/api/v1/seller/products" + query).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    @Test
    @DisplayName("The list holds the caller's Products only, newest first, with page metadata")
    void listsOwnProductsNewestFirst() throws Exception {
        // given
        Tokens seller = seller();
        Tokens other = seller();
        UUID image = images.confirmedJpeg(seller);
        SellerSupport.createProduct(mvc, seller, "First");
        SellerSupport.createProduct(mvc, seller, "Second");
        mvc.perform(post(seller, """
                {"name":"Third","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, image)));
        SellerSupport.createProduct(mvc, other, "Not mine");

        // when / then
        mvc.perform(list(seller, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name").value(contains("Third", "Second", "First")))
                .andExpect(jsonPath("$.content[0].status").value("HIDDEN"))
                .andExpect(jsonPath("$.content[0].image.id").value(image.toString()))
                .andExpect(jsonPath("$.content[0].variantCount").value(0))
                .andExpect(jsonPath("$.content[0].firstPublishedAt").value(nullValue()))
                .andExpect(jsonPath("$.content[0].createdAt").exists())
                .andExpect(jsonPath("$.content[1].image").value(nullValue()))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(1));
        mvc.perform(list(seller, "?size=2&page=1"))
                .andExpect(jsonPath("$.content[*].name").value(contains("First")))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    @DisplayName("size above 100 and a sort outside the whitelist are 400, and createdAt,asc reverses the order")
    void sizeLimitAndSortWhitelist() throws Exception {
        // given
        Tokens seller = seller();
        SellerSupport.createProduct(mvc, seller, "First");
        SellerSupport.createProduct(mvc, seller, "Second");

        // when / then
        mvc.perform(list(seller, "?size=101")).andExpect(status().isBadRequest());
        mvc.perform(list(seller, "?size=100")).andExpect(status().isOk());
        mvc.perform(list(seller, "?sort=name,asc")).andExpect(status().isBadRequest());
        mvc.perform(list(seller, "?sort=createdAt,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name").value(contains("First", "Second")));
    }

    @Test
    @DisplayName("The list runs the same number of queries whatever the size of the page")
    void listRunsConstantQueries() throws Exception {
        // given
        Tokens one = seller();
        Tokens many = seller();
        SellerSupport.createProduct(mvc, one, "Only");
        for (int i = 0; i < 5; i++) {
            SellerSupport.createProduct(mvc, many, "Product " + i);
        }

        // when
        int forOne = QueryCounter.count(() -> mvc.perform(list(one, "")).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(list(many, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5)));

        // then
        assertThat(forMany).isEqualTo(forOne);
    }

    private static MockHttpServletRequestBuilder post(Tokens caller, String body) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/seller/products")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
