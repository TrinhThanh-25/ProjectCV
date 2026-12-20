package com.trinhthanh.marketplace.shop.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** P2 rules of Shops (SHP-06/15/39/43/44). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopRulesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    ShopRulesIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private int status(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder request) {
        return () -> status(request);
    }

    private String text(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, String.class, args));
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private MockHttpServletRequestBuilder shopAction(Tokens seller, String action) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/seller/shop/" + action)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    @Test
    @DisplayName("SHP-06/15: a Shop name is trimmed and a blank description is stored as null")
    void shopNameAndDescriptionNormalised() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        assertThat(status(SellerSupport.createShopWithBody(seller, """
                {"name":"  Cửa Hàng Mới  ","description":"   ","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS))))
                .isEqualTo(201);
        assertThat(text("select name from shops")).isEqualTo("Cửa Hàng Mới");
        assertThat(jdbc.queryForObject("select description from shops", String.class))
                .isNull();
    }

    @Test
    @DisplayName(
            "SHP-39: a Shop creation racing a rename to the same name has one winner and one SHOP_NAME_TAKEN, no 5xx")
    void createRacingRenameToTheSameName() throws Exception {
        Tokens owner = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Tokens other = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        List<Integer> r = RaceSupport.raceAll(List.of(
                call(put("/api/v1/seller/shop")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Gamma","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS))),
                call(SellerSupport.createShopRequest(other, "Gamma"))));
        assertThat(r).allSatisfy(c -> assertThat(c).isLessThan(500).isNotEqualTo(0));
        assertThat(count("select count(*) from shops where lower(name) = 'gamma'"))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("SHP-43: concurrent deactivations of an ACTIVE Shop all answer 200 (setting the held status succeeds)")
    void concurrentDeactivations() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(RaceSupport.raceAll(
                        List.of(call(shopAction(seller, "deactivate")), call(shopAction(seller, "deactivate")))))
                .containsExactly(200, 200);
        assertThat(text("select status from shops")).isEqualTo("INACTIVE");
    }

    @Test
    @DisplayName("SHP-44: concurrent reactivations of an INACTIVE Shop all answer 200")
    void concurrentReactivations() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(status(shopAction(seller, "deactivate"))).isEqualTo(200);
        assertThat(RaceSupport.raceAll(
                        List.of(call(shopAction(seller, "reactivate")), call(shopAction(seller, "reactivate")))))
                .containsExactly(200, 200);
        assertThat(text("select status from shops")).isEqualTo("ACTIVE");
    }
}
