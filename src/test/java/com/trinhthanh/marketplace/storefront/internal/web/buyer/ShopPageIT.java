package com.trinhthanh.marketplace.storefront.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.StorefrontSupport;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The public Shop page (storefront-browse, ticket 04, stories 8-9). Pages are eventually consistent: tests wait. */
@IntegrationTest
@AutoConfigureMockMvc
class ShopPageIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final JdbcTemplate jdbc;

    ShopPageIT(MockMvc mvc, JdbcTemplate jdbc) {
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

    private int status(String slug) throws Exception {
        return mvc.perform(get("/api/v1/shops/" + slug))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private String await(String slug, int status) throws Exception {
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> status(slug) == status);
        return mvc.perform(get("/api/v1/shops/" + slug))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private void shopAction(Tokens seller, String action) throws Exception {
        mvc.perform(post("/api/v1/seller/shop/" + action).header(HttpHeaders.AUTHORIZATION, seller.bearer()));
    }

    @Test
    @DisplayName("Story 8: a Shop with two active Products and one hidden shows activeProductCount 2")
    void visibleShopIsShown() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo one");
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo two");
        String hidden = StorefrontSupport.publishedProduct(mvc, images, seller, "Áo three");
        StorefrontSupport.hide(mvc, seller, productIdOf(hidden));

        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(JsonPath.<Integer>read(await(slug, 200), "$.activeProductCount"))
                        .isEqualTo(2));

        String body = await(slug, 200);
        assertThat(JsonPath.<String>read(body, "$.slug")).isEqualTo(slug);
        assertThat(JsonPath.<String>read(body, "$.addressLine")).isEqualTo(SellerSupport.ADDRESS);
        assertThat(JsonPath.<String>read(body, "$.joinedAt")).isNotBlank();
    }

    @Test
    @DisplayName("Story 9: a Shop with no active Product is 404 until its first Product is published")
    void shopWithoutActiveProductIs404() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> !jdbc.queryForList("select 1 from storefront_shops where slug = ?", slug)
                        .isEmpty());
        assertThat(status(slug)).isEqualTo(404);

        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo first");

        await(slug, 200);
    }

    @Test
    @DisplayName("Story 9: a deactivated Shop is 404, and reactivating it shows it again")
    void deactivatedShopIs404() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo deact");
        await(slug, 200);

        shopAction(seller, "deactivate");
        await(slug, 404);

        shopAction(seller, "reactivate");
        await(slug, 200);
    }

    @Test
    @DisplayName("Story 9: an unknown Slug is 404 STOREFRONT_SHOP_NOT_FOUND")
    void unknownSlugIs404() throws Exception {
        assertThat(JsonPath.<String>read(await("no-such-shop", 404), "$.code")).isEqualTo("STOREFRONT_SHOP_NOT_FOUND");
    }

    @Test
    @DisplayName("NFR 2: a hidden Shop's 404 and an unknown Slug's 404 have the same status, code, title and detail")
    void unknownAndHiddenAnswerAlike() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo alike");
        await(slug, 200);
        shopAction(seller, "deactivate");

        String hidden = await(slug, 404);
        String unknown = await("no-such-shop", 404);

        for (String field : List.of("$.status", "$.code", "$.title", "$.detail")) {
            assertThat(JsonPath.<Object>read(hidden, field)).isEqualTo(JsonPath.<Object>read(unknown, field));
        }
    }

    @Test
    @DisplayName("NFR 3: the response holds only the public fields")
    void responseHasNoPrivateFields() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo fields");

        String body = await(slug, 200);

        assertThat(JsonPath.<Map<String, Object>>read(body, "$").keySet())
                .containsExactlyInAnyOrder(
                        "id",
                        "slug",
                        "name",
                        "description",
                        "addressLine",
                        "logo",
                        "banner",
                        "joinedAt",
                        "activeProductCount",
                        "followerCount",
                        "rating",
                        "reviewCount");
    }

    @Test
    @DisplayName("A Shop edit shows on its page")
    void profileEditIsShown() throws Exception {
        Tokens seller = seller();
        String slug = shopSlug(seller);
        StorefrontSupport.publishedProduct(mvc, images, seller, "Áo edit");
        await(slug, 200);

        mvc.perform(put("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Renamed shop","description":"New words","addressLine":"99 Le Loi, District 1, Ho Chi Minh City"}"""));

        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            String body = mvc.perform(get("/api/v1/shops/" + slug))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(JsonPath.<String>read(body, "$.name")).isEqualTo("Renamed shop");
            assertThat(JsonPath.<String>read(body, "$.description")).isEqualTo("New words");
            assertThat(JsonPath.<String>read(body, "$.addressLine")).startsWith("99 Le Loi");
        });
    }

    @Test
    @DisplayName("NFR 7: the page runs the same number of queries for one Product and for three")
    void queryCountIsFixed() throws Exception {
        Tokens one = seller();
        Tokens three = seller();
        StorefrontSupport.publishedProduct(mvc, images, one, "Áo q1");
        for (String n : List.of("Áo q2", "Áo q3", "Áo q4")) {
            StorefrontSupport.publishedProduct(mvc, images, three, n);
        }
        String oneSlug = shopSlug(one);
        String threeSlug = shopSlug(three);
        await(oneSlug, 200);
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(JsonPath.<Integer>read(await(threeSlug, 200), "$.activeProductCount"))
                        .isEqualTo(3));

        int a = QueryCounter.count(() -> mvc.perform(get("/api/v1/shops/" + oneSlug)));
        int b = QueryCounter.count(() -> mvc.perform(get("/api/v1/shops/" + threeSlug)));

        assertThat(b).isEqualTo(a);
    }

    private UUID productIdOf(String slug) {
        return jdbc.queryForList("select id from products where slug = ?", UUID.class, slug)
                .getFirst();
    }
}
