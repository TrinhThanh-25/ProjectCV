package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.save;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Parallel saves of one Product (ticket 02, NFR 7; contended write: the {@code (user_id, product_id)} uniqueness). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistAddRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    WishlistAddRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("NFR 7: parallel saves of one Product all answer 204 and leave one row")
    void parallelSavesLeaveOneRow() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        List<Integer> statuses = RaceSupport.raceAll(
                8,
                () -> mvc.perform(save(buyer, listed.product()))
                        .andReturn()
                        .getResponse()
                        .getStatus());
        assertThat(statuses).containsOnly(204);
        assertThat(jdbc.queryForObject(
                        "select count(*) from wishlist_items where user_id = ?::uuid", Integer.class, db.userId(email)))
                .isEqualTo(1);
    }
}
