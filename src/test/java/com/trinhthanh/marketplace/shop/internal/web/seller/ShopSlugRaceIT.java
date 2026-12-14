package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent creates whose different names fold to one slug (seller-shop, ticket 03, story 15). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopSlugRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    ShopSlugRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("Two concurrent creates whose names fold to one slug both succeed, with different slugs")
    void bothSucceedWithDifferentSlugs() throws Exception {
        // given
        Tokens first = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        Tokens second = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
        List<Callable<Integer>> tasks = List.of(
                () -> SellerSupport.createShop(mvc, first, "Hoa Hồng"),
                () -> SellerSupport.createShop(mvc, second, "Hoa Hong!"));

        // when
        List<Integer> statuses = RaceSupport.raceAll(tasks);

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(jdbc.queryForList("select slug from shops", String.class))
                .containsExactlyInAnyOrder("hoa-hong", "hoa-hong-2");
    }
}
