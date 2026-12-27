package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionRequest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Adding Options to a Product (catalog-and-stock, ticket 03, stories 13, 18, 19). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductOptionIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    ProductOptionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    @Test
    @DisplayName("A Seller adds an Option with its values, 201, and the Product detail shows it")
    void createsOptionWithValues() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");

        // when
        mvc.perform(optionRequest(seller, product, optionBody("  Colour ", "Red", " Blue ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Colour"))
                .andExpect(jsonPath("$.values.length()").value(2))
                .andExpect(jsonPath("$.values[0].value").value("Red"))
                .andExpect(jsonPath("$.values[1].value").value("Blue"));

        // then
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.options.length()").value(1))
                .andExpect(jsonPath("$.options[0].name").value("Colour"))
                .andExpect(jsonPath("$.options[0].values[1].value").value("Blue"));
    }

    @Test
    @DisplayName("A value repeated in another case is 400 VALIDATION_FAILED")
    void duplicateValueIgnoringCaseIs400() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");

        // when / then
        mvc.perform(optionRequest(seller, product, optionBody("Colour", "Red", "RED")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("Adding an Option once a Variant exists is 409 CATALOG_OPTIONS_LOCKED")
    void addingOptionAfterVariantIsLocked() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        createSimpleVariant(mvc, seller, product, "SKU-1", 1);

        // when / then
        mvc.perform(optionRequest(seller, product, optionBody("Colour", "Red")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_OPTIONS_LOCKED"));
    }

    @Test
    @DisplayName("A 4th Option is 422 CATALOG_LIMIT_EXCEEDED, and 20 values are accepted")
    void limitsOnOptionsAndValues() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String[] twenty = new String[20];
        for (int i = 0; i < twenty.length; i++) {
            twenty[i] = "v" + i;
        }

        // when / then
        mvc.perform(optionRequest(seller, product, optionBody("One", twenty))).andExpect(status().isCreated());
        mvc.perform(optionRequest(seller, product, optionBody("Two", "a"))).andExpect(status().isCreated());
        mvc.perform(optionRequest(seller, product, optionBody("Three", "a"))).andExpect(status().isCreated());
        mvc.perform(optionRequest(seller, product, optionBody("Four", "a")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATALOG_LIMIT_EXCEEDED"));
    }

    @Test
    @DisplayName("Each boundary of an Option is refused with 400 VALIDATION_FAILED")
    void invalidInputIsRejectedAtEachBoundary() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String[] twentyOne = new String[21];
        for (int i = 0; i < twentyOne.length; i++) {
            twentyOne[i] = "v" + i;
        }

        // when / then
        for (String body : new String[] {
            optionBody("  ", "Red"),
            optionBody("x".repeat(31), "Red"),
            optionBody("Colour", "  "),
            optionBody("Colour", "x".repeat(51)),
            optionBody("Colour"),
            optionBody("Colour", twentyOne),
            "{\"name\":\"Colour\"}"
        }) {
            mvc.perform(optionRequest(seller, product, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.options.length()").value(0));
    }

    @Test
    @DisplayName("Another Shop's Product is 404 CATALOG_PRODUCT_NOT_FOUND for an Option, and nothing is stored")
    void otherShopsOptionIs404() throws Exception {
        // given
        Tokens owner = seller();
        Tokens other = seller();
        UUID product = SellerSupport.createProduct(mvc, owner, "Mine");

        // when / then
        mvc.perform(optionRequest(other, product, optionBody("Colour", "Red")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(jsonPath("$.options.length()").value(0));
    }
}
