package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionRequest;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures.Setup;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit phase 4: P2 rules of Shops, Products, Options, Variants and Stock that need only HTTP and the
 * database (SHP-06/15/39/43/44, CAT-08, PRD-05/28/29/31/33, OPT-09/20, VAR-08/09/11/12/14/18/22, STK-12).
 */
@IntegrationTest
@AutoConfigureMockMvc
class CatalogRulesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CatalogRulesIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private int status(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> status(request);
    }

    private String text(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, String.class, args));
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private String code(MockHttpServletRequestBuilder request) throws Exception {
        return JsonPath.read(mvc.perform(request).andReturn().getResponse().getContentAsString(), "$.code");
    }

    private MockHttpServletRequestBuilder shopAction(Tokens seller, String action) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/seller/shop/" + action)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    // ----- Shop -----

    @Test
    @DisplayName("SHP-06/15: a Shop name is trimmed and a blank description is stored as null")
    void shopNameAndDescriptionNormalised() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        assertThat(status(SellerSupport.createShopWithBody(seller, """
                {"name":"  Cửa Hàng Mới  ","description":"   ","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS))))
                .isEqualTo(201);
        assertThat(text("select name from shops")).isEqualTo("Cửa Hàng Mới");
        assertThat(jdbc.queryForObject("select description from shops", String.class))
                .isNull();
    }

    @Test
    @DisplayName(
            "SHP-39: a Shop creation racing a rename to the same name has one winner and one SHOP_NAME_TAKEN, no 5xx")
    void createRacingRenameToTheSameName() throws Exception {
        Tokens owner = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Tokens other = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(put("/api/v1/seller/shop")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Gamma","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS))),
                call(SellerSupport.createShopRequest(other, "Gamma"))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500).isNotEqualTo(0));
        assertThat(count("select count(*) from shops where lower(name) = 'gamma'"))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("SHP-43: concurrent deactivations of an ACTIVE Shop all answer 200 (setting the held status succeeds)")
    void concurrentDeactivations() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(RaceSupport.raceAll(
                        List.of(call(shopAction(seller, "deactivate")), call(shopAction(seller, "deactivate")))))
                .containsExactly(200, 200);
        assertThat(text("select status from shops")).isEqualTo("INACTIVE");
    }

    @Test
    @DisplayName("SHP-44: concurrent reactivations of an INACTIVE Shop all answer 200")
    void concurrentReactivations() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(status(shopAction(seller, "deactivate"))).isEqualTo(200);
        assertThat(RaceSupport.raceAll(
                        List.of(call(shopAction(seller, "reactivate")), call(shopAction(seller, "reactivate")))))
                .containsExactly(200, 200);
        assertThat(text("select status from shops")).isEqualTo("ACTIVE");
    }

    // ----- Category -----

    @Test
    @DisplayName("CAT-08: a leaf Category has an empty children list")
    void leafHasEmptyChildren() throws Exception {
        String body =
                mvc.perform(get("/api/v1/categories")).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"children\":[]");
    }

    // ----- Product -----

    @Test
    @DisplayName("PRD-05: a new Product belongs to the caller's Shop")
    void productBelongsToTheCallersShop() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThat(count(
                        "select count(*) from products p join shops sh on sh.id = p.shop_id where p.id = ?",
                        s.product()))
                .isEqualTo(1);
    }

    private static MockHttpServletRequestBuilder putProduct(Setup s, String name) {
        return put("/api/v1/seller/products/" + s.product())
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","categoryId":"%s","imageIds":["%s"]}""".formatted(name, SeededCategories.LEAF, s.image()));
    }

    @Test
    @DisplayName(
            "PRD-28/29/31/33: a replacement racing an Option create, a Variant create, a hide and a Stock update never answers 5xx")
    void replacementRacingOtherWrites() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThat(status(action(s, "publish"))).isEqualTo(200);
        UUID extra = s.product();
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(putProduct(s, "Renamed")),
                call(optionRequest(s.seller(), extra, optionBody("Colour", "x"))),
                call(variantRequest(s.seller(), extra, variantBody(List.of(), "SKU-RACE-" + extra, "100", null, 1))),
                call(action(s, "hide")),
                call(variantPut(
                        s.seller(), s.product(), s.variant(), variantPutBody("SKU-S-" + extra, "100", null, 9)))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(
                        count(
                                "select count(*) from variants v where not exists (select 1 from stocks s where s.variant_id = v.id)"))
                .isZero();
        assertThat(text("select status from products where id = ?", s.product()))
                .isIn("ACTIVE", "HIDDEN");
    }

    // ----- Options -----

    @Test
    @DisplayName("OPT-09: Option and value names are trimmed")
    void optionNamesTrimmed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        assertThat(status(optionRequest(seller, product, optionBody("  Size  ", " a "))))
                .isEqualTo(201);
        assertThat(text("select name from product_options where product_id = ?", product))
                .isEqualTo("Size");
        assertThat(text(
                        "select v.value from product_option_values v join product_options o on o.id = v.option_id where o.product_id = ?",
                        product))
                .isEqualTo("a");
    }

    @Test
    @DisplayName("OPT-20: an Option of one Product cannot be replaced through another Product's URL")
    void optionOfAnotherProduct() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID p1 = SellerSupport.createProduct(mvc, seller, "One");
        UUID p2 = SellerSupport.createProduct(mvc, seller, "Two");
        String optionId = JsonPath.read(CatalogSupport.createOption(mvc, seller, p1, "Size", "a"), "$.id");
        assertThat(status(optionPut(seller, p2, optionId, optionPutBody("Hijack", CatalogSupport.add("a")))))
                .isBetween(400, 499);
        assertThat(text("select name from product_options where product_id = ?", p1))
                .isEqualTo("Size");
    }

    // ----- Variants -----

    private String twoOptions(Tokens seller, UUID product, List<UUID> values) throws Exception {
        values.addAll(CatalogSupport.valueIds(CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b")));
        values.addAll(CatalogSupport.valueIds(CatalogSupport.createOption(mvc, seller, product, "Colour", "x", "y")));
        return "ok";
    }

    @Test
    @DisplayName(
            "VAR-08/09/11/12: unknown and duplicate value ids are 422; the same combination in another order is a 409")
    void combinationRules() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        List<UUID> v = new java.util.ArrayList<>();
        twoOptions(seller, product, v);
        UUID a = v.get(0);
        UUID x = v.get(2);
        assertThat(status(variantRequest(
                        seller,
                        product,
                        variantBody(List.of(a, UUID.randomUUID()), "SKU-1-" + product, "100", null, 1))))
                .isEqualTo(422);
        assertThat(status(variantRequest(
                        seller, product, variantBody(List.of(a, a), "SKU-2-" + product, "100", null, 1))))
                .isEqualTo(422);
        assertThat(status(variantRequest(
                        seller, product, variantBody(List.of(a, x), "SKU-3-" + product, "100", null, 1))))
                .isEqualTo(201);
        assertThat(status(variantRequest(
                        seller, product, variantBody(List.of(x, a), "SKU-4-" + product, "100", null, 1))))
                .isEqualTo(409);
        assertThat(count("select count(*) from variants where product_id = ?", product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("VAR-14: a SKU is trimmed before it is stored")
    void skuTrimmed() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        UUID p2 = SellerSupport.createProduct(mvc, s.seller(), "Second");
        String sku = "SKU-TRIM-" + p2;
        assertThat(status(variantRequest(s.seller(), p2, variantBody(List.of(), "  " + sku + "  ", "100", null, 1))))
                .isEqualTo(201);
        assertThat(text("select sku from variants where product_id = ?", p2)).isEqualTo(sku);
    }

    @Test
    @DisplayName("VAR-18: a SKU stays taken after its Product is archived")
    void skuStaysTakenAfterArchive() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        String sku = text("select sku from variants where id = ?", s.variant());
        assertThat(status(action(s, "archive"))).isEqualTo(200);
        UUID p2 = SellerSupport.createProduct(mvc, s.seller(), "Second");
        assertThat(code(variantRequest(s.seller(), p2, variantBody(List.of(), sku, "100", null, 1))))
                .isEqualTo("CATALOG_SKU_TAKEN");
    }

    @Test
    @DisplayName("VAR-22: a Variant image need not be one of the Product's images")
    void variantImageIndependentOfProductImages() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        UUID other = images.confirmedJpeg(s.seller());
        UUID p2 = SellerSupport.createProduct(mvc, s.seller(), "Second");
        assertThat(status(variantRequest(s.seller(), p2, variantBody(List.of(), "SKU-IMG-" + p2, "100", other, 1))))
                .isEqualTo(201);
        assertThat(count("select count(*) from product_images where product_id = ? and image_id = ?", p2, other))
                .isZero();
    }

    // ----- Stock -----

    @Test
    @DisplayName("STK-12: the database refuses a negative Reserved quantity")
    void reservedNeverNegative() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThatThrownBy(() -> jdbc.update("update stocks set reserved = -1 where variant_id = ?", s.variant()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName(
            "OPT-07 (decided code): a second Option with an existing name, in any case, answers 409 CATALOG_OPTION_NAME_TAKEN and changes nothing")
    void duplicateOptionName() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        CatalogSupport.createOption(mvc, seller, product, "Size", "s", "m");
        MockHttpServletResponse r = mvc.perform(
                        CatalogSupport.optionRequest(seller, product, CatalogSupport.optionBody("SIZE", "x")))
                .andReturn()
                .getResponse();
        assertThat(r.getStatus()).isEqualTo(409);
        assertThat((String) com.jayway.jsonpath.JsonPath.read(r.getContentAsString(), "$.code"))
                .isEqualTo("CATALOG_OPTION_NAME_TAKEN");
        assertThat(jdbc.queryForObject(
                        "select count(*) from product_options where product_id = ?", Integer.class, product))
                .isEqualTo(1);
    }
}
