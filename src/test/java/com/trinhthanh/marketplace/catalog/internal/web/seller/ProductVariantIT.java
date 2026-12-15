package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.valueIds;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Creating and replacing Variants (catalog-and-stock, ticket 03, stories 14–17, 19, 20). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductVariantIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;
    private final ImageUrls imageUrls;

    ProductVariantIT(MockMvc mvc, JdbcTemplate jdbc, ImageUrls imageUrls) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.imageUrls = imageUrls;
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private static MockHttpServletRequestBuilder read(Tokens seller, UUID product) {
        return get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    @Test
    @DisplayName(
            "A Variant with one value per Option, an own Image and On-hand 5 is 201, shown in the detail, with a stocks row")
    void createsVariantWithStock() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        List<UUID> colour = valueIds(createOption(mvc, seller, product, "Colour", "Red", "Blue"));
        List<UUID> size = valueIds(createOption(mvc, seller, product, "Size", "S", "M"));
        UUID image = images.confirmedJpeg(seller);

        // when
        String created = mvc.perform(variantRequest(
                        seller, product, variantBody(List.of(colour.get(1), size.get(0)), "SKU-1", "125000", image, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-1"))
                .andExpect(jsonPath("$.price.amount").value("125000"))
                .andExpect(jsonPath("$.price.currency").value("VND"))
                .andExpect(jsonPath("$.image.id").value(image.toString()))
                .andExpect(jsonPath("$.onHand").value(5))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String variant = JsonPath.read(created, "$.id");

        // then
        mvc.perform(read(seller, product))
                .andExpect(jsonPath("$.variants.length()").value(1))
                .andExpect(jsonPath("$.variants[0].id").value(variant))
                .andExpect(jsonPath("$.variants[0].onHand").value(5))
                .andExpect(jsonPath("$.variants[0].image.urls.full")
                        .value(imageUrls.of(image).urls().full()))
                .andExpect(jsonPath("$.variants[0].optionValueIds.length()").value(2));
        Map<String, @Nullable Object> stock = jdbc.queryForMap(
                "select available, reserved from stocks where variant_id = ?", UUID.fromString(variant));
        assertThat(stock).containsEntry("available", 5).containsEntry("reserved", 0);
    }

    @Test
    @DisplayName("Without onHand the Variant has 0, and without an Image its image is null")
    void defaultsOnHandToZero() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");

        // when
        mvc.perform(variantRequest(seller, product, variantBody(List.of(), "SKU-1", "1000", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.onHand").value(0))
                .andExpect(jsonPath("$.image").value((Object) null));

        // then
        mvc.perform(read(seller, product))
                .andExpect(jsonPath("$.variants[0].onHand").value(0));
    }

    @Test
    @DisplayName(
            "An Image that is another User's, PENDING or unknown is 422 MEDIA_IMAGE_NOT_USABLE, and nothing is stored")
    void unusableVariantImageIs422() throws Exception {
        // given
        Tokens seller = seller();
        Tokens other = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID foreign = images.confirmedJpeg(other);

        // when / then
        for (UUID image : List.of(foreign, images.pendingJpeg(seller), UUID.randomUUID())) {
            mvc.perform(variantRequest(seller, product, variantBody(List.of(), "SKU-1", "1000", image, 1)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
        }
        assertThat(jdbc.queryForObject("select count(*) from variants", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from stocks", Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("A Product with no Options has one Variant, and a second is 409 CATALOG_COMBINATION_TAKEN")
    void productWithoutOptionsHasOneVariant() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");

        // when / then
        mvc.perform(variantRequest(seller, product, variantBody(List.of(), "SKU-1", "1000", null, null)))
                .andExpect(status().isCreated());
        mvc.perform(variantRequest(seller, product, variantBody(List.of(), "SKU-2", "1000", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_COMBINATION_TAKEN"));
    }

    @Test
    @DisplayName(
            "A missing value, two values of one Option or another Product's value is 422 CATALOG_COMBINATION_INVALID")
    void invalidCombinationIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID otherProduct = SellerSupport.createProduct(mvc, seller, "Quần");
        List<UUID> colour = valueIds(createOption(mvc, seller, product, "Colour", "Red", "Blue"));
        List<UUID> size = valueIds(createOption(mvc, seller, product, "Size", "S"));
        List<UUID> foreign = valueIds(createOption(mvc, seller, otherProduct, "Colour", "Red"));

        // when / then
        for (List<UUID> picked : List.of(
                List.of(colour.get(0)),
                List.of(colour.get(0), colour.get(1), size.get(0)),
                List.of(colour.get(0), foreign.get(0)),
                List.<UUID>of(),
                List.of(colour.get(0), size.get(0), UUID.randomUUID()))) {
            mvc.perform(variantRequest(seller, product, variantBody(picked, "SKU-1", "1000", null, null)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("CATALOG_COMBINATION_INVALID"));
        }
        assertThat(jdbc.queryForObject("select count(*) from variants", Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("A combination another Variant already has is 409 CATALOG_COMBINATION_TAKEN")
    void repeatedCombinationIs409() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        List<UUID> colour = valueIds(createOption(mvc, seller, product, "Colour", "Red", "Blue"));
        mvc.perform(variantRequest(seller, product, variantBody(List.of(colour.get(0)), "SKU-1", "1000", null, null)))
                .andExpect(status().isCreated());

        // when / then
        mvc.perform(variantRequest(seller, product, variantBody(List.of(colour.get(0)), "SKU-2", "1000", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_COMBINATION_TAKEN"));
        mvc.perform(variantRequest(seller, product, variantBody(List.of(colour.get(1)), "SKU-2", "1000", null, null)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("A SKU used in the Shop, in another case, is 409 CATALOG_SKU_TAKEN, even on another Product")
    void skuTakenInShopIgnoringCase() throws Exception {
        // given
        Tokens seller = seller();
        UUID first = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID second = SellerSupport.createProduct(mvc, seller, "Quần");
        createSimpleVariant(mvc, seller, first, "Sku-Abc", 1);

        // when / then
        mvc.perform(variantRequest(seller, second, variantBody(List.of(), "sku-ABC", "1000", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_SKU_TAKEN"));
        assertThat(jdbc.queryForObject("select count(*) from stocks", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("The same SKU in another Seller's Shop is allowed")
    void sameSkuInAnotherShopIsAllowed() throws Exception {
        // given
        Tokens seller = seller();
        Tokens other = seller();
        createSimpleVariant(mvc, seller, SellerSupport.createProduct(mvc, seller, "Áo"), "SKU-1", 1);

        // when / then
        mvc.perform(variantRequest(
                        other,
                        SellerSupport.createProduct(mvc, other, "Áo"),
                        variantBody(List.of(), "SKU-1", "1000", null, null)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("The 101st Variant is 422 CATALOG_LIMIT_EXCEEDED")
    void hundredAndFirstVariantIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String[] values = new String[20];
        for (int i = 0; i < values.length; i++) {
            values[i] = "v" + i;
        }
        List<UUID> first = valueIds(createOption(mvc, seller, product, "One", values));
        List<UUID> second = valueIds(createOption(mvc, seller, product, "Two", "a", "b", "c", "d", "e", "f"));
        int made = 0;
        for (UUID a : first) {
            for (UUID b : second) {
                if (made < 100) {
                    mvc.perform(variantRequest(
                                    seller, product, variantBody(List.of(a, b), "S" + made, "1000", null, null)))
                            .andExpect(status().isCreated());
                    made++;
                }
            }
        }

        // when / then
        mvc.perform(variantRequest(
                        seller,
                        product,
                        variantBody(List.of(first.get(19), second.get(5)), "S101", "1000", null, null)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATALOG_LIMIT_EXCEEDED"));
    }

    @Test
    @DisplayName("PUT replaces the SKU, the price and the Image, and keeps the combination")
    void putReplacesSkuPriceAndImage() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        List<UUID> colour = valueIds(createOption(mvc, seller, product, "Colour", "Red"));
        UUID image = images.confirmedJpeg(seller);
        String created = mvc.perform(
                        variantRequest(seller, product, variantBody(List.of(colour.get(0)), "OLD", "1000", image, 3)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String variant = JsonPath.read(created, "$.id");

        // when
        mvc.perform(variantPut(seller, product, variant, variantPutBody("NEW", "2500", null, 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("NEW"));

        // then
        mvc.perform(read(seller, product))
                .andExpect(jsonPath("$.variants[0].sku").value("NEW"))
                .andExpect(jsonPath("$.variants[0].price.amount").value("2500"))
                .andExpect(jsonPath("$.variants[0].image").value((Object) null))
                .andExpect(jsonPath("$.variants[0].onHand").value(3))
                .andExpect(jsonPath("$.variants[0].optionValueIds[0]")
                        .value(colour.get(0).toString()));
    }

    @Test
    @DisplayName("PUT with another Variant's SKU is 409 CATALOG_SKU_TAKEN and with its own SKU unchanged is 200")
    void putSkuClash() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID mine = createSimpleVariant(mvc, seller, product, "MINE", 1);
        createSimpleVariant(mvc, seller, SellerSupport.createProduct(mvc, seller, "Quần"), "TAKEN", 1);

        // when / then
        mvc.perform(variantPut(seller, product, mine, variantPutBody("taken", "1000", null, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATALOG_SKU_TAKEN"));
        mvc.perform(variantPut(seller, product, mine, variantPutBody("mine", "1000", null, 1)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Each boundary of a Variant is refused on POST and PUT, and nothing is stored")
    void invalidInputIsRejectedAtEachBoundary() throws Exception {
        // given
        Tokens seller = seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 1);
        UUID empty = SellerSupport.createProduct(mvc, seller, "Quần");

        // when / then
        for (String[] bad : new String[][] {
            {"  ", "1000", "1", "VALIDATION_FAILED"},
            {"x".repeat(65), "1000", "1", "VALIDATION_FAILED"},
            {"OK", "0", "1", "VALIDATION_FAILED"},
            {"OK", "1000", "1000001", "VALIDATION_FAILED"},
            {"OK", "1000", "-1", "VALIDATION_FAILED"},
            {"OK", "10.5", "1", "MALFORMED_REQUEST"}
        }) {
            mvc.perform(variantRequest(
                            seller, empty, variantBody(List.of(), bad[0], bad[1], null, Integer.parseInt(bad[2]))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(bad[3]));
            mvc.perform(variantPut(
                            seller, product, variant, variantPutBody(bad[0], bad[1], null, Integer.parseInt(bad[2]))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(bad[3]));
        }
        mvc.perform(variantPut(
                        seller,
                        product,
                        variant,
                        "{\"sku\":\"OK\",\"price\":{\"amount\":\"1000\",\"currency\":\"VND\"}}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from variants", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select sku from variants", String.class))
                .isEqualTo("SKU-1");
    }

    @Test
    @DisplayName("Another Shop's Product is 404 on Variant create and PUT, and a Variant of another Product is 404 too")
    void otherShopsVariantIs404() throws Exception {
        // given
        Tokens owner = seller();
        Tokens other = seller();
        UUID product = SellerSupport.createProduct(mvc, owner, "Mine");
        UUID sibling = SellerSupport.createProduct(mvc, owner, "Sibling");
        UUID variant = createSimpleVariant(mvc, owner, product, "SKU-1", 1);

        // when / then
        mvc.perform(variantRequest(other, product, variantBody(List.of(), "X", "1000", null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(variantPut(other, product, variant, variantPutBody("X", "1000", null, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(variantPut(owner, sibling, variant, variantPutBody("X", "1000", null, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        mvc.perform(variantPut(owner, product, UUID.randomUUID(), variantPutBody("X", "1000", null, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_PRODUCT_NOT_FOUND"));
        assertThat(jdbc.queryForObject("select sku from variants", String.class))
                .isEqualTo("SKU-1");
    }
}
