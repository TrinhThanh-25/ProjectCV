package com.trinhthanh.marketplace.storefront;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Ratings on the product card, product page and shop page (reviews ticket 05, stories 21-22, NFR 6). */
@IntegrationTest
@AutoConfigureMockMvc
class StorefrontRatingIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    StorefrontRatingIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Listed listed(Tokens seller) throws Exception {
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    private String body(String url) throws Exception {
        return mvc.perform(get(url)).andReturn().getResponse().getContentAsString();
    }

    private String productSlug(UUID product) {
        return jdbc.queryForList("select slug from storefront_products where id = ?", String.class, product)
                .getFirst();
    }

    private String shopSlugOf(UUID product) {
        return jdbc.queryForList(
                        "select s.slug from storefront_shops s join storefront_products p on p.shop_id = s.id"
                                + " where p.id = ?",
                        String.class,
                        product)
                .getFirst();
    }

    private String cardOf(String shopSlug, UUID product) throws Exception {
        String json = body("/api/v1/products?shop=" + shopSlug);
        List<Object> cards = JsonPath.read(json, "$.content[?(@.id == '" + product + "')]");
        assertThat(cards).hasSize(1);
        return JsonPath.parse(cards.getFirst()).jsonString();
    }

    private void awaitCount(UUID product, int count) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(JsonPath.<Integer>read(
                                body("/api/v1/products/" + productSlug(product)), "$.reviewCount"))
                        .isEqualTo(count));
    }

    @Test
    @DisplayName("Story 21: reviews 5 and 4 show rating 4.5 and reviewCount 2 on the page and the card")
    void productPageAndCardShowRating() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = listed(seller);
        reviewed(mvc, jdbc, listed, 5, "a", 0);
        reviewed(mvc, jdbc, listed, 4, "b", 0);

        awaitCount(listed.product(), 2);

        String page = body("/api/v1/products/" + productSlug(listed.product()));
        assertThat(JsonPath.<Double>read(page, "$.rating")).isEqualTo(4.5);
        String card = cardOf(shopSlugOf(listed.product()), listed.product());
        assertThat(JsonPath.<Double>read(card, "$.rating")).isEqualTo(4.5);
        assertThat(JsonPath.<Integer>read(card, "$.reviewCount")).isEqualTo(2);
    }

    @Test
    @DisplayName("Story 21: a Product with no reviews shows rating null and reviewCount 0")
    void unreviewedProductShowsNull() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = listed(seller);
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> !jdbc.queryForList("select 1 from storefront_products where id = ?", listed.product())
                        .isEmpty());
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> !jdbc.queryForList(
                                "select 1 from storefront_shops s join storefront_products p on p.shop_id = s.id"
                                        + " where p.id = ?",
                                listed.product())
                        .isEmpty());

        String page = body("/api/v1/products/" + productSlug(listed.product()));
        assertThat(JsonPath.<Object>read(page, "$.rating")).isNull();
        assertThat(JsonPath.<Integer>read(page, "$.reviewCount")).isZero();
        String card = cardOf(shopSlugOf(listed.product()), listed.product());
        assertThat(JsonPath.<Object>read(card, "$.rating")).isNull();
        assertThat(JsonPath.<Integer>read(card, "$.reviewCount")).isZero();
    }

    @Test
    @DisplayName("Story 22: Product A rated 5 and 5, Product B rated 2 give a Shop rating of 4.0, not 3.5")
    void shopRatingIsMeanOfAllReviews() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed a = listed(seller);
        Listed b = listed(seller);
        reviewed(mvc, jdbc, a, 5, "a1", 0);
        reviewed(mvc, jdbc, a, 5, "a2", 0);
        reviewed(mvc, jdbc, b, 2, "b1", 0);
        awaitCount(a.product(), 2);
        awaitCount(b.product(), 1);

        String shop = body("/api/v1/shops/" + shopSlugOf(a.product()));

        assertThat(JsonPath.<Double>read(shop, "$.rating")).isEqualTo(4.0);
        assertThat(JsonPath.<Integer>read(shop, "$.reviewCount")).isEqualTo(3);
    }

    private int statusOf(String url) throws Exception {
        return mvc.perform(get(url)).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Story 30: ratingDesc lists best first, ties newest first, unrated last, stable across cursor pages")
    void ratingDescSortsBestFirstUnratedLast() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed unrated = listed(seller);
        Listed four = listed(seller);
        Listed five = listed(seller);
        Listed alsoFour = listed(seller);
        reviewed(mvc, jdbc, four, 4, "a", 0);
        reviewed(mvc, jdbc, five, 5, "b", 0);
        reviewed(mvc, jdbc, alsoFour, 4, "c", 0);
        awaitCount(four.product(), 1);
        awaitCount(five.product(), 1);
        awaitCount(alsoFour.product(), 1);
        String shop = shopSlugOf(unrated.product());

        List<String> all = new java.util.ArrayList<>();
        String cursor = null;
        do {
            String json = body("/api/v1/products?shop=" + shop + "&sort=ratingDesc&size=1"
                    + (cursor == null ? "" : "&cursor=" + cursor));
            all.addAll(JsonPath.<List<String>>read(json, "$.content[*].id"));
            cursor = JsonPath.read(json, "$.nextCursor");
        } while (cursor != null);

        assertThat(all)
                .containsExactly(
                        five.product().toString(),
                        alsoFour.product().toString(),
                        four.product().toString(),
                        unrated.product().toString());
    }

    @Test
    @DisplayName("Story 30: a cursor from another sort, and an unknown sort, are 400")
    void cursorFromAnotherSortIs400() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed a = listed(seller);
        listed(seller);
        reviewed(mvc, jdbc, a, 5, "a", 0);
        awaitCount(a.product(), 1);
        String shop = shopSlugOf(a.product());
        String newestCursor = JsonPath.read(body("/api/v1/products?shop=" + shop + "&size=1"), "$.nextCursor");
        String ratingCursor =
                JsonPath.read(body("/api/v1/products?shop=" + shop + "&sort=ratingDesc&size=1"), "$.nextCursor");

        assertThat(statusOf("/api/v1/products?sort=ratingDesc&cursor=" + newestCursor))
                .isEqualTo(400);
        assertThat(statusOf("/api/v1/products?sort=priceAsc&cursor=" + ratingCursor))
                .isEqualTo(400);
        assertThat(statusOf("/api/v1/products?sort=ratingAsc")).isEqualTo(400);
    }
}
