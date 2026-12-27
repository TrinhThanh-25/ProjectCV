package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** An item that stops being buyable stays in the Cart, flagged, and out of the totals (ticket 01, story 9; NFR 11). */
@IntegrationTest
@AutoConfigureMockMvc
class CartAvailabilityIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartAvailabilityIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    /** Adds 2 of a fresh Variant for a fresh Buyer, lets {@code change} break it, and checks the flag and the totals. */
    private void flagged(Change change, String reason) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        addOk(mvc, buyer, listed.variant(), 2);
        change.apply(listed);
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].purchasable").value(false))
                .andExpect(jsonPath("$.shops[0].items[0].unavailableReason").value(reason))
                .andExpect(jsonPath("$.shops[0].subtotal.amount").value("0"))
                .andExpect(jsonPath("$.selectedCount").value(0))
                .andExpect(jsonPath("$.selectedQuantity").value(0))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("0"));
    }

    private interface Change {
        void apply(Listed listed) throws Exception;
    }

    @Test
    @DisplayName("Story 9: a hidden Product is flagged PRODUCT_UNAVAILABLE and left out of the totals")
    void hiddenProductIsFlagged() throws Exception {
        flagged(listed -> CartSupport.productAction(mvc, listed, "hide"), "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 9: a deactivated Shop is flagged SHOP_UNAVAILABLE and left out of the totals")
    void inactiveShopIsFlagged() throws Exception {
        flagged(listed -> CartSupport.deactivateShop(mvc, listed.seller()), "SHOP_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 9: nothing on hand is flagged OUT_OF_STOCK and left out of the totals")
    void outOfStockIsFlagged() throws Exception {
        flagged(listed -> CartSupport.setOnHand(mvc, listed, 0, 0), "OUT_OF_STOCK");
    }

    @Test
    @DisplayName("Story 9: a quantity above what is available is flagged EXCEEDS_STOCK and left out of the totals")
    void quantityAboveAvailableIsFlagged() throws Exception {
        flagged(listed -> CartSupport.setOnHand(mvc, listed, 0, 1), "EXCEEDS_STOCK");
    }

    @Test
    @DisplayName("Story 23: a hidden Product beats nothing on hand")
    void productReasonBeatsStock() throws Exception {
        flagged(
                listed -> {
                    CartSupport.productAction(mvc, listed, "hide");
                    CartSupport.setOnHand(mvc, listed, 0, 0);
                },
                "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 23: a deactivated Shop beats nothing on hand")
    void shopReasonBeatsStock() throws Exception {
        flagged(
                listed -> {
                    CartSupport.deactivateShop(mvc, listed.seller());
                    CartSupport.setOnHand(mvc, listed, 0, 0);
                },
                "SHOP_UNAVAILABLE");
    }
}
