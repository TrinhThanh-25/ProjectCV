package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantDelete;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Deleting a Variant (catalog-and-stock, ticket 05, stories 31, 32). */
@IntegrationTest
@AutoConfigureMockMvc
class VariantDeleteIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;

    VariantDeleteIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private int count(String table, String column, UUID id) {
        Integer n =
                jdbc.queryForObject("select count(*) from " + table + " where " + column + " = ?", Integer.class, id);
        return n == null ? -1 : n;
    }

    @Test
    @DisplayName("A Variant of a never-published Product is deleted with its Stock, 204")
    void deletesVariantOfNeverPublishedProduct() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 4);

        // when / then
        mvc.perform(variantDelete(seller, product, variant)).andExpect(status().isNoContent());
        assertThat(count("variants", "id", variant)).isZero();
        assertThat(count("stocks", "variant_id", variant)).isZero();
        mvc.perform(variantDelete(seller, product, variant)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Once the Product was published, even hidden again, its Variant stays: 409 CATALOG_VARIANT_PUBLISHED")
    void publishedVariantCannotBeDeleted() throws Exception {
        // given
        Tokens seller = seller();
        String created = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, images.confirmedJpeg(seller))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID product = UUID.fromString(JsonPath.read(created, "$.id"));
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 4);
        mvc.perform(post("/api/v1/seller/products/" + product + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());
        jdbc.update("update products set status = 'HIDDEN' where id = ?", product);

        // when / then
        mvc.perform(variantDelete(seller, product, variant))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_VARIANT_PUBLISHED"));
        assertThat(count("variants", "id", variant)).isOne();
        assertThat(count("stocks", "variant_id", variant)).isOne();
    }

    @Test
    @DisplayName("Another Shop's Variant is 404 CATALOG_PRODUCT_NOT_FOUND, and it stays")
    void otherShopsVariantIs404() throws Exception {
        // given
        Tokens owner = seller();
        Tokens other = seller();
        UUID product = SellerSupport.createProduct(mvc, owner, "Mine");
        UUID variant = createSimpleVariant(mvc, owner, product, "SKU-1", 1);

        // when / then
        mvc.perform(variantDelete(other, product, variant))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        assertThat(count("variants", "id", variant)).isOne();
    }
}
