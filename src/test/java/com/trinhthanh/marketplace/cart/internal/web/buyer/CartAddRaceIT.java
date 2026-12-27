package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.add;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Parallel adds of one Variant (ticket 01, NFR 7; contended write: the {@code (user_id, variant_id)} uniqueness). */
@IntegrationTest
@AutoConfigureMockMvc
class CartAddRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartAddRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Parallel adds of one Variant leave one item whose quantity is the sum")
    void parallelAddsOfOneVariantSum() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 50);
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        List<Integer> statuses = RaceSupport.raceAll(
                8,
                () -> mvc.perform(add(buyer, listed.variant(), 2))
                        .andReturn()
                        .getResponse()
                        .getStatus());
        assertThat(statuses).containsOnly(200);
        assertThat(jdbc.queryForList(
                        "select quantity from cart_items where user_id = ?::uuid", Integer.class, db.userId(email)))
                .containsExactly(16);
        assertThat(Objects.requireNonNull(jdbc.queryForObject(
                        "select count(*) from cart_items where user_id = ?::uuid", Integer.class, db.userId(email))))
                .isEqualTo(1);
    }
}
