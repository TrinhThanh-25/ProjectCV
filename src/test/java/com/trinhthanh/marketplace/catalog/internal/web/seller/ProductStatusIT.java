package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionDelete;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionRequest;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantDelete;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Hiding, archiving and the Shop's status (catalog-and-stock, ticket 06, stories 33–36, 38, 39). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductStatusIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    ProductStatusIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    /** A HIDDEN Product with an Image and one Variant. */
    private UUID publishable(Tokens seller) throws Exception {
        String body = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, images.confirmedJpeg(seller))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        createSimpleVariant(mvc, seller, id, "SKU-" + id, 5);
        return id;
    }

    private static MockHttpServletRequestBuilder action(Tokens caller, UUID id, String action) {
        return post("/api/v1/seller/products/" + id + "/" + action).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private void expectStatus(Tokens seller, UUID id, String status) throws Exception {
        mvc.perform(get("/api/v1/seller/products/" + id).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(status));
    }

    private void archived(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_ARCHIVED"));
    }

    @Test
    @DisplayName("Hide then publish again: HIDDEN, then ACTIVE with the first publication time unchanged")
    void hideThenPublishAgainKeepsFirstPublication() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(action(seller, id, "publish")).andExpect(status().isOk());

        mvc.perform(action(seller, id, "hide"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HIDDEN"));
        clock.advance(Duration.ofMinutes(1));
        mvc.perform(action(seller, id, "publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.firstPublishedAt").value(TestInfrastructure.NOW.toString()));
    }

    @Test
    @DisplayName("An archived Product refuses every write with CATALOG_PRODUCT_ARCHIVED, and still reads")
    void archivedProductRejectsEveryWrite() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        String option = createOption(mvc, seller, id, "Size", "S");
        mvc.perform(action(seller, id, "archive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        UUID variantId = UUID.fromString(JsonPath.read(
                mvc.perform(get("/api/v1/seller/products/" + id).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.variants[0].id"));

        archived(put("/api/v1/seller/products/" + id)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Áo","categoryId":"%s"}""".formatted(SeededCategories.LEAF)));
        archived(optionRequest(seller, id, optionBody("Colour", "Red")));
        archived(optionPut(seller, id, UUID.randomUUID(), optionPutBody("Size", "{\"value\":\"M\"}")));
        archived(optionDelete(seller, id, UUID.randomUUID()));
        archived(variantRequest(seller, id, variantBody(List.of(), "SKU-NEW", "100000", null, 1)));
        archived(variantPut(seller, id, variantId, variantPutBody("SKU-X", "100000", null, 9)));
        archived(variantDelete(seller, id, variantId));
        archived(action(seller, id, "publish"));
        archived(action(seller, id, "hide"));

        expectStatus(seller, id, "ARCHIVED");
        org.assertj.core.api.Assertions.assertThat(option).isNotBlank();
    }

    @Test
    @DisplayName("Hiding a hidden Product and archiving an archived one answer 200 unchanged")
    void repeatedHideAndArchiveAreNoOps() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);

        mvc.perform(action(seller, id, "hide"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HIDDEN"));
        mvc.perform(action(seller, id, "archive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mvc.perform(action(seller, id, "archive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    @DisplayName("While the Shop is deactivated the Seller can edit a Product and add a Variant but not publish it")
    void inactiveShopCanEditButNotPublish() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());

        mvc.perform(put("/api/v1/seller/products/" + id)
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Renamed","categoryId":"%s"}""".formatted(SeededCategories.LEAF)))
                .andExpect(status().isOk());
        UUID fresh = SellerSupport.createProduct(mvc, seller, "Fresh");
        mvc.perform(variantRequest(seller, fresh, variantBody(List.of(), "SKU-INACTIVE-" + fresh, "1000", null, 1)))
                .andExpect(status().isCreated());
        mvc.perform(action(seller, id, "publish"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_PUBLISHABLE"));
    }

    @Test
    @DisplayName("Deactivating and reactivating the Shop leaves an ACTIVE Product ACTIVE throughout")
    void shopDeactivationLeavesProductsActive() throws Exception {
        Tokens seller = seller();
        UUID id = publishable(seller);
        mvc.perform(action(seller, id, "publish")).andExpect(status().isOk());

        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());
        expectStatus(seller, id, "ACTIVE");
        mvc.perform(post("/api/v1/seller/shop/reactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());

        expectStatus(seller, id, "ACTIVE");
    }

    @Test
    @DisplayName("Another Shop's Product is 404 CATALOG_PRODUCT_NOT_FOUND for hide and archive")
    void otherShopsProductIs404() throws Exception {
        UUID id = publishable(seller());
        Tokens other = seller();

        for (String action : List.of("hide", "archive")) {
            mvc.perform(action(other, id, action))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        }
    }
}
