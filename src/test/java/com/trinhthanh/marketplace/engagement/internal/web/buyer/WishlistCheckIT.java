package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.check;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.remove;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.saveOk;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

/** Asking whether a Product is saved (ticket 02, story 9; NFR 3). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistCheckIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    WishlistCheckIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Story 9: saved is true after saving and false after removing, whatever the Product's status")
    void savedTrueThenFalse() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(check(buyer, listed.product()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(false));
        saveOk(mvc, buyer, listed.product());
        mvc.perform(check(buyer, listed.product()))
                .andExpect(jsonPath("$.saved").value(true));
        CartSupport.productAction(mvc, listed, "hide");
        mvc.perform(check(buyer, listed.product()))
                .andExpect(jsonPath("$.saved").value(true));
        mvc.perform(remove(buyer, listed.product()));
        mvc.perform(check(buyer, listed.product()))
                .andExpect(jsonPath("$.saved").value(false));
    }

    @Test
    @DisplayName("Story 9: an unknown ID is false, never 404, and another Buyer's save is not seen")
    void unknownIdIsFalse() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens saver = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        saveOk(mvc, saver, listed.product());
        mvc.perform(check(other, UUID.randomUUID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(false));
        mvc.perform(check(other, listed.product()))
                .andExpect(jsonPath("$.saved").value(false));
    }
}
