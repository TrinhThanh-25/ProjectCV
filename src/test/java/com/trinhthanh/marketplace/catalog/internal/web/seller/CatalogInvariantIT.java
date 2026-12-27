package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.add;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionRequest;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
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
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Catalog-stock audit phase 4: the remaining catalog and stock rows that need no new seam (PRD-26/37, OPT-25,
 * VAR-44/39, STK-04/06/07/16/25, PUB-07/08/18/21/32/33/43). Expected behaviour is the catalog-and-stock spec, never what
 * the code does today.
 */
@IntegrationTest
@AutoConfigureMockMvc
class CatalogInvariantIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final InventoryApi inventory;
    private final TransactionTemplate tx;

    @Autowired
    ProductRepository products;

    CatalogInvariantIT(MockMvc mvc, JdbcTemplate jdbc, InventoryApi inventory, TransactionTemplate tx) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.inventory = inventory;
        this.tx = tx;
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> VerifyResetSupport.status(mvc, request);
    }

    private String productStatus(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select status from products where id = ?", String.class, id));
    }

    private int onHand(UUID variant) {
        return IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?", variant);
    }

    private Setup setup() throws Exception {
        return CatalogFixtures.hiddenProduct(mvc, db, images);
    }

    private static MockHttpServletRequestBuilder setStock(Setup s, UUID variant, int onHand) {
        return variantPut(s.seller(), s.product(), variant, variantPutBody("SKU-" + variant, "100", null, onHand));
    }

    @Test
    @DisplayName("STK-16: InventoryApi.setOnHand for an unknown Variant fails and creates no Stock row")
    void setOnHandOfAnUnknownVariant() {
        int before = IdentityDb.count(jdbc, "select count(*) from stocks");
        assertThatThrownBy(() -> tx.executeWithoutResult(t -> inventory.setOnHand(UUID.randomUUID(), 5)))
                .isInstanceOf(RuntimeException.class);
        assertThat(IdentityDb.count(jdbc, "select count(*) from stocks")).isEqualTo(before);
    }

    @Test
    @DisplayName(
            "STK-04/06/07: On-hand 0 and 1,000,000 are stored; 1,000,001 and the int maximum are refused unchanged")
    void onHandBoundaries() throws Exception {
        Setup s = setup();
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), 0))).isEqualTo(200);
        assertThat(onHand(s.variant())).isZero();
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), 1_000_000)))
                .isEqualTo(200);
        assertThat(onHand(s.variant())).isEqualTo(1_000_000);
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), 1_000_001)))
                .isBetween(400, 499);
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), Integer.MAX_VALUE)))
                .isBetween(400, 499);
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), -1))).isBetween(400, 499);
        assertThat(onHand(s.variant())).isEqualTo(1_000_000);
    }

    @Test
    @DisplayName("PUB-18: a Product whose Variants all have zero Available stock still publishes")
    void zeroStockStillPublishes() throws Exception {
        Setup s = setup();
        assertThat(VerifyResetSupport.status(mvc, setStock(s, s.variant(), 0))).isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, action(s, "publish"))).isEqualTo(200);
        assertThat(productStatus(s.product())).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("PUB-21: a refused publish leaves the Product HIDDEN with no first_published_at")
    void failedPublishDoesNotSetFirstPublishedAt() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID bare = SellerSupport.createProduct(mvc, seller, "Bare");
        int code = VerifyResetSupport.status(
                mvc,
                MockMvcRequestBuilders.post("/api/v1/seller/products/" + bare + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer()));
        assertThat(code).isBetween(400, 499);
        assertThat(productStatus(bare)).isEqualTo("HIDDEN");
        assertThat(IdentityDb.count(
                        jdbc, "select count(*) from products where id = ? and first_published_at is not null", bare))
                .isZero();
    }

    @Test
    @DisplayName("PUB-07/08: an ACTIVE and a HIDDEN Product can be archived, and ARCHIVED stays")
    void archiveFromActiveAndFromHidden() throws Exception {
        Setup active = setup();
        assertThat(VerifyResetSupport.status(mvc, action(active, "publish"))).isEqualTo(200);
        assertThat(VerifyResetSupport.status(mvc, action(active, "archive"))).isEqualTo(200);
        assertThat(productStatus(active.product())).isEqualTo("ARCHIVED");
        Setup hidden = setup();
        assertThat(VerifyResetSupport.status(mvc, action(hidden, "archive"))).isEqualTo(200);
        assertThat(productStatus(hidden.product())).isEqualTo("ARCHIVED");
        assertThat(VerifyResetSupport.status(mvc, action(hidden, "publish"))).isBetween(400, 499);
        assertThat(productStatus(hidden.product())).isEqualTo("ARCHIVED");
    }

    @Test
    @DisplayName("PUB-32/33: hide racing hide, and archive racing archive, never answer 5xx and end in the one state")
    void sameTransitionRaces() throws Exception {
        Setup a = setup();
        assertThat(VerifyResetSupport.status(mvc, action(a, "publish"))).isEqualTo(200);
        assertThat(RaceSupport.raceAll(List.of(call(action(a, "hide")), call(action(a, "hide")))))
                .allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(productStatus(a.product())).isEqualTo("HIDDEN");
        Setup b = setup();
        assertThat(RaceSupport.raceAll(List.of(call(action(b, "archive")), call(action(b, "archive")))))
                .allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(productStatus(b.product())).isEqualTo("ARCHIVED");
    }

    @Test
    @DisplayName(
            "PUB-43: archive racing Option create, update and delete never answers 5xx; nothing changes after ARCHIVED")
    void archiveRacingOptionWrites() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a");
        String optionId = JsonPath.read(option, "$.id");
        Setup s = new Setup(seller, product, product, product);
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(action(s, "archive")),
                call(optionRequest(seller, product, CatalogSupport.optionBody("Colour", "x"))),
                call(optionPut(seller, product, optionId, optionPutBody("Sizes", add("a"), add("b"))))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(productStatus(product)).isEqualTo("ARCHIVED");
        int options = IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", product);
        assertThat(VerifyResetSupport.status(
                        mvc, optionRequest(seller, product, CatalogSupport.optionBody("Late", "y"))))
                .isBetween(400, 499);
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_options where product_id = ?", product))
                .isEqualTo(options);
    }

    @Test
    @DisplayName("OPT-25: concurrent value adds at nineteen values keep the Option at or below twenty, with no 5xx")
    void valueAddsNearTheLimit() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        String[] values =
                java.util.stream.IntStream.range(0, 19).mapToObj(i -> "v" + i).toArray(String[]::new);
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", values);
        String optionId = JsonPath.read(option, "$.id");
        List<UUID> ids = CatalogSupport.valueIds(option);
        String[] keep = ids.stream()
                .map(id -> CatalogSupport.keep(id, "v" + ids.indexOf(id)))
                .toArray(String[]::new);
        java.util.function.Function<String, MockHttpServletRequestBuilder> put = extra -> {
            String[] entries = java.util.Arrays.copyOf(keep, keep.length + 1);
            entries[keep.length] = add(extra);
            return optionPut(seller, product, optionId, optionPutBody("Size", entries));
        };
        List<Integer> r = RaceSupport.raceAll(List.of(call(put.apply("new1")), call(put.apply("new2"))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500));
        assertThat(IdentityDb.count(
                        jdbc, "select count(*) from product_option_values where option_id = ?::uuid", optionId))
                .isLessThanOrEqualTo(20);
    }

    @Test
    @DisplayName("PRD-26: concurrent Product creations by one Seller create both Products")
    void concurrentProductCreations() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Callable<Integer> create = () -> VerifyResetSupport.status(
                mvc,
                MockMvcRequestBuilders.post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"name":"Áo","categoryId":"%s"}""".formatted(SeededCategories.LEAF)));
        assertThat(RaceSupport.raceAll(List.of(create, create))).containsExactly(201, 201);
        assertThat(IdentityDb.count(jdbc, "select count(*) from products")).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("PRD-37: a failure while persisting a new Product rolls back and leaves no Product row")
    void productCreateRollsBack() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        int before = IdentityDb.count(jdbc, "select count(*) from products");
        doThrow(new IllegalStateException("injected")).when(products).saveAndFlush(any());
        try {
            int code = mvc.perform(MockMvcRequestBuilders.post("/api/v1/seller/products")
                            .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, image)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            assertThat(code).isGreaterThanOrEqualTo(500);
        } finally {
            Mockito.reset(products);
        }
        assertThat(IdentityDb.count(jdbc, "select count(*) from products")).isEqualTo(before);
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_images where image_id = ?", image))
                .isZero();
    }

    @Test
    @DisplayName("VAR-44: concurrent creates of different combinations both succeed")
    void differentCombinationsBothCreate() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b");
        List<UUID> v = CatalogSupport.valueIds(option);
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(variantRequest(
                        seller, product, variantBody(List.of(v.get(0)), "SKU-A" + product, "100", null, 1))),
                call(variantRequest(
                        seller, product, variantBody(List.of(v.get(1)), "SKU-B" + product, "100", null, 1)))));
        assertThat(r).containsExactly(201, 201);
        assertThat(IdentityDb.count(jdbc, "select count(*) from variants where product_id = ?", product))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("VAR-39: a replacement of an unknown Variant is 404 and changes nothing")
    void unknownVariant() throws Exception {
        Setup s = setup();
        assertThat(VerifyResetSupport.status(mvc, setStock(s, UUID.randomUUID(), 5)))
                .isEqualTo(404);
        assertThat(onHand(s.variant())).isEqualTo(3);
    }

    @Test
    @DisplayName("STK-25: concurrent updates of two unrelated Variants both land")
    void unrelatedStockUpdates() throws Exception {
        Setup a = setup();
        Setup b = setup();
        assertThat(RaceSupport.raceAll(List.of(call(setStock(a, a.variant(), 11)), call(setStock(b, b.variant(), 22)))))
                .containsExactly(200, 200);
        assertThat(onHand(a.variant())).isEqualTo(11);
        assertThat(onHand(b.variant())).isEqualTo(22);
    }
}
