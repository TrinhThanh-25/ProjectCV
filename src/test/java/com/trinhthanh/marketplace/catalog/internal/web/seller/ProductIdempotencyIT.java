package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures.Setup;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Product and publication endpoints: one replay test per endpoint. */
@IntegrationTest
@AutoConfigureMockMvc
class ProductIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ProductIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private static MockHttpServletRequestBuilder createProduct(Tokens t, UUID image, String name) {
        return post("/api/v1/seller/products")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","categoryId":"%s","imageIds":["%s"]}""".formatted(name, SeededCategories.LEAF, image));
    }

    private static MockHttpServletRequestBuilder putProduct(Setup s, String name) {
        return put("/api/v1/seller/products/" + s.product())
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","categoryId":"%s","imageIds":["%s"]}""".formatted(name, SeededCategories.LEAF, s.image()));
    }

    private String status(Setup s) {
        return IdentityDb.text(jdbc, "select status from products where id = ?", s.product());
    }

    @Test
    @DisplayName("A keyed create that loses a Slug race retries, stores one key, and replays the Product it made")
    void keyedCreateRetriesSlugConflict() throws Exception {
        Tokens keyed = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Tokens other = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        String name = "q" + UUID.randomUUID().toString().replace("-", "");
        MockHttpServletRequestBuilder request =
                keyed(createProduct(keyed, images.confirmedJpeg(keyed), name), "slug-" + name);
        MockHttpServletRequestBuilder rival = createProduct(other, images.confirmedJpeg(other), name);

        List<Integer> statuses = RaceSupport.raceAll(List.<Callable<Integer>>of(
                () -> response(mvc, request).getStatus(),
                () -> response(mvc, rival).getStatus()));

        assertThat(statuses).containsExactly(201, 201);
        assertThat(jdbc.queryForList("select slug from products where slug like ?", String.class, name + "%"))
                .containsExactlyInAnyOrder(name, name + "-2");
        MockHttpServletResponse replay = response(mvc, request);
        assertThat(replay.getStatus()).isEqualTo(201);
        assertThat(IdentityDb.count(jdbc, "select count(*) from products where slug like '" + name + "%'"))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("PRD-38: a same-key Product creation sent twice returns the same Product id")
    void sameKeyCreate() throws Exception {
        Tokens t = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletRequestBuilder request = keyed(createProduct(t, images.confirmedJpeg(t), "Áo"), "prd38");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(IdentityDb.count(jdbc, "select count(*) from products")).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from product_images"))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("PRD-43: a same-key replacement sent twice answers the same body")
    void sameKeyReplacement() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = keyed(putProduct(s, "Renamed"), "prd43");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
        assertThat(first.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("PUB-46: a same-key publish sent twice answers the same body and publishes once")
    void sameKeyPublish() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = keyed(action(s, "publish"), "pub46");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
        assertThat(first.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("PUB-54: a same-key hide replayed after a newer publish does not hide again")
    void hideReplayedAfterAPublish() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThat(response(mvc, action(s, "publish")).getStatus()).isEqualTo(200);
        MockHttpServletResponse first = response(mvc, keyed(action(s, "hide"), "pub54"));
        assertThat(response(mvc, action(s, "publish")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = response(mvc, keyed(action(s, "hide"), "pub54"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(status(s)).isEqualTo("ACTIVE");
    }
}
