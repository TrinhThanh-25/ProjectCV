package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.remove;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.saveOk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Removing a Product from the Wishlist (ticket 02, story 4; NFR 11). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistRemoveIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    WishlistRemoveIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Story 4: removing an item hard-deletes it, and leaves another Buyer's alone")
    void removesItem() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        saveOk(mvc, buyer, listed.product());
        saveOk(mvc, other, listed.product());
        mvc.perform(remove(buyer, listed.product())).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from wishlist_items", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select count(*) from wishlist_items where product_id = ?::uuid",
                        Integer.class,
                        listed.product().toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 4: removing what is not there is 204, even for an unknown Product")
    void removingAbsentIs204() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        saveOk(mvc, buyer, listed.product());
        mvc.perform(remove(buyer, listed.product())).andExpect(status().isNoContent());
        mvc.perform(remove(buyer, listed.product())).andExpect(status().isNoContent());
        mvc.perform(remove(buyer, UUID.randomUUID())).andExpect(status().isNoContent());
    }
}
