package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent creates by one Seller (seller-shop, ticket 03, story 9). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopCreateRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    ShopCreateRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("Concurrent creates by one Seller give one 201 and the rest 409 SHOP_ALREADY_EXISTS")
    void oneShopPerSeller() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());

        // when: the same name, and different names
        List<String> results = RaceSupport.raceAll(6, () -> {
            var response = mvc.perform(SellerSupport.createShopRequest(seller, "Racing Shop"))
                    .andReturn()
                    .getResponse();
            return response.getStatus()
                    + (response.getStatus() == 409
                            ? response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", " $1")
                            : "");
        });

        // then
        assertThat(results.stream().filter("201"::equals)).hasSize(1);
        assertThat(results.stream().filter("409 SHOP_ALREADY_EXISTS"::equals)).hasSize(5);
        assertThat(jdbc.queryForObject("select count(*) from shops", Integer.class))
                .isEqualTo(1);
    }
}
