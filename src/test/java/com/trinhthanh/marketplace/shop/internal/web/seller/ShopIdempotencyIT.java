package com.trinhthanh.marketplace.shop.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Seller Shop endpoints: one replay test per endpoint. */
@IntegrationTest
@AutoConfigureMockMvc
class ShopIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    ShopIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder replace(Tokens t, String name) {
        return put("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","addressLine":"%s"}""".formatted(name, SellerSupport.ADDRESS));
    }

    private static MockHttpServletRequestBuilder action(Tokens t, String action) {
        return post("/api/v1/seller/shop/" + action).header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private String shopColumn(String column) {
        return Objects.requireNonNull(jdbc.queryForObject("select " + column + " from shops", String.class));
    }

    @Test
    @DisplayName("SHP-56: a same-key Shop creation sent twice answers the same 201 and keeps one Shop")
    void sameKeyCreation() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        MockHttpServletRequestBuilder request = keyed(SellerSupport.createShopRequest(seller, "Keyed Shop"), "shp56");
        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(jdbc.queryForObject("select count(*) from shops", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("SHP-57/61: a same-key profile replacement replayed after a newer one does not revert it")
    void replacementReplayedAfterANewerOne() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse first = response(mvc, keyed(replace(seller, "First Name"), "shp57"));
        assertThat(response(mvc, replace(seller, "Newer Name")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = response(mvc, keyed(replace(seller, "First Name"), "shp57"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(shopColumn("name")).isEqualTo("Newer Name");
    }

    @Test
    @DisplayName("SHP-58/61: a same-key deactivation replayed after a reactivation does not deactivate the Shop again")
    void deactivationReplayedAfterAReactivation() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse first = response(mvc, keyed(action(seller, "deactivate"), "shp58"));
        assertThat(response(mvc, action(seller, "reactivate")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = response(mvc, keyed(action(seller, "deactivate"), "shp58"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(shopColumn("status")).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("A keyed Shop creation with a taken name answers 409 SHOP_NAME_TAKEN, as without a key")
    void keyedTakenNameIs409() throws Exception {
        Tokens other = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        assertThat(SellerSupport.createShop(mvc, other, "Taken Name")).isEqualTo(201);
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse answer =
                response(mvc, keyed(SellerSupport.createShopRequest(seller, "Taken Name"), "shp-taken"));
        assertThat(answer.getStatus()).isEqualTo(409);
        assertThat(answer.getContentAsString()).contains("SHOP_NAME_TAKEN");
    }

    @Test
    @DisplayName("A keyed Shop creation by a Seller who has a Shop answers 409 SHOP_ALREADY_EXISTS")
    void keyedSecondShopIs409() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse answer =
                response(mvc, keyed(SellerSupport.createShopRequest(seller, "Another Shop"), "shp-second"));
        assertThat(answer.getStatus()).isEqualTo(409);
        assertThat(answer.getContentAsString()).contains("SHOP_ALREADY_EXISTS");
    }

    @Test
    @DisplayName("The same key with another Shop body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void sameKeyOtherBodyIs422() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        assertThat(response(mvc, keyed(SellerSupport.createShopRequest(seller, "One Name"), "shp-body"))
                        .getStatus())
                .isEqualTo(201);
        MockHttpServletResponse other =
                response(mvc, keyed(SellerSupport.createShopRequest(seller, "Other Name"), "shp-body"));
        assertThat(other.getStatus()).isEqualTo(422);
        assertThat(other.getContentAsString()).contains("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
    }
}
