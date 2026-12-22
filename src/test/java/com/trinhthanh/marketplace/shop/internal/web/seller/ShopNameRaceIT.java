package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent creates of one name by different Sellers (seller-shop, ticket 03, story 10). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopNameRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    ShopNameRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("Concurrent creates of one name give exactly one 201 and the rest 409 SHOP_NAME_TAKEN")
    void oneWinnerPerName() throws Exception {
        // given
        List<Tokens> sellers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            sellers.add(SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail()));
        }

        // when
        List<String> results = RaceSupport.raceAll(sellers.stream()
                .<java.util.concurrent.Callable<String>>map(seller -> () -> {
                    var response = mvc.perform(SellerSupport.createShopRequest(seller, "Same Name"))
                            .andReturn()
                            .getResponse();
                    return response.getStatus() == 201
                            ? "201"
                            : response.getStatus() + " "
                                    + response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", "$1");
                })
                .toList());

        // then
        assertThat(results.stream().filter("201"::equals)).hasSize(1);
        assertThat(results.stream().filter("409 SHOP_NAME_TAKEN"::equals)).hasSize(4);
        assertThat(jdbc.queryForObject("select count(*) from shops", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Concurrent renames to one name give exactly one 200 and the rest 409 SHOP_NAME_TAKEN")
    void concurrentRenames() throws Exception {
        // given
        List<Tokens> sellers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
            assertThat(SellerSupport.createShop(mvc, seller, "Before " + i)).isEqualTo(201);
            sellers.add(seller);
        }

        // when
        List<String> results = RaceSupport.raceAll(sellers.stream()
                .<java.util.concurrent.Callable<String>>map(seller -> () -> {
                    var response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                            "/api/v1/seller/shop")
                                    .header(org.springframework.http.HttpHeaders.AUTHORIZATION, seller.bearer())
                                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                    .content("""
                                            {"name":"Target","addressLine":"%s"}""".formatted(SellerSupport.ADDRESS)))
                            .andReturn()
                            .getResponse();
                    return response.getStatus() == 200
                            ? "200"
                            : response.getStatus() + " "
                                    + response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", "$1");
                })
                .toList());

        // then
        assertThat(results.stream().filter("200"::equals)).hasSize(1);
        assertThat(results.stream().filter("409 SHOP_NAME_TAKEN"::equals)).hasSize(4);
        assertThat(jdbc.queryForObject("select count(*) from shops where lower(name) = 'target'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Keyed concurrent creates whose names fold to one slug both give 201, with different slugs")
    void keyedFoldedNamesBothCreate() throws Exception {
        // given
        Tokens first = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        Tokens second = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());

        // when
        List<Integer> statuses = RaceSupport.raceAll(List.<java.util.concurrent.Callable<Integer>>of(
                () -> VerifyResetSupport.status(
                        mvc, VerifyResetSupport.keyed(SellerSupport.createShopRequest(first, "Hoa Hồng"), "race-a")),
                () -> VerifyResetSupport.status(
                        mvc,
                        VerifyResetSupport.keyed(SellerSupport.createShopRequest(second, "Hoa Hong!"), "race-b"))));

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(jdbc.queryForList("select slug from shops", String.class))
                .containsExactlyInAnyOrder("hoa-hong", "hoa-hong-2");
    }
}
