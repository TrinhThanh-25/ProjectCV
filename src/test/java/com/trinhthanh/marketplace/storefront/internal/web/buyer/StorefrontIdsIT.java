package com.trinhthanh.marketplace.storefront.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.StorefrontSupport;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The storefront pages carry the Product's and Shop's IDs (wishlist-and-follows, ticket 01, story 10). */
@IntegrationTest
@AutoConfigureMockMvc
class StorefrontIdsIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    StorefrontIdsIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    /** A published Product's ID, as the Seller endpoints give it. */
    private record Published(Tokens seller, UUID productId, String productSlug, UUID shopId, String shopSlug) {}

    private Published published() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        String shop = mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String body = StorefrontSupport.createProductBody(mvc, seller, "Áo ids", List.of(images.confirmedJpeg(seller)));
        UUID productId = UUID.fromString(JsonPath.read(body, "$.id"));
        CatalogSupport.createSimpleVariant(mvc, seller, productId, "SKU-" + productId, 5);
        StorefrontSupport.publish(mvc, seller, productId);
        return new Published(
                seller,
                productId,
                JsonPath.read(body, "$.slug"),
                UUID.fromString(JsonPath.read(shop, "$.id")),
                JsonPath.read(shop, "$.slug"));
    }

    private String awaitBody(String url) throws Exception {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> mvc.perform(get(url)).andReturn().getResponse().getStatus() == 200);
        return mvc.perform(get(url)).andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("Story 10: the product page carries id and shop.id equal to the Seller's IDs")
    void productPageCarriesIds() throws Exception {
        Published p = published();

        String body = awaitBody("/api/v1/products/" + p.productSlug());

        assertThat(JsonPath.<String>read(body, "$.id")).isEqualTo(p.productId().toString());
        assertThat(JsonPath.<String>read(body, "$.shop.id"))
                .isEqualTo(p.shopId().toString());
    }

    @Test
    @DisplayName("Story 10: the product card carries id and shop.id equal to the Seller's IDs")
    void productCardCarriesIds() throws Exception {
        Published p = published();
        awaitBody("/api/v1/products/" + p.productSlug());

        String body = mvc.perform(get("/api/v1/products").param("shop", p.shopSlug()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(JsonPath.<List<String>>read(body, "$.content[*].id"))
                .containsExactly(p.productId().toString());
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].shop.id"))
                .containsExactly(p.shopId().toString());
    }

    @Test
    @DisplayName("Story 10: the shop page carries id equal to the Seller's Shop ID")
    void shopPageCarriesId() throws Exception {
        Published p = published();

        String body = awaitBody("/api/v1/shops/" + p.shopSlug());

        assertThat(JsonPath.<String>read(body, "$.id")).isEqualTo(p.shopId().toString());
    }
}
