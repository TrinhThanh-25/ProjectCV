package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Option endpoints: one replay test per endpoint. */
@IntegrationTest
@AutoConfigureMockMvc
class OptionIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    OptionIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private Tokens seller;
    private UUID product;

    @BeforeEach
    void arrange() throws Exception {
        seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        product = SellerSupport.createProduct(mvc, seller, "Bare");
    }

    @Test
    @DisplayName("OPT-35: a same-key Option creation sent twice returns the same Option and keeps one")
    void sameKeyCreate() throws Exception {
        MockHttpServletRequestBuilder request = keyed(
                CatalogSupport.optionRequest(seller, product, CatalogSupport.optionBody("Size", "a", "b")), "opt35");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
        assertThat(count("select count(*) from product_options where product_id = ?", product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("OPT-36: a same-key Option replacement sent twice answers the same body")
    void sameKeyReplacement() throws Exception {
        String option = CatalogSupport.createOption(mvc, seller, product, "Size", "a", "b");
        String id = com.jayway.jsonpath.JsonPath.read(option, "$.id");
        MockHttpServletRequestBuilder request = keyed(
                CatalogSupport.optionPut(
                        seller,
                        product,
                        id,
                        CatalogSupport.optionPutBody("Sizes", CatalogSupport.add("a"), CatalogSupport.add("c"))),
                "opt36");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
    }
}
