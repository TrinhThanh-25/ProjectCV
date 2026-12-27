package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.FollowSupport.check;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.followOk;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.shopId;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.unfollow;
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

/** Asking whether a Shop is followed (ticket 03, story 18; NFR 3). */
@IntegrationTest
@AutoConfigureMockMvc
class FollowCheckIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    FollowCheckIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName(
            "Story 18: following is true after following and false after unfollowing, even if the Shop is inactive")
    void followingTrueThenFalse() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID shop = shopId(mvc, listed.seller());
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(check(buyer, shop))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false));
        followOk(mvc, buyer, shop);
        mvc.perform(check(buyer, shop)).andExpect(jsonPath("$.following").value(true));
        CartSupport.deactivateShop(mvc, listed.seller());
        mvc.perform(check(buyer, shop)).andExpect(jsonPath("$.following").value(true));
        mvc.perform(unfollow(buyer, shop));
        mvc.perform(check(buyer, shop)).andExpect(jsonPath("$.following").value(false));
    }

    @Test
    @DisplayName("Story 18 and NFR 3: an unknown ID is false, never 404, and another Buyer's Follow is not seen")
    void unknownIdIsFalse() throws Exception {
        UUID shop = shopId(mvc, CartSupport.listed(mvc, db, images).seller());
        Tokens follower = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        followOk(mvc, follower, shop);
        mvc.perform(check(other, UUID.randomUUID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false));
        mvc.perform(check(other, shop)).andExpect(jsonPath("$.following").value(false));
    }
}
