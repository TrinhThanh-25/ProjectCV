package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.idempotencytarget.Targets.key;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.seen;
import static com.trinhthanh.marketplace.idempotencytarget.Targets.send;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Idempotency-Key target, Seller Shop (SHP-56/57/58/61). Create, PUT and state actions take no key: MISSING_CAPABILITY. */
@Tag("idempotency-target")
@IntegrationTest
@AutoConfigureMockMvc
class ShopIdempotencyTargetIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    ShopIdempotencyTargetIT(MockMvc mvc, JdbcTemplate jdbc) {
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
        MockHttpServletRequestBuilder request = key(SellerSupport.createShopRequest(seller, "Keyed Shop"), "shp56");
        MockHttpServletResponse first = send(mvc, request);
        MockHttpServletResponse second = send(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(jdbc.queryForObject("select count(*) from shops", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("SHP-57/61: a same-key profile replacement replayed after a newer one does not revert it")
    void replacementReplayedAfterANewerOne() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse first = send(mvc, key(replace(seller, "First Name"), "shp57"));
        assertThat(send(mvc, replace(seller, "Newer Name")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(replace(seller, "First Name"), "shp57"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(shopColumn("name")).isEqualTo("Newer Name");
    }

    @Test
    @DisplayName("SHP-58/61: a same-key deactivation replayed after a reactivation does not deactivate the Shop again")
    void deactivationReplayedAfterAReactivation() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        MockHttpServletResponse first = send(mvc, key(action(seller, "deactivate"), "shp58"));
        assertThat(send(mvc, action(seller, "reactivate")).getStatus()).isEqualTo(200);
        MockHttpServletResponse replay = send(mvc, key(action(seller, "deactivate"), "shp58"));
        assertThat(seen(replay)).isEqualTo(seen(first));
        assertThat(shopColumn("status")).isEqualTo("ACTIVE");
    }
}
