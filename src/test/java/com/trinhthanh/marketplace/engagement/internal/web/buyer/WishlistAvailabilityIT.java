package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.list;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.saveOk;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A saved Product that stops being buyable stays on the Wishlist, flagged (ticket 02, story 7). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistAvailabilityIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    WishlistAvailabilityIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private interface Change {
        void apply(Listed listed) throws Exception;
    }

    /** Saves a fresh Product, lets {@code change} break it, and checks the flag ({@code null} means purchasable). */
    private void flagged(Change change, @Nullable String reason) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        saveOk(mvc, buyer, listed.product());
        change.apply(listed);
        mvc.perform(list(buyer, ""))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].purchasable").value(reason == null))
                .andExpect(jsonPath("$.content[0].unavailableReason").value(reason));
    }

    @Test
    @DisplayName("Story 7: a hidden Product is flagged PRODUCT_UNAVAILABLE")
    void hiddenProductIsFlagged() throws Exception {
        flagged(listed -> CartSupport.productAction(mvc, listed, "hide"), "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 7: an archived Product is flagged PRODUCT_UNAVAILABLE")
    void archivedProductIsFlagged() throws Exception {
        flagged(listed -> CartSupport.productAction(mvc, listed, "archive"), "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 7: a deactivated Shop is flagged SHOP_UNAVAILABLE")
    void inactiveShopIsFlagged() throws Exception {
        flagged(listed -> CartSupport.deactivateShop(mvc, listed.seller()), "SHOP_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 7: nothing on hand in any Variant is flagged OUT_OF_STOCK")
    void soldOutIsFlagged() throws Exception {
        flagged(listed -> CartSupport.setOnHand(mvc, listed, 0, 0), "OUT_OF_STOCK");
    }

    @Test
    @DisplayName("Story 23: a hidden Product that is also sold out is PRODUCT_UNAVAILABLE")
    void hiddenBeatsOutOfStock() throws Exception {
        flagged(
                listed -> {
                    CartSupport.setOnHand(mvc, listed, 0, 0);
                    CartSupport.productAction(mvc, listed, "hide");
                },
                "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 23: a sold-out Product of a deactivated Shop is SHOP_UNAVAILABLE")
    void inactiveShopBeatsOutOfStock() throws Exception {
        flagged(
                listed -> {
                    CartSupport.setOnHand(mvc, listed, 0, 0);
                    CartSupport.deactivateShop(mvc, listed.seller());
                },
                "SHOP_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 7: a purchasable item has no reason, and one Variant with stock is enough")
    void purchasableHasNoReason() throws Exception {
        flagged(listed -> {}, null);
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        saveOk(mvc, buyer, listed.product());
        CartSupport.setOnHand(mvc, listed, 0, 0);
        mvc.perform(list(buyer, ""))
                .andExpect(jsonPath("$.content[0].purchasable").value(true))
                .andExpect(jsonPath("$.content[0].unavailableReason").value((Object) null));
    }
}
