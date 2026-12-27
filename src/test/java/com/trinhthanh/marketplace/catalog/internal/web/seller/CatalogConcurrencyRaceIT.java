package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.add;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.keep;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures.Setup;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1: racing catalog writes of one Product (PRD-27/30/32, PUB-29/30/31/36..39/42..45, OPT-21..33,
 * VAR-45/46/48/50/52..55, STK-20/22/23). Every write locks the Product row, so each race must end in one of its valid
 * serial orders: a refusal is a 4xx with a catalog code, never a 5xx, and the rows stay consistent (no Variant without
 * Stock or without its values, no ACTIVE Product without a Variant and an Image, nothing changed after ARCHIVED).
 */
@IntegrationTest
@AutoConfigureMockMvc
class CatalogConcurrencyRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    @Autowired
    InventoryApi inventory;

    CatalogConcurrencyRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    /** The status, with the error code on a refusal, so a failed assertion names what the server said. */
    private Callable<String> call(MockHttpServletRequestBuilder request) {
        return () -> result(request);
    }

    private String result(MockHttpServletRequestBuilder request) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        return response.getStatus() < 400
                ? String.valueOf(response.getStatus())
                : response.getStatus() + " " + JsonPath.read(response.getContentAsString(), "$.code");
    }

    private List<String> strings(String sql, Object... args) {
        return jdbc.queryForList(sql, String.class, args).stream()
                .map(Objects::requireNonNull)
                .toList();
    }

    private String productStatus(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select status from products where id = ?", String.class, id));
    }

    private static MockHttpServletRequestBuilder putProduct(Setup s, String name, UUID image) {
        return put("/api/v1/seller/products/" + s.product())
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","categoryId":"%s","imageIds":["%s"]}""".formatted(name, SeededCategories.LEAF, image));
    }

    private Setup setup() throws Exception {
        return CatalogFixtures.hiddenProduct(mvc, db, images);
    }

    private void assertNoOrphans() {
        assertThat(
                        IdentityDb.count(
                                jdbc,
                                "select count(*) from variants v where not exists (select 1 from stocks s where s.variant_id = v.id)"))
                .as("Variants without Stock")
                .isZero();
        assertThat(
                        IdentityDb.count(
                                jdbc,
                                "select count(*) from stocks s where not exists (select 1 from variants v where v.id = s.variant_id)"))
                .as("Stock without a Variant")
                .isZero();
    }

    private void assertActiveImpliesComplete(UUID product) {
        if ("ACTIVE".equals(productStatus(product))) {
            assertThat(IdentityDb.count(jdbc, "select count(*) from variants where product_id = ?", product))
                    .isPositive();
            assertThat(IdentityDb.count(jdbc, "select count(*) from product_images where product_id = ?", product))
                    .isPositive();
        }
    }

    // ----- Product -----

    @Test
    @DisplayName("PRD-27: concurrent full replacements both answer 200 and the name is one of the two")
    void concurrentReplacements() throws Exception {
        Setup s = setup();
        assertThat(RaceSupport.raceAll(
                        List.of(call(putProduct(s, "Name A", s.image())), call(putProduct(s, "Name B", s.image())))))
                .containsExactly("200", "200");
        assertThat(jdbc.queryForObject("select name from products where id = ?", String.class, s.product()))
                .isIn("Name A", "Name B");
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_images where product_id = ?", s.product()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("PRD-30/PUB-38: a replacement racing a publish: both 200, ACTIVE with the new name and its Image")
    void replacementRacingPublish() throws Exception {
        Setup s = setup();
        assertThat(RaceSupport.raceAll(List.of(call(putProduct(s, "Renamed", s.image())), call(action(s, "publish")))))
                .containsExactly("200", "200");
        assertThat(productStatus(s.product())).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("select name from products where id = ?", String.class, s.product()))
                .isEqualTo("Renamed");
        assertActiveImpliesComplete(s.product());
    }

    @Test
    @DisplayName(
            "PRD-32/PUB-42: a replacement racing an archive ends ARCHIVED, and the replacement is 200 or 409 archived")
    void replacementRacingArchive() throws Exception {
        Setup s = setup();
        List<String> r =
                RaceSupport.raceAll(List.of(call(putProduct(s, "Renamed", s.image())), call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(r.get(1)).isEqualTo("200");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
        assertThat(jdbc.queryForObject("select name from products where id = ?", String.class, s.product()))
                .isEqualTo("200".equals(r.get(0)) ? "Renamed" : "Áo");
    }

    // ----- Publication and lifecycle -----

    @Test
    @DisplayName(
            "PUB-29: publish racing hide on an ACTIVE Product answers 200 twice and ends ACTIVE or HIDDEN coherently")
    void publishRacingHide() throws Exception {
        Setup s = setup();
        assertThat(mvc.perform(action(s, "publish")).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        assertThat(RaceSupport.raceAll(List.of(call(action(s, "publish")), call(action(s, "hide")))))
                .containsExactly("200", "200");
        assertThat(productStatus(s.product())).isIn("ACTIVE", "HIDDEN");
        assertActiveImpliesComplete(s.product());
        assertThat(jdbc.queryForObject(
                        "select first_published_at from products where id = ?", Object.class, s.product()))
                .isNotNull();
    }

    @Test
    @DisplayName("PUB-30: publish racing archive ends ARCHIVED, the publish is 200 or 409 archived")
    void publishRacingArchive() throws Exception {
        Setup s = setup();
        List<String> r = RaceSupport.raceAll(List.of(call(action(s, "publish")), call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(r.get(1)).isEqualTo("200");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
    }

    @Test
    @DisplayName("PUB-31: hide racing archive ends ARCHIVED, the hide is 200 or 409 archived")
    void hideRacingArchive() throws Exception {
        Setup s = setup();
        assertThat(mvc.perform(action(s, "publish")).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        List<String> r = RaceSupport.raceAll(List.of(call(action(s, "hide")), call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(r.get(1)).isEqualTo("200");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
    }

    // ----- Variants and Stock -----

    @Test
    @DisplayName(
            "VAR-53/PUB-36: a Variant create racing a publish of a Product with no Variant: ACTIVE only with a Variant")
    void variantCreateRacingPublish() throws Exception {
        Setup s = setup();
        assertThat(mvc.perform(variantDelete(s.seller(), s.product(), s.variant()))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(204);
        List<String> r = RaceSupport.raceAll(List.of(
                call(action(s, "publish")),
                call(variantRequest(s.seller(), s.product(), variantBody(List.of(), "SKU-NEW", "1000", null, 5)))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_PRODUCT_NOT_PUBLISHABLE");
        assertThat(r.get(1)).isEqualTo("201");
        assertThat("200".equals(r.get(0))).isEqualTo("ACTIVE".equals(productStatus(s.product())));
        assertActiveImpliesComplete(s.product());
        assertNoOrphans();
    }

    @Test
    @DisplayName("VAR-45: concurrent updates of one Variant both answer 200 and leave one request's price")
    void concurrentVariantUpdates() throws Exception {
        Setup s = setup();
        assertThat(RaceSupport.raceAll(List.of(
                        call(variantPut(s.seller(), s.product(), s.variant(), variantPutBody("SKU-X", "111", null, 4))),
                        call(variantPut(
                                s.seller(), s.product(), s.variant(), variantPutBody("SKU-X", "222", null, 6))))))
                .containsExactly("200", "200");
        String price =
                jdbc.queryForObject("select price_amount::text from variants where id = ?", String.class, s.variant());
        int onHand =
                IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?", s.variant());
        assertThat(price + "/" + onHand).isIn("111.00/4", "222.00/6", "111/4", "222/6");
    }

    @Test
    @DisplayName(
            "VAR-46: two Variants updated to one SKU together: one 200, one 409 CATALOG_SKU_TAKEN, SKUs stay unique")
    void twoVariantsToOneSku() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "m", "l");
        List<UUID> ids = CatalogSupport.valueIds(option);
        UUID first = variantOf(seller, product, ids.get(0), "SKU-1");
        UUID second = variantOf(seller, product, ids.get(1), "SKU-2");
        List<String> r = RaceSupport.raceAll(List.of(
                call(variantPut(seller, product, first, variantPutBody("SKU-SAME", "100", null, 1))),
                call(variantPut(seller, product, second, variantPutBody("SKU-SAME", "100", null, 1)))));
        assertThat(r).containsExactlyInAnyOrder("200", "409 CATALOG_SKU_TAKEN");
        assertThat(IdentityDb.count(
                        jdbc, "select count(distinct lower(sku)) from variants where product_id = ?", product))
                .isEqualTo(2);
    }

    private UUID variantOf(Tokens seller, UUID product, UUID value, String sku) throws Exception {
        String body = mvc.perform(variantRequest(seller, product, variantBody(List.of(value), sku, "100", null, 1)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    @Test
    @DisplayName(
            "VAR-52/STK-20: a Stock update racing the Variant delete leaves no orphan and never brings the Variant back")
    void stockUpdateRacingVariantDelete() throws Exception {
        Setup s = setup();
        assertThat(mvc.perform(action(s, "hide")).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        List<String> r = RaceSupport.raceAll(List.of(
                call(variantPut(s.seller(), s.product(), s.variant(), variantPutBody("SKU-Y", "100", null, 9))),
                call(variantDelete(s.seller(), s.product(), s.variant()))));
        assertThat(r.get(0)).isIn("200", "404 CATALOG_PRODUCT_NOT_FOUND", "404 CATALOG_VARIANT_NOT_FOUND");
        assertThat(r.get(1)).isEqualTo("204");
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where id = ?", s.variant()))
                .isZero();
        assertNoOrphans();
    }

    @Test
    @DisplayName(
            "VAR-54/STK-23/PUB-44/PUB-45: Variant update and Stock update racing an archive end ARCHIVED, 200 or 409")
    void variantUpdateRacingArchive() throws Exception {
        Setup s = setup();
        List<String> r = RaceSupport.raceAll(List.of(
                call(variantPut(s.seller(), s.product(), s.variant(), variantPutBody("SKU-Z", "100", null, 9))),
                call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(r.get(1)).isEqualTo("200");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
        assertThat(IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?", s.variant()))
                .isEqualTo("200".equals(r.get(0)) ? 9 : 3);
        assertNoOrphans();
    }

    @Test
    @DisplayName("VAR-55: a Variant delete racing an archive: 204 or 409 archived, and the Variant stays when refused")
    void variantDeleteRacingArchive() throws Exception {
        Setup s = setup();
        List<String> r = RaceSupport.raceAll(
                List.of(call(variantDelete(s.seller(), s.product(), s.variant())), call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("204", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where id = ?", s.variant()))
                .isEqualTo("204".equals(r.get(0)) ? 0 : 1);
        assertNoOrphans();
    }

    @Test
    @DisplayName("STK-22/PUB-39: a Stock update racing a publish: both 200, ACTIVE with the new quantity")
    void stockUpdateRacingPublish() throws Exception {
        Setup s = setup();
        assertThat(RaceSupport.raceAll(List.of(
                        call(variantPut(s.seller(), s.product(), s.variant(), variantPutBody("SKU-S", "100", null, 8))),
                        call(action(s, "publish")))))
                .containsExactly("200", "200");
        assertThat(productStatus(s.product())).isEqualTo("ACTIVE");
        assertThat(IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?", s.variant()))
                .isEqualTo(8);
    }

    @Test
    @DisplayName(
            "VAR-60: a fault after the Stock write of a combined Variant update changes SKU, price and Stock not at all")
    void faultDuringCombinedUpdate() throws Exception {
        Setup s = setup();
        String sku = jdbc.queryForObject("select sku from variants where id = ?", String.class, s.variant());
        doAnswer(MethodGate.throwAfterRealCall(new IllegalStateException("fault after the Stock update")))
                .when((InventoryApi) AopTestUtils.getUltimateTargetObject(inventory))
                .setOnHand(any(), anyInt());
        String r =
                result(variantPut(s.seller(), s.product(), s.variant(), variantPutBody("SKU-CHANGED", "999", null, 9)));
        assertThat(r).startsWith("500");
        assertThat(jdbc.queryForObject("select sku from variants where id = ?", String.class, s.variant()))
                .isEqualTo(sku);
        assertThat(IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?", s.variant()))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("VAR-61: a fault while the Stock is deleted with the Variant keeps the Variant and its Stock")
    void faultDuringVariantDelete() throws Exception {
        Setup s = setup();
        doThrow(new IllegalStateException("fault deleting the Stock"))
                .when((InventoryApi) AopTestUtils.getUltimateTargetObject(inventory))
                .delete(any());
        assertThat(result(variantDelete(s.seller(), s.product(), s.variant()))).startsWith("500");
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where id = ?", s.variant()))
                .isEqualTo(1);
        assertNoOrphans();
    }

    // ----- Options -----

    private UUID bareProduct(Tokens seller) throws Exception {
        return SellerSupport.createProduct(mvc, seller, "Bare");
    }

    private String optionId(String body) {
        return JsonPath.read(body, "$.id");
    }

    @Test
    @DisplayName("OPT-21: five concurrent Option creates leave exactly 3, the rest refused 422 CATALOG_LIMIT_EXCEEDED")
    void optionCreatesAtTheLimit() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        List<Callable<String>> calls = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            calls.add(call(optionRequest(seller, product, CatalogSupport.optionBody("Option " + i, "a", "b"))));
        }
        List<String> r = RaceSupport.raceAll(calls);
        assertThat(r).filteredOn("201"::equals).hasSize(3);
        assertThat(r).filteredOn(x -> !"201".equals(x)).containsOnly("422 CATALOG_LIMIT_EXCEEDED");
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", product))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("OPT-22: concurrent creates of one Option name leave exactly one, the rest refused with a 4xx")
    void optionCreatesOfOneName() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        // a MockHttpServletRequestBuilder is mutable: each thread gets its own
        List<String> r = RaceSupport.raceAll(
                3, () -> result(optionRequest(seller, product, CatalogSupport.optionBody("Size", "a", "b"))));
        assertThat(r).filteredOn("201"::equals).hasSize(1);
        assertThat(r)
                .filteredOn(x -> !"201".equals(x))
                .allSatisfy(x -> assertThat(x).startsWith("4"));
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("OPT-23: renaming two Options to one name together: one 200, one 4xx, names stay distinct")
    void renamingTwoOptionsToOneName() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String a = CatalogSupport.createOption(mvc, seller, product, "Color", "red");
        String b = CatalogSupport.createOption(mvc, seller, product, "Size", "m");
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionPut(seller, product, optionId(a), optionPutBody("Same", add("red")))),
                call(optionPut(seller, product, optionId(b), optionPutBody("Same", add("m"))))));
        assertThat(r).filteredOn("200"::equals).hasSize(1);
        assertThat(r)
                .filteredOn(x -> !"200".equals(x))
                .allSatisfy(x -> assertThat(x).startsWith("4"));
        assertThat(IdentityDb.count(
                        jdbc, "select count(distinct lower(name)) from product_options where product_id = ?", product))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("OPT-24/26: concurrent replacements of one Option's values both answer 200 and leave one whole list")
    void concurrentOptionReplacements() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b");
        List<UUID> ids = CatalogSupport.valueIds(option);
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionPut(
                        seller,
                        product,
                        optionId(option),
                        optionPutBody("Size", keep(ids.get(0), "x"), keep(ids.get(1), "b")))),
                call(optionPut(
                        seller,
                        product,
                        optionId(option),
                        optionPutBody("Size", keep(ids.get(0), "a"), keep(ids.get(1), "y"))))));
        assertThat(r).containsExactly("200", "200");
        List<String> values = strings(
                "select lower(value) from product_option_values where option_id = ?::uuid order by value",
                optionId(option));
        assertThat(values).hasSize(2).doesNotHaveDuplicates();
        assertThat(values).isIn(List.of("b", "x"), List.of("a", "y"), List.of("a", "b"), List.of("x", "y"));
    }

    @Test
    @DisplayName("OPT-28/VAR-48: an Option delete racing a Variant create: no Variant ends up without its Option")
    void optionDeleteRacingVariantCreate() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "m");
        UUID value = CatalogSupport.valueIds(option).get(0);
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionDelete(seller, product, optionId(option))),
                call(variantRequest(seller, product, variantBody(List.of(value), "SKU-V", "100", null, 1)))));
        assertThat(r.get(0)).isIn("204", "409 CATALOG_OPTIONS_LOCKED");
        assertThat(r.get(1)).isIn("201", "422 CATALOG_COMBINATION_INVALID");
        assertThat("204".equals(r.get(0))).isNotEqualTo("201".equals(r.get(1)));
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where product_id = ?", product))
                .isEqualTo(
                        IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", product));
        assertNoOrphans();
    }

    @Test
    @DisplayName(
            "OPT-29: removing an Option value racing a Variant create that uses it: never a Variant on a removed value")
    void valueRemovalRacingVariantCreate() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "m", "l");
        List<UUID> ids = CatalogSupport.valueIds(option);
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionPut(seller, product, optionId(option), optionPutBody("Size", keep(ids.get(1), "l")))),
                call(variantRequest(seller, product, variantBody(List.of(ids.get(0)), "SKU-V", "100", null, 1)))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_OPTION_VALUE_IN_USE");
        assertThat(r.get(1)).isIn("201", "422 CATALOG_COMBINATION_INVALID");
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where product_id = ?", product))
                .isEqualTo("201".equals(r.get(1)) ? 1 : 0);
        assertThat(
                        IdentityDb.count(
                                jdbc,
                                "select count(*) from variant_option_values vv where not exists (select 1 from product_option_values pv where pv.id = vv.option_value_id)"))
                .as("Variant rows pointing at a removed value")
                .isZero();
    }

    @Test
    @DisplayName("OPT-31/VAR-50: removing a value racing the delete of the Variant that uses it ends consistent")
    void valueRemovalRacingVariantDelete() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "m", "l");
        List<UUID> ids = CatalogSupport.valueIds(option);
        String variantBody = mvc.perform(
                        variantRequest(seller, product, variantBody(List.of(ids.get(0)), "SKU-V", "100", null, 1)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID variant = UUID.fromString(JsonPath.read(variantBody, "$.id"));
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionPut(seller, product, optionId(option), optionPutBody("Size", keep(ids.get(1), "l")))),
                call(variantDelete(seller, product, variant))));
        assertThat(r.get(0)).isIn("200", "409 CATALOG_OPTION_VALUE_IN_USE");
        assertThat(r.get(1)).isEqualTo("204");
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where id = ?", variant))
                .isZero();
        assertNoOrphans();
    }

    @Test
    @DisplayName("OPT-32: Option writes racing an archive end ARCHIVED, 2xx or 409 archived, nothing changed after")
    void optionRacingArchive() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Setup s = new Setup(seller, bareProduct(seller), UUID.randomUUID(), UUID.randomUUID());
        List<String> r = RaceSupport.raceAll(List.of(
                call(optionRequest(seller, s.product(), CatalogSupport.optionBody("Size", "a"))),
                call(action(s, "archive"))));
        assertThat(r.get(0)).isIn("201", "409 CATALOG_PRODUCT_ARCHIVED");
        assertThat(productStatus(s.product())).isEqualTo("ARCHIVED");
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", s.product()))
                .isEqualTo("201".equals(r.get(0)) ? 1 : 0);
    }

    @Test
    @DisplayName("OPT-33/PUB-37: an Option rename racing a publish: both 200, ACTIVE with the new name")
    void optionRenameRacingPublish() throws Exception {
        Setup s = setup();
        // the Product has a Variant, so rename needs an Option: build it on a second, bare Product with an Image
        Tokens seller = s.seller();
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "m");
        UUID value = CatalogSupport.valueIds(option).get(0);
        assertThat(mvc.perform(variantRequest(seller, product, variantBody(List.of(value), "SKU-V", "100", null, 1)))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(201);
        assertThat(mvc.perform(put("/api/v1/seller/products/" + product)
                                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"name":"Bare","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, s.image())))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(200);
        Setup second = new Setup(seller, product, s.variant(), s.image());
        assertThat(RaceSupport.raceAll(List.of(
                        call(optionPut(seller, product, optionId(option), optionPutBody("Renamed", keep(value, "m")))),
                        call(action(second, "publish")))))
                .containsExactly("200", "200");
        assertThat(productStatus(product)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("select name from product_options where product_id = ?", String.class, product))
                .isEqualTo("Renamed");
    }

    @Test
    @DisplayName(
            "OPT-41/42: a replacement that fails halfway (a name swap trips the unique index) rolls back the removal too")
    void failedMultiValueReplacementChangesNothing() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = bareProduct(seller);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b", "c");
        List<UUID> ids = CatalogSupport.valueIds(option);
        String r = result(optionPut(
                seller,
                product,
                optionId(option),
                optionPutBody("Size", keep(ids.get(0), "b"), keep(ids.get(1), "a"))));
        // plan #9: swapping two value names in one request is an accepted limit; the refusal must leave no half edit
        assertThat(r).matches("[45]\\d\\d.*");
        assertThat(strings(
                        "select value from product_option_values where option_id = ?::uuid order by value",
                        optionId(option)))
                .containsExactly("a", "b", "c");
    }
}
