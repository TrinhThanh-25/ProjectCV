package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.add;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Creating, editing and reading the caller's Products (catalog-and-stock, ticket 02). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerProductIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final ImageUrls imageUrls;

    SellerProductIT(MockMvc mvc, JdbcTemplate jdbc, ImageUrls imageUrls) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.imageUrls = imageUrls;
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private static String body(
            @Nullable String name, @Nullable String description, @Nullable UUID category, List<?> imageIds) {
        String ids = imageIds.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(","));
        return """
                {"name":%s,"description":%s,"categoryId":%s,"imageIds":[%s]}""".formatted(json(name), json(description), json(category), ids);
    }

    private static String json(@Nullable Object value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    /** The caller's list still holds only the one Product, under its name: a refused write stored nothing. */
    private void onlyProductIsUnchanged(Tokens seller, UUID id, String name) throws Exception {
        mvc.perform(get("/api/v1/seller/products").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(read(seller, id)).andExpect(jsonPath("$.name").value(name));
    }

    private static MockHttpServletRequestBuilder create(Tokens caller, String body) {
        return post("/api/v1/seller/products")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder replace(Tokens caller, UUID id, String body) {
        return put("/api/v1/seller/products/" + id)
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder read(Tokens caller, UUID id) {
        return get("/api/v1/seller/products/" + id).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    @Test
    @DisplayName("A Seller creates a HIDDEN Product with 201, and reads the same body back")
    void createsHiddenProductAndReadsIt() throws Exception {
        // given
        Tokens seller = seller();
        UUID first = images.confirmedJpeg(seller);
        UUID second = images.confirmedJpeg(seller);

        // when
        String created = mvc.perform(create(
                        seller, body("  Áo thun  ", "  Cotton  ", SeededCategories.LEAF, List.of(first, second))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Áo thun"))
                .andExpect(jsonPath("$.description").value("Cotton"))
                .andExpect(jsonPath("$.categoryId").value(SeededCategories.LEAF.toString()))
                .andExpect(jsonPath("$.status").value("HIDDEN"))
                .andExpect(jsonPath("$.firstPublishedAt").value((Object) null))
                .andExpect(jsonPath("$.images.length()").value(2))
                .andExpect(jsonPath("$.images[0].id").value(first.toString()))
                .andExpect(jsonPath("$.images[0].urls.full")
                        .value(imageUrls.of(first).urls().full()))
                .andExpect(jsonPath("$.images[1].id").value(second.toString()))
                .andExpect(jsonPath("$.options.length()").value(0))
                .andExpect(jsonPath("$.variants.length()").value(0))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
        String read = mvc.perform(read(seller, id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(read).isEqualTo(created);
    }

    private String createdSlug(Tokens seller, String name) throws Exception {
        String created = mvc.perform(create(seller, body(name, null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(created, "$.slug");
    }

    @Test
    @DisplayName("A new Product gets its Slug from its name, and the list shows it too")
    void createGivesSlugFromName() throws Exception {
        Tokens seller = seller();
        String token = "q" + UUID.randomUUID().toString().replace("-", "");

        assertThat(createdSlug(seller, "Áo Thun " + token.toUpperCase(java.util.Locale.ROOT)))
                .isEqualTo("ao-thun-" + token);
        mvc.perform(get("/api/v1/seller/products").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.content[0].slug").value("ao-thun-" + token));
    }

    @Test
    @DisplayName("A second Product of the same name, even in another Shop, gets the next free suffix")
    void sameNameGetsNextSuffix() throws Exception {
        String token = "q" + UUID.randomUUID().toString().replace("-", "");

        assertThat(createdSlug(seller(), token)).isEqualTo(token);
        assertThat(createdSlug(seller(), token)).isEqualTo(token + "-2");
        assertThat(createdSlug(seller(), token)).isEqualTo(token + "-3");
    }

    @Test
    @DisplayName("A rename never changes the Slug")
    void renameKeepsSlug() throws Exception {
        Tokens seller = seller();
        String token = "q" + UUID.randomUUID().toString().replace("-", "");
        UUID id = UUID.fromString(JsonPath.read(
                mvc.perform(create(seller, body(token, null, SeededCategories.LEAF, List.of())))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id"));

        mvc.perform(replace(seller, id, body("Something else " + token, null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(token));
        mvc.perform(read(seller, id)).andExpect(jsonPath("$.slug").value(token));
    }

    @Test
    @DisplayName("A Category that does not exist or is not a leaf is refused with 422, on POST and PUT")
    void unknownOrNonLeafCategoryIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID existing = SellerSupport.createProduct(mvc, seller, "Existing");

        // when / then
        for (UUID category : List.of(UUID.randomUUID(), SeededCategories.ROOT)) {
            String body = body("Product", null, category, List.of());
            mvc.perform(create(seller, body))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("CATALOG_CATEGORY_NOT_USABLE"));
            mvc.perform(replace(seller, existing, body))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("CATALOG_CATEGORY_NOT_USABLE"));
        }
        onlyProductIsUnchanged(seller, existing, "Existing");
    }

    @Test
    @DisplayName("Invalid input is refused with 400 VALIDATION_FAILED at each boundary, on POST and PUT")
    void invalidInputIsRejectedAtEachBoundary() throws Exception {
        // given
        Tokens seller = seller();
        UUID existing = SellerSupport.createProduct(mvc, seller, "Existing");
        UUID image = UUID.randomUUID();
        List<UUID> ten = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ten.add(UUID.randomUUID());
        }
        List<String> invalid = List.of(
                body(null, null, SeededCategories.LEAF, List.of()),
                body("   ", null, SeededCategories.LEAF, List.of()),
                body("x".repeat(201), null, SeededCategories.LEAF, List.of()),
                body("Product", "d".repeat(5001), SeededCategories.LEAF, List.of()),
                body("Product", null, null, List.of()),
                body("Product", null, SeededCategories.LEAF, ten),
                body("Product", null, SeededCategories.LEAF, List.of(image, image)));

        // when / then
        for (String body : invalid) {
            mvc.perform(create(seller, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
            mvc.perform(replace(seller, existing, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        onlyProductIsUnchanged(seller, existing, "Existing");
        // the limits themselves are allowed
        mvc.perform(create(seller, body("x".repeat(200), "d".repeat(5000), SeededCategories.LEAF, List.of())))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("An Image that is another User's, PENDING or unknown is refused with 422, on POST and PUT")
    void unusableImageIs422() throws Exception {
        // given
        Tokens seller = seller();
        Tokens other = seller();
        UUID existing = SellerSupport.createProduct(mvc, seller, "Existing");
        UUID mine = images.confirmedJpeg(seller);

        // when / then
        for (UUID unusable : List.of(images.confirmedJpeg(other), images.pendingJpeg(seller), UUID.randomUUID())) {
            String body = body("Product", null, SeededCategories.LEAF, List.of(mine, unusable));
            mvc.perform(create(seller, body))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
            mvc.perform(replace(seller, existing, body))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
        }
        mvc.perform(read(seller, existing))
                .andExpect(jsonPath("$.images.length()").value(0));
    }

    @Test
    @DisplayName("PUT replaces name, description, Category and Images as a whole, and clears what it omits")
    void putReplacesEditableFields() throws Exception {
        // given
        Tokens seller = seller();
        UUID a = images.confirmedJpeg(seller);
        UUID b = images.confirmedJpeg(seller);
        UUID c = images.confirmedJpeg(seller);
        String created = mvc.perform(create(seller, body("Old", "Old text", SeededCategories.LEAF, List.of(a, b))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(created, "$.id"));

        // when: reordered, one dropped, one added
        mvc.perform(replace(seller, id, body("New", "New text", SeededCategories.OTHER_LEAF, List.of(b, c, a))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"))
                .andExpect(jsonPath("$.description").value("New text"))
                .andExpect(jsonPath("$.categoryId").value(SeededCategories.OTHER_LEAF.toString()))
                .andExpect(jsonPath("$.status").value("HIDDEN"))
                .andExpect(jsonPath("$.images.length()").value(3))
                .andExpect(jsonPath("$.images[0].id").value(b.toString()))
                .andExpect(jsonPath("$.images[1].id").value(c.toString()))
                .andExpect(jsonPath("$.images[2].id").value(a.toString()));
        mvc.perform(read(seller, id))
                .andExpect(jsonPath("$.images.length()").value(3))
                .andExpect(jsonPath("$.images[0].id").value(b.toString()))
                .andExpect(jsonPath("$.images[1].id").value(c.toString()))
                .andExpect(jsonPath("$.images[2].id").value(a.toString()));

        // when: description and imageIds omitted
        mvc.perform(replace(seller, id, """
                        {"name":"Bare","categoryId":"%s"}""".formatted(SeededCategories.LEAF)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value((Object) null))
                .andExpect(jsonPath("$.images.length()").value(0));

        // then
        mvc.perform(read(seller, id))
                .andExpect(jsonPath("$.name").value("Bare"))
                .andExpect(jsonPath("$.images.length()").value(0))
                .andExpect(jsonPath("$.createdAt").value(JsonPath.<String>read(created, "$.createdAt")));
    }

    @Test
    @DisplayName("Another Shop's Product is 404 CATALOG_PRODUCT_NOT_FOUND on read and edit, and stays unchanged")
    void otherShopsProductIs404() throws Exception {
        // given
        Tokens owner = seller();
        Tokens other = seller();
        UUID id = SellerSupport.createProduct(mvc, owner, "Mine");

        // when / then
        mvc.perform(read(other, id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(replace(other, id, body("Stolen", null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(read(other, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(read(owner, id)).andExpect(jsonPath("$.name").value("Mine"));
    }

    @Test
    @DisplayName("A Seller with no Shop gets 404 SHOP_NOT_FOUND, including on the list")
    void sellerWithoutShopGetsShopNotFound() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());

        // when / then
        mvc.perform(create(seller, body("Product", null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(read(seller, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(replace(seller, UUID.randomUUID(), body("Product", null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(get("/api/v1/seller/products").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
    }

    @Test
    @DisplayName("A verified User who is not a Seller gets 403 on every Product endpoint")
    void buyerWithoutSellerIs403() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        UUID id = UUID.randomUUID();

        // when / then
        mvc.perform(create(buyer, body("Product", null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/seller/products").header(HttpHeaders.AUTHORIZATION, buyer.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(read(buyer, id)).andExpect(status().isForbidden());
        mvc.perform(replace(buyer, id, body("Product", null, SeededCategories.LEAF, List.of())))
                .andExpect(status().isForbidden());
        UUID child = UUID.randomUUID();
        List<MockHttpServletRequestBuilder> rest = List.of(
                post("/api/v1/seller/products/" + id + "/publish").header(HttpHeaders.AUTHORIZATION, buyer.bearer()),
                post("/api/v1/seller/products/" + id + "/hide").header(HttpHeaders.AUTHORIZATION, buyer.bearer()),
                post("/api/v1/seller/products/" + id + "/archive").header(HttpHeaders.AUTHORIZATION, buyer.bearer()),
                optionRequest(buyer, id, optionBody("Colour", "Red")),
                optionPut(buyer, id, child, optionPutBody("Colour", add("Red"))),
                optionDelete(buyer, id, child),
                variantRequest(buyer, id, variantBody(List.of(), "SKU-1", "1000", null, 1)),
                variantPut(buyer, id, child, variantPutBody("SKU-1", "1000", null, 1)),
                variantDelete(buyer, id, child));
        for (MockHttpServletRequestBuilder request : rest) {
            mvc.perform(request).andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("Reading a Product runs the same number of queries whatever its number of Images")
    void detailRunsConstantQueries() throws Exception {
        // given
        Tokens seller = seller();
        UUID none = SellerSupport.createProduct(mvc, seller, "None");
        List<UUID> five = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            five.add(images.confirmedJpeg(seller));
        }
        UUID many = UUID.fromString(JsonPath.read(
                mvc.perform(create(seller, body("Many", null, SeededCategories.LEAF, five)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id"));

        // when
        int forNone = QueryCounter.count(() -> mvc.perform(read(seller, none)).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(read(seller, many))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(5)));

        // then
        assertThat(forMany).isEqualTo(forNone);
    }

    @Test
    @DisplayName("Reading a Product runs the same number of queries whatever its number of Options and Variants")
    void detailRunsConstantQueriesWithVariants() throws Exception {
        // given
        Tokens seller = seller();
        UUID none = SellerSupport.createProduct(mvc, seller, "None");
        UUID many = SellerSupport.createProduct(mvc, seller, "Many");
        List<UUID> colour = com.trinhthanh.marketplace.testsupport.CatalogSupport.valueIds(
                com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption(
                        mvc, seller, many, "Colour", "a", "b", "c", "d", "e"));
        List<UUID> size = com.trinhthanh.marketplace.testsupport.CatalogSupport.valueIds(
                com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption(
                        mvc, seller, many, "Size", "S", "M"));
        int made = 0;
        for (UUID c : colour) {
            for (UUID s : size) {
                mvc.perform(com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest(
                                seller,
                                many,
                                com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody(
                                        List.of(c, s), "S" + made++, "1000", images.confirmedJpeg(seller), 3)))
                        .andExpect(status().isCreated());
            }
        }
        UUID simple = SellerSupport.createProduct(mvc, seller, "Simple");
        com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant(mvc, seller, simple, "ONE", 1);

        // when
        int forNone = QueryCounter.count(() -> mvc.perform(read(seller, none)).andExpect(status().isOk()));
        int forSimple =
                QueryCounter.count(() -> mvc.perform(read(seller, simple)).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(read(seller, many))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(10))
                .andExpect(jsonPath("$.options.length()").value(2)));

        // then
        assertThat(forMany).isEqualTo(forSimple);
        assertThat(forSimple).isGreaterThanOrEqualTo(forNone);
    }
}
