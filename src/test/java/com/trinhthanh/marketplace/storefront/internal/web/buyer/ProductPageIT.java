package com.trinhthanh.marketplace.storefront.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.StorefrontSupport.awaitPage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.StorefrontSupport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The public Product page (storefront-browse, ticket 02, stories 3-6). Pages are eventually consistent: tests wait. */
@IntegrationTest
@AutoConfigureMockMvc
class ProductPageIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final JdbcTemplate jdbc;

    ProductPageIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private String deactivateOrReactivate(Tokens seller, String action) throws Exception {
        return mvc.perform(post("/api/v1/seller/shop/" + action).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName(
            "Story 3: an anonymous request to a published Product's Slug shows its name, Images, Category path, Variants and Shop")
    void publishedProductIsShown() throws Exception {
        // given
        Tokens seller = seller();

        // when
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo thun");
        String body = awaitPage(mvc, slug, 200);

        // then
        assertThat(slug).isEqualTo("ao-thun");
        assertThat(JsonPath.<String>read(body, "$.name")).isEqualTo("Áo thun");
        assertThat(JsonPath.<String>read(body, "$.description")).isEqualTo("A description");
        assertThat(JsonPath.<List<?>>read(body, "$.images")).hasSize(1);
        assertThat(JsonPath.<List<String>>read(body, "$.categoryPath")).endsWith(SeededCategories.LEAF.toString());
        assertThat(JsonPath.<List<?>>read(body, "$.variants")).hasSize(1);
        assertThat(JsonPath.<String>read(body, "$.minPrice.amount")).isEqualTo("100000");
        assertThat(JsonPath.<String>read(body, "$.maxPrice.amount")).isEqualTo("100000");
        assertThat(JsonPath.<String>read(body, "$.shop.slug")).isNotBlank();
    }

    @Test
    @DisplayName("Story 4: a hidden Product answers 404 STOREFRONT_PRODUCT_NOT_FOUND")
    void hiddenProductIs404() throws Exception {
        Tokens seller = seller();
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo hidden");
        awaitPage(mvc, slug, 200);
        UUID id = productIdOf(slug);

        StorefrontSupport.hide(mvc, seller, id);

        assertThat(JsonPath.<String>read(awaitPage(mvc, slug, 404), "$.code"))
                .isEqualTo("STOREFRONT_PRODUCT_NOT_FOUND");
    }

    @Test
    @DisplayName("Story 4: an archived Product answers 404")
    void archivedProductIs404() throws Exception {
        Tokens seller = seller();
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo archived");
        awaitPage(mvc, slug, 200);

        mvc.perform(post("/api/v1/seller/products/" + productIdOf(slug) + "/archive")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer()));

        awaitPage(mvc, slug, 404);
    }

    @Test
    @DisplayName("Story 4: an unknown Slug answers 404")
    void unknownSlugIs404() throws Exception {
        assertThat(JsonPath.<String>read(awaitPage(mvc, "no-such-product", 404), "$.code"))
                .isEqualTo("STOREFRONT_PRODUCT_NOT_FOUND");
    }

    @Test
    @DisplayName("NFR 2: a hidden Product's 404 and an unknown Slug's 404 have the same status, code, title and detail")
    void unknownAndHiddenAnswerAlike() throws Exception {
        Tokens seller = seller();
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo alike");
        awaitPage(mvc, slug, 200);
        StorefrontSupport.hide(mvc, seller, productIdOf(slug));

        String hidden = awaitPage(mvc, slug, 404);
        String unknown = awaitPage(mvc, "no-such-product", 404);

        for (String field : List.of("$.status", "$.code", "$.title", "$.detail")) {
            assertThat(JsonPath.<Object>read(hidden, field)).isEqualTo(JsonPath.<Object>read(unknown, field));
        }
    }

    @Test
    @DisplayName("Story 5: a deactivated Shop hides its Products, and reactivating shows them again")
    void deactivatedShopHidesItsProducts() throws Exception {
        Tokens seller = seller();
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo shop");
        awaitPage(mvc, slug, 200);

        deactivateOrReactivate(seller, "deactivate");
        awaitPage(mvc, slug, 404);

        deactivateOrReactivate(seller, "reactivate");
        awaitPage(mvc, slug, 200);
    }

    @Test
    @DisplayName("Story 6: a rename, a new price, a new Variant and a new Image order show on the page")
    void sellerEditsAreShown() throws Exception {
        // given a published Product with Options and two Images
        Tokens seller = seller();
        UUID first = images.confirmedJpeg(seller);
        UUID second = images.confirmedJpeg(seller);
        String created = StorefrontSupport.createProductBody(mvc, seller, "Áo edit", List.of(first, second));
        UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
        String slug = JsonPath.read(created, "$.slug");
        String option = CatalogSupport.createOption(mvc, seller, id, "Size", "S", "M");
        List<UUID> values = CatalogSupport.valueIds(option);
        String variant = mvc.perform(CatalogSupport.variantRequest(
                        seller,
                        id,
                        CatalogSupport.variantBody(List.of(values.get(0)), "SKU-S-" + id, "100000", null, 5)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID variantId = UUID.fromString(JsonPath.read(variant, "$.id"));
        StorefrontSupport.publish(mvc, seller, id);
        String before = awaitPage(mvc, slug, 200);
        assertThat(JsonPath.<List<String>>read(before, "$.images[*].id"))
                .containsExactly(first.toString(), second.toString());

        // when the Seller edits it
        StorefrontSupport.rename(mvc, seller, id, "Áo renamed", List.of(second, first));
        mvc.perform(CatalogSupport.variantPut(
                seller, id, variantId, CatalogSupport.variantPutBody("SKU-S-" + id, "150000", null, 5)));
        mvc.perform(CatalogSupport.variantRequest(
                seller, id, CatalogSupport.variantBody(List.of(values.get(1)), "SKU-M-" + id, "300000", null, 5)));

        // then the page shows all of it, and the Slug did not change
        org.awaitility.Awaitility.await()
                .atMost(java.time.Duration.ofSeconds(5))
                .untilAsserted(() -> {
                    String body = mvc.perform(get("/api/v1/products/" + slug))
                            .andReturn()
                            .getResponse()
                            .getContentAsString();
                    assertThat(JsonPath.<String>read(body, "$.name")).isEqualTo("Áo renamed");
                    assertThat(JsonPath.<List<String>>read(body, "$.images[*].id"))
                            .containsExactly(second.toString(), first.toString());
                    assertThat(JsonPath.<List<?>>read(body, "$.variants")).hasSize(2);
                    assertThat(JsonPath.<String>read(body, "$.minPrice.amount")).isEqualTo("150000");
                    assertThat(JsonPath.<String>read(body, "$.maxPrice.amount")).isEqualTo("300000");
                    assertThat(JsonPath.<List<String>>read(body, "$.options[0].values[*].value"))
                            .containsExactly("S", "M");
                });
    }

    @Test
    @DisplayName("NFR 3: the response holds only the public fields, with no Seller, SKU, quantity or status")
    void responseHasNoPrivateFields() throws Exception {
        Tokens seller = seller();
        String slug = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo fields");

        String body = awaitPage(mvc, slug, 200);

        assertThat(JsonPath.<Map<String, Object>>read(body, "$").keySet())
                .containsExactlyInAnyOrder(
                        "id",
                        "slug",
                        "name",
                        "description",
                        "images",
                        "categoryPath",
                        "options",
                        "variants",
                        "minPrice",
                        "maxPrice",
                        "shop",
                        "rating",
                        "reviewCount");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.variants[0]").keySet())
                .containsExactlyInAnyOrder("id", "optionValueIds", "price", "image", "available", "inStock");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.shop").keySet())
                .containsExactlyInAnyOrder("id", "slug", "name", "logo");
    }

    @Test
    @DisplayName("NFR 7: the page runs the same number of queries for one Variant and for three")
    void queryCountIsFixed() throws Exception {
        Tokens seller = seller();
        String small = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo small");
        UUID id = UUID.fromString(JsonPath.read(
                StorefrontSupport.createProductBody(mvc, seller, "Áo large", List.of(images.confirmedJpeg(seller))),
                "$.id"));
        String option = CatalogSupport.createOption(mvc, seller, id, "Size", "S", "M", "L");
        for (UUID value : CatalogSupport.valueIds(option)) {
            mvc.perform(CatalogSupport.variantRequest(
                    seller, id, CatalogSupport.variantBody(List.of(value), "SKU-" + value, "100000", null, 5)));
        }
        StorefrontSupport.publish(mvc, seller, id);
        awaitPage(mvc, small, 200);
        awaitPage(mvc, "ao-large", 200);

        int one = QueryCounter.count(() -> mvc.perform(get("/api/v1/products/" + small)));
        int three = QueryCounter.count(() -> mvc.perform(get("/api/v1/products/ao-large")));

        assertThat(three).isEqualTo(one);
    }

    private UUID productIdOf(String slug) {
        return jdbc.queryForList("select id from products where slug = ?", UUID.class, slug)
                .getFirst();
    }
}
