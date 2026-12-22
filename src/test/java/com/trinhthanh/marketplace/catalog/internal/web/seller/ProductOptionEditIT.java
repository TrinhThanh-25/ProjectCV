package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.add;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.keep;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionDelete;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.valueIds;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Editing and deleting Options (catalog-and-stock, ticket 05, stories 28-30). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductOptionEditIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    ProductOptionEditIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private UUID optionId(String optionBody) {
        return UUID.fromString(JsonPath.read(optionBody, "$.id"));
    }

    private UUID variantOn(Tokens seller, UUID product, UUID valueId, String sku) throws Exception {
        String body = mvc.perform(variantRequest(seller, product, variantBody(List.of(valueId), sku, "1000", null, 2)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    @Test
    @DisplayName("Renaming an Option and a value and adding a value is 200, and the Variants keep their value IDs")
    void renamesOptionAndValuesAndAddsValue() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red", "Blue");
        List<UUID> ids = valueIds(option);
        UUID variant = variantOn(seller, product, ids.get(0), "SKU-1");

        // when
        mvc.perform(optionPut(
                        seller,
                        product,
                        optionId(option),
                        optionPutBody("Color", keep(ids.get(0), "Crimson"), keep(ids.get(1), "Blue"), add("Green"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Color"))
                .andExpect(jsonPath("$.values.length()").value(3))
                .andExpect(jsonPath("$.values[0].id").value(ids.get(0).toString()))
                .andExpect(jsonPath("$.values[0].value").value("Crimson"))
                .andExpect(jsonPath("$.values[1].id").value(ids.get(1).toString()))
                .andExpect(jsonPath("$.values[2].value").value("Green"));

        // then
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.options[0].name").value("Color"))
                .andExpect(jsonPath("$.variants[0].id").value(variant.toString()))
                .andExpect(jsonPath("$.variants[0].optionValueIds[0]")
                        .value(ids.get(0).toString()));
    }

    @Test
    @DisplayName("Leaving out a value a Variant uses is 409 CATALOG_OPTION_VALUE_IN_USE and nothing changes")
    void removingUsedValueIs409() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red", "Blue");
        List<UUID> ids = valueIds(option);
        variantOn(seller, product, ids.get(0), "SKU-1");

        // when / then
        mvc.perform(optionPut(seller, product, optionId(option), optionPutBody("Renamed", keep(ids.get(1), "Blue"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_OPTION_VALUE_IN_USE"));
        assertThat(jdbc.queryForObject("select name from product_options where id = ?", String.class, optionId(option)))
                .isEqualTo("Colour");
        assertThat(jdbc.queryForObject(
                        "select count(*) from product_option_values where option_id = ?",
                        Integer.class,
                        optionId(option)))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("Leaving out an unused value removes it")
    void removesUnusedValue() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red", "Blue");
        List<UUID> ids = valueIds(option);
        variantOn(seller, product, ids.get(0), "SKU-1");

        // when / then
        mvc.perform(optionPut(seller, product, optionId(option), optionPutBody("Colour", keep(ids.get(0), "Red"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.values.length()").value(1));
        assertThat(jdbc.queryForObject(
                        "select count(*) from product_option_values where id = ?", Integer.class, ids.get(1)))
                .isZero();
    }

    @Test
    @DisplayName("A value id that is not this Option's is 422 CATALOG_OPTION_VALUE_UNKNOWN and the Option stays")
    void unknownValueIdIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String colour = createOption(mvc, seller, product, "Colour", "Red");
        String size = createOption(mvc, seller, product, "Size", "S");

        // when / then
        mvc.perform(optionPut(
                        seller,
                        product,
                        optionId(colour),
                        optionPutBody("Colour2", keep(valueIds(size).get(0), "S"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATALOG_OPTION_VALUE_UNKNOWN"));
        assertUnchanged(optionId(colour), "Colour", 1);
    }

    @Test
    @DisplayName("A repeated value id is 422 CATALOG_OPTION_VALUE_UNKNOWN and the Option stays")
    void repeatedValueIdIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String colour = createOption(mvc, seller, product, "Colour", "Red", "Blue");
        UUID red = valueIds(colour).get(0);

        // when / then
        mvc.perform(optionPut(
                        seller,
                        product,
                        optionId(colour),
                        optionPutBody("Colour2", keep(red, "Red"), keep(red, "Rose"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATALOG_OPTION_VALUE_UNKNOWN"));
        assertUnchanged(optionId(colour), "Colour", 2);
    }

    private void assertUnchanged(UUID optionId, String name, int values) {
        assertThat(jdbc.queryForObject("select name from product_options where id = ?", String.class, optionId))
                .isEqualTo(name);
        assertThat(jdbc.queryForObject(
                        "select count(*) from product_option_values where option_id = ?", Integer.class, optionId))
                .isEqualTo(values);
    }

    @Test
    @DisplayName("An Option without Variants is deleted with its values, 204")
    void deletesOptionWithoutVariants() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red", "Blue");

        // when / then
        mvc.perform(optionDelete(seller, product, optionId(option))).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                        "select count(*) from product_option_values where option_id = ?",
                        Integer.class,
                        optionId(option)))
                .isZero();
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.options.length()").value(0));
    }

    @Test
    @DisplayName("Deleting an Option once a Variant exists is 409 CATALOG_OPTIONS_LOCKED")
    void deletingOptionWithVariantsIsLocked() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red");
        variantOn(seller, product, valueIds(option).get(0), "SKU-1");

        // when / then
        mvc.perform(optionDelete(seller, product, optionId(option)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_OPTIONS_LOCKED"));
    }

    @Test
    @DisplayName("Each boundary of an Option edit is refused with 400 VALIDATION_FAILED")
    void invalidInputIsRejectedAtEachBoundary() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red");
        String[] twentyOne = new String[21];
        for (int i = 0; i < twentyOne.length; i++) {
            twentyOne[i] = add("v" + i);
        }

        // when / then
        for (String body : new String[] {
            optionPutBody("  ", add("Red")),
            optionPutBody("x".repeat(31), add("Red")),
            optionPutBody("Colour", add("  ")),
            optionPutBody("Colour", add("x".repeat(51))),
            optionPutBody("Colour"),
            optionPutBody("Colour", twentyOne),
            optionPutBody("Colour", add("Red"), add("RED")),
            "{\"name\":\"Colour\"}"
        }) {
            mvc.perform(optionPut(seller, product, optionId(option), body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("Another Shop's Option is 404 CATALOG_PRODUCT_NOT_FOUND on PUT and DELETE, and nothing changes")
    void otherShopsOptionIs404() throws Exception {
        // given
        Tokens owner = seller();
        Tokens other = seller();
        UUID product = SellerSupport.createProduct(mvc, owner, "Mine");
        String option = createOption(mvc, owner, product, "Colour", "Red");

        // when / then
        mvc.perform(optionPut(other, product, optionId(option), optionPutBody("Hacked", add("X"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(optionDelete(other, product, optionId(option)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        assertThat(jdbc.queryForObject("select name from product_options where id = ?", String.class, optionId(option)))
                .isEqualTo("Colour");
    }

    @Test
    @DisplayName("An Option that is not on the Product is 404 CATALOG_PRODUCT_NOT_FOUND")
    void unknownOptionIs404() throws Exception {
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID unknown = UUID.randomUUID();

        mvc.perform(optionPut(seller, product, unknown, optionPutBody("Colour", add("Red"))))
                .andExpect(status().isNotFound());
        mvc.perform(optionDelete(seller, product, unknown)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deleting an unknown or another Product's Option on a Product with a Variant is 404, not 409")
    void unknownOptionOnLockedProductIs404() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String option = createOption(mvc, seller, product, "Colour", "Red");
        variantOn(seller, product, valueIds(option).get(0), "SKU-1");
        UUID otherProduct = SellerSupport.createProduct(mvc, seller, "Quần");
        UUID foreign = optionId(createOption(mvc, seller, otherProduct, "Size", "M"));

        // when / then
        for (UUID optionId : List.of(UUID.randomUUID(), foreign)) {
            mvc.perform(optionDelete(seller, product, optionId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        }
    }
}
