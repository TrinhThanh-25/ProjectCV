package com.trinhthanh.marketplace.storefront.internal.web.buyer;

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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The public Product list (storefront-browse, ticket 05, stories 10-16). Every test lists through {@code ?shop=} of its
 * own Shop, because the database is shared with the other tests. Pages are eventually consistent: tests wait.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ProductListIT {

    private static final UUID LEAF = SeededCategories.LEAF;
    private static final UUID OTHER_LEAF = SeededCategories.OTHER_LEAF;

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final JdbcTemplate jdbc;

    ProductListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private String shopSlug(Tokens seller) throws Exception {
        return JsonPath.read(
                mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.slug");
    }

    private String product(Tokens seller, String name, UUID category, String price, int onHand) throws Exception {
        return StorefrontSupport.listedProduct(mvc, images, seller, name, category, price, onHand);
    }

    private String list(String query) throws Exception {
        return mvc.perform(get("/api/v1/products?" + query))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private int listStatus(String query) throws Exception {
        return mvc.perform(get("/api/v1/products?" + query))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Waits (NFR 5) until the Shop lists this many cards, then returns the Slugs, newest first. */
    private List<String> awaitSlugs(String shop, int count) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(
                                JsonPath.<List<String>>read(list("size=100&shop=" + shop), "$.content[*].slug"))
                        .hasSize(count));
        return slugs(shop, "");
    }

    private List<String> slugs(String shop, String extra) {
        try {
            return JsonPath.read(list("size=100&shop=" + shop + extra), "$.content[*].slug");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every Slug of a Shop's list, read {@code size} cards at a time. */
    private List<String> pages(String shop, String sort, int size) throws Exception {
        List<String> all = new ArrayList<>();
        String cursor = null;
        do {
            String body = list(
                    "shop=" + shop + "&sort=" + sort + "&size=" + size + (cursor == null ? "" : "&cursor=" + cursor));
            all.addAll(JsonPath.read(body, "$.content[*].slug"));
            cursor = JsonPath.read(body, "$.nextCursor");
        } while (cursor != null);
        return all;
    }

    @Test
    @DisplayName("Story 10: newest first, a cursor page at a time; hidden Products and a deactivated Shop are absent")
    void newestFirstInCursorPages() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        String first = product(seller, "Áo one", LEAF, "100000", 5);
        String second = product(seller, "Áo two", LEAF, "100000", 5);
        String third = product(seller, "Áo three", LEAF, "100000", 5);
        String hiddenSlug = product(seller, "Áo hidden", LEAF, "100000", 5);
        UUID hiddenId = jdbc.queryForObject("select id from products where slug = ?", UUID.class, hiddenSlug);
        StorefrontSupport.hide(mvc, seller, hiddenId);
        awaitSlugs(shop, 3);

        String page1 = list("shop=" + shop + "&size=2");
        String cursor = JsonPath.read(page1, "$.nextCursor");
        String page2 = list("shop=" + shop + "&size=2&cursor=" + cursor);

        assertThat(JsonPath.<List<String>>read(page1, "$.content[*].slug")).containsExactly(third, second);
        assertThat(JsonPath.<List<String>>read(page2, "$.content[*].slug")).containsExactly(first);
        assertThat(JsonPath.<Object>read(page2, "$.nextCursor")).isNull();
        Map<String, Object> card = JsonPath.read(page1, "$.content[0]");
        assertThat(card.keySet())
                .containsExactlyInAnyOrder(
                        "id",
                        "slug",
                        "name",
                        "image",
                        "minPrice",
                        "maxPrice",
                        "inStock",
                        "shop",
                        "rating",
                        "reviewCount");
        assertThat(JsonPath.<Map<String, Object>>read(page1, "$.content[0].shop")
                        .keySet())
                .containsExactlyInAnyOrder("id", "slug", "name");
        assertThat(JsonPath.<String>read(page1, "$.content[0].shop.slug")).isEqualTo(shop);
        assertThat(JsonPath.<String>read(page1, "$.content[0].minPrice.amount")).isEqualTo("100000");

        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()));
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(slugs(shop, "")).isEmpty());
    }

    @Test
    @DisplayName("Story 11: a parent Category lists its sub-categories' Products, a leaf only its own")
    void categoryFilterIncludesSubcategories() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        String a = product(seller, "Áo phone", LEAF, "100000", 5);
        String b = product(seller, "Áo tablet", OTHER_LEAF, "100000", 5);
        awaitSlugs(shop, 2);

        assertThat(slugs(shop, "&category=" + SeededCategories.ROOT)).containsExactlyInAnyOrder(a, b);
        assertThat(slugs(shop, "&category=" + LEAF)).containsExactly(a);
        assertThat(slugs(shop, "&category=" + UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("Story 12: a Product matches a price range it overlaps; a reversed range is 400")
    void priceRangeOverlaps() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        String body = StorefrontSupport.createProductBody(
                mvc, seller, "Áo range", List.of(images.confirmedJpeg(seller)), LEAF);
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        String slug = JsonPath.read(body, "$.slug");
        List<UUID> sizes = CatalogSupport.valueIds(CatalogSupport.createOption(mvc, seller, id, "Size", "S", "M"));
        String[] prices = {"100000", "300000"};
        for (int i = 0; i < 2; i++) {
            mvc.perform(CatalogSupport.variantRequest(
                    seller,
                    id,
                    CatalogSupport.variantBody(List.of(sizes.get(i)), "SKU" + i + "-" + id, prices[i], null, 5)));
        }
        StorefrontSupport.publish(mvc, seller, id);
        awaitSlugs(shop, 1);

        assertThat(slugs(shop, "&minPrice=250000")).containsExactly(slug);
        assertThat(slugs(shop, "&maxPrice=50000")).isEmpty();
        assertThat(slugs(shop, "&minPrice=100000&maxPrice=100000")).containsExactly(slug);
        assertThat(slugs(shop, "&minPrice=300001")).isEmpty();
    }

    @Test
    @DisplayName("Story 12: minPrice above maxPrice, and a negative price, are 400 VALIDATION_FAILED")
    void reversedPriceRangeIs400() throws Exception {
        assertThat(listStatus("minPrice=2&maxPrice=1")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list("minPrice=2&maxPrice=1"), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(listStatus("minPrice=-1")).isEqualTo(400);
    }

    @Test
    @DisplayName("Story 13: sorts by minimum price in both directions, stable across cursor pages")
    void sortsByMinPriceAcrossPages() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        String p3 = product(seller, "Áo c", LEAF, "300000", 5);
        String p1 = product(seller, "Áo a", LEAF, "100000", 5);
        String p2a = product(seller, "Áo b1", LEAF, "200000", 5);
        String p2b = product(seller, "Áo b2", LEAF, "200000", 5);
        awaitSlugs(shop, 4);

        List<String> asc = pages(shop, "priceAsc", 1);
        List<String> desc = pages(shop, "priceDesc", 3);

        assertThat(asc).hasSize(4).startsWith(p1).endsWith(p3).containsExactlyInAnyOrder(p1, p2a, p2b, p3);
        assertThat(desc).hasSize(4).startsWith(p3).endsWith(p1).containsExactlyInAnyOrder(p1, p2a, p2b, p3);
        assertThat(desc.subList(1, 3)).containsExactlyInAnyOrderElementsOf(asc.subList(1, 3));
    }

    @Test
    @DisplayName("Story 14: ?shop= lists only that Shop's Products")
    void shopFilterListsOnlyThatShop() throws Exception {
        Tokens mine = seller();
        Tokens other = seller();
        String shop = shopSlug(mine);
        String otherShop = shopSlug(other);
        String a = product(mine, "Áo mine", LEAF, "100000", 5);
        String b = product(other, "Áo other", LEAF, "100000", 5);

        assertThat(awaitSlugs(shop, 1)).containsExactly(a);
        assertThat(awaitSlugs(otherShop, 1)).containsExactly(b);
    }

    @Test
    @DisplayName("Story 14: an unknown Shop Slug lists nothing")
    void unknownShopListsNothing() throws Exception {
        String body = list("shop=no-such-shop");

        assertThat(JsonPath.<List<Object>>read(body, "$.content")).isEmpty();
        assertThat(JsonPath.<Object>read(body, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 15: an unknown parameter is 400 VALIDATION_FAILED")
    void unknownParameterIs400() throws Exception {
        assertThat(listStatus("colour=red")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list("colour=red"), "$.code")).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Story 15: an unknown sort is 400 VALIDATION_FAILED")
    void unknownSortIs400() throws Exception {
        assertThat(listStatus("sort=rating")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list("sort=rating"), "$.code")).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Story 15: a tampered cursor, and a cursor of another sort, are 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        product(seller, "Áo cur1", LEAF, "100000", 5);
        product(seller, "Áo cur2", LEAF, "100000", 5);
        awaitSlugs(shop, 2);
        String cursor = JsonPath.read(list("shop=" + shop + "&size=1"), "$.nextCursor");

        assertThat(listStatus("cursor=garbage")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list("cursor=garbage"), "$.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(listStatus("sort=priceAsc&cursor=" + cursor)).isEqualTo(400);
    }

    @Test
    @DisplayName("Story 16: inStock=true keeps only cards with a Variant in stock")
    void inStockFilterDropsSoldOut() throws Exception {
        Tokens seller = seller();
        String shop = shopSlug(seller);
        String soldOut = product(seller, "Áo sold", LEAF, "100000", 0);
        String available = product(seller, "Áo avail", LEAF, "100000", 3);
        awaitSlugs(shop, 2);
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(slugs(shop, "&inStock=true")).containsExactly(available));

        String all = list("shop=" + shop);

        assertThat(JsonPath.<List<Boolean>>read(all, "$.content[*].inStock")).containsExactly(true, false);
        assertThat(JsonPath.<List<String>>read(all, "$.content[*].slug")).containsExactly(available, soldOut);
    }

    @Test
    @DisplayName("NFR 4: size is 1 to 100, and only the three sorts are accepted")
    void sizeLimitAndSortWhitelist() throws Exception {
        assertThat(listStatus("size=0")).isEqualTo(400);
        assertThat(listStatus("size=101")).isEqualTo(400);
        assertThat(listStatus("size=100")).isEqualTo(200);
        for (String sort : List.of("newest", "priceAsc", "priceDesc")) {
            assertThat(listStatus("sort=" + sort)).isEqualTo(200);
        }
        assertThat(listStatus("sort=priceasc")).isEqualTo(400);
    }

    @Test
    @DisplayName("NFR 7: the list runs the same number of queries for 2 cards and for 25")
    void queryCountIsFixed() throws Exception {
        Tokens few = seller();
        Tokens many = seller();
        String fewShop = shopSlug(few);
        String manyShop = shopSlug(many);
        for (int i = 0; i < 2; i++) {
            product(few, "Áo few " + i, LEAF, "100000", 5);
        }
        for (int i = 0; i < 25; i++) {
            product(many, "Áo many " + i, LEAF, "100000", 5);
        }
        awaitSlugs(fewShop, 2);
        awaitSlugs(manyShop, 25);

        int a = QueryCounter.count(() -> mvc.perform(get("/api/v1/products?size=100&shop=" + fewShop)));
        int b = QueryCounter.count(() -> mvc.perform(get("/api/v1/products?size=100&shop=" + manyShop)));

        assertThat(b).isEqualTo(a);
    }
}
