package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Idempotency-Key target, Options (OPT-35/36/38/39). Not on the key list: MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class OptionIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    OptionIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private String text(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, String.class, args));
    }

    private Tokens seller;
    private UUID product;

    private void arrange() throws Exception {
        seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        product = SellerSupport.createProduct(mvc, seller, "Bare");
    }

    @Test
    @DisplayName("OPT-35: a same-key Option creation sent twice returns the same Option and keeps one")
    void sameKeyCreate() throws Exception {
        arrange();
        MockHttpServletRequestBuilder request = key(
                CatalogSupport.optionRequest(seller, product, CatalogSupport.optionBody("Size", "a", "b")), "opt35");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(send(mvc, request))).isEqualTo(seen(first));
        assertThat(count("select count(*) from product_options where product_id = ?", product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("OPT-36: a same-key Option replacement sent twice answers the same body")
    void sameKeyReplacement() throws Exception {
        arrange();
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b");
        String id = com.jayway.jsonpath.JsonPath.read(option, "$.id");
        MockHttpServletRequestBuilder request = key(
                CatalogSupport.optionPut(
                        seller,
                        product,
                        id,
                        CatalogSupport.optionPutBody("Sizes", CatalogSupport.add("a"), CatalogSupport.add("c"))),
                "opt36");
        MockHttpServletResponse first = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(send(mvc, request))).isEqualTo(seen(first));
    }

    @Test
    @DisplayName("OPT-38: concurrent same-key Option creations create one Option and answer alike")
    void concurrentSameKeyCreates() throws Exception {
        arrange();
        List<MockHttpServletResponse> r = Targets.together(
                mvc,
                key(CatalogSupport.optionRequest(seller, product, CatalogSupport.optionBody("Size", "a")), "opt38"));
        assertThat(r).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(count("select count(*) from product_options where product_id = ?", product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("OPT-39: a same-key replacement replayed after a newer Option change does not undo it")
    void replacementReplayedAfterANewerChange() throws Exception {
        arrange();
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b");
        String id = com.jayway.jsonpath.JsonPath.read(option, "$.id");
        MockHttpServletResponse first = send(
                mvc,
                key(
                        CatalogSupport.optionPut(
                                seller, product, id, CatalogSupport.optionPutBody("First", CatalogSupport.add("a"))),
                        "opt39"));
        assertThat(send(
                                mvc,
                                CatalogSupport.optionPut(
                                        seller,
                                        product,
                                        id,
                                        CatalogSupport.optionPutBody("Newer", CatalogSupport.add("a"))))
                        .getStatus())
                .isEqualTo(200);
        MockHttpServletResponse replay = send(
                mvc,
                key(
                        CatalogSupport.optionPut(
                                seller, product, id, CatalogSupport.optionPutBody("First", CatalogSupport.add("a"))),
                        "opt39"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(text("select name from product_options where product_id = ?", product))
                .isEqualTo("Newer");
    }
}
