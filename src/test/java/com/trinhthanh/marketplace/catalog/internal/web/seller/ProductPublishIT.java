package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Publishing a Product (catalog-and-stock, ticket 04, stories 23-27). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductPublishIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    ProductPublishIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private UUID product(Tokens seller, boolean withImage) throws Exception {
        String ids = withImage ? "\"" + images.confirmedJpeg(seller) + "\"" : "";
        String body = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":[%s]}""".formatted(SeededCategories.LEAF, ids)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private UUID publishable(Tokens seller) throws Exception {
        UUID id = product(seller, true);
        createSimpleVariant(mvc, seller, id, "SKU-" + id, 5);
        return id;
    }

    private static MockHttpServletRequestBuilder publish(Tokens caller, UUID id) {
        return post("/api/v1/seller/products/" + id + "/publish").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private void refused(Tokens seller, UUID id, String reason) throws Exception {
        String body = mvc.perform(publish(seller, id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_PUBLISHABLE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<String>read(body, "$.detail")).contains(reason);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                "/api/v1/seller/products/" + id)
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.status").value("HIDDEN"));
    }

    @Test
    @DisplayName("Publishing a Product with a Variant and an Image makes it ACTIVE at the Clock's instant")
    void publishSetsActiveAndFirstPublication() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);

        mvc.perform(publish(seller, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.firstPublishedAt").value(TestInfrastructure.NOW.toString()));
    }

    @Test
    @DisplayName("Publishing is refused while the Product has no Variant")
    void notPublishableWithoutVariant() throws Exception {
        Tokens seller = seller();
        refused(seller, product(seller, true), "Variant");
    }

    @Test
    @DisplayName("Publishing is refused while the Product has no Image")
    void notPublishableWithoutImage() throws Exception {
        Tokens seller = seller();
        UUID id = product(seller, false);
        createSimpleVariant(mvc, seller, id, "SKU-A", 1);
        refused(seller, id, "Image");
    }

    @Test
    @DisplayName("Publishing is refused while the Shop is deactivated")
    void notPublishableWhileShopInactive() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());
        refused(seller, id, "Shop");
    }

    @Test
    @DisplayName("Publishing twice answers 200 both times and keeps the first publication time")
    void republishKeepsFirstPublication() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(publish(seller, id)).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(1));

        mvc.perform(publish(seller, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.firstPublishedAt").value(TestInfrastructure.NOW.toString()));
    }

    private MockHttpServletRequestBuilder withoutImages(Tokens seller, UUID id) {
        return put("/api/v1/seller/products/" + id)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Áo","categoryId":"%s","imageIds":[]}""".formatted(SeededCategories.LEAF));
    }

    @Test
    @DisplayName("An ACTIVE Product cannot lose its last Image: 422 and nothing changes")
    void activeProductCannotLoseLastImage() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(publish(seller, id)).andExpect(status().isOk());

        mvc.perform(withoutImages(seller, id))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE"));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                "/api/v1/seller/products/" + id)
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.images.length()").value(1));
    }

    @Test
    @DisplayName("A HIDDEN Product may have no Images")
    void hiddenProductMayHaveNoImages() throws Exception {
        Tokens seller = seller();
        UUID id = product(seller, true);
        mvc.perform(withoutImages(seller, id)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Another Shop's Product is 404 CATALOG_PRODUCT_NOT_FOUND")
    void otherShopsProductIs404() throws Exception {
        UUID id = publishable(seller());
        Tokens other = seller();

        mvc.perform(publish(other, id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        assertThat(id).isNotNull();
    }
}
