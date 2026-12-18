package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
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
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Idempotency-Key target, Products and publication (PRD-38/39/43/44, PUB-46/49/53/54/55). Not on the key list: MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class ProductIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ProductIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private String text(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, String.class, args));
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
        return text("select status from products where id = ?", s.product());
    }

    @Test
    @DisplayName("PRD-38: a same-key Product creation sent twice returns the same Product id")
    void sameKeyCreate() throws Exception {
        Tokens t = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletRequestBuilder request = key(createProduct(t, images.confirmedJpeg(t), "Áo"), "prd38");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(count("select count(*) from products")).isEqualTo(1);
        assertThat(count("select count(*) from product_images")).isEqualTo(1);
    }

    @Test
    @DisplayName("PRD-39: concurrent same-key Product creations create one Product")
    void concurrentSameKeyCreates() throws Exception {
        Tokens t = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        List<MockHttpServletResponse> r =
                Targets.together(mvc, key(createProduct(t, images.confirmedJpeg(t), "Áo"), "prd39"));
        assertThat(r).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(count("select count(*) from products")).isEqualTo(1);
    }

    @Test
    @DisplayName("PRD-43: a same-key replacement sent twice answers the same body")
    void sameKeyReplacement() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = key(putProduct(s, "Renamed"), "prd43");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(seen(send(mvc, request))).isEqualTo(seen(first));
        assertThat(first.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("PRD-44: a same-key replacement replayed after a later edit does not overwrite it")
    void replacementReplayedAfterALaterEdit() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletResponse first = send(mvc, key(putProduct(s, "First"), "prd44"));
        assertThat(send(mvc, putProduct(s, "Later")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(putProduct(s, "First"), "prd44"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(text("select name from products where id = ?", s.product())).isEqualTo("Later");
    }

    @Test
    @DisplayName("PUB-46: a same-key publish sent twice answers the same body and publishes once")
    void sameKeyPublish() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = key(action(s, "publish"), "pub46");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(seen(send(mvc, request))).isEqualTo(seen(first));
        assertThat(first.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("PUB-49: concurrent same-key publishes answer the same body")
    void concurrentSameKeyPublishes() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        List<MockHttpServletResponse> r = Targets.together(mvc, key(action(s, "publish"), "pub49"));
        assertThat(seen(r.get(1))).isEqualTo(seen(r.get(0)));
        assertThat(status(s)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("PUB-53: a same-key publish replayed after a newer hide does not publish again")
    void publishReplayedAfterAHide() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletResponse first = send(mvc, key(action(s, "publish"), "pub53"));
        assertThat(send(mvc, action(s, "hide")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(action(s, "publish"), "pub53"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(status(s)).isEqualTo("HIDDEN");
    }

    @Test
    @DisplayName("PUB-54: a same-key hide replayed after a newer publish does not hide again")
    void hideReplayedAfterAPublish() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThat(send(mvc, action(s, "publish")).getStatus()).isEqualTo(200);
        MockHttpServletResponse first = send(mvc, key(action(s, "hide"), "pub54"));
        assertThat(send(mvc, action(s, "publish")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(action(s, "hide"), "pub54"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(status(s)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName(
            "PUB-55: a same-key publish replayed after an archive answers as the first did and the Product stays ARCHIVED")
    void publishReplayedAfterAnArchive() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletResponse first = send(mvc, key(action(s, "publish"), "pub55"));
        assertThat(send(mvc, action(s, "archive")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(action(s, "publish"), "pub55"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(status(s)).isEqualTo("ARCHIVED");
    }
}
