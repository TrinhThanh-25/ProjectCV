package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static com.trinhthanh.marketplace.testsupport.CartSupport.setQuantity;
import static org.assertj.core.api.Assertions.assertThat;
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

/** Setting a Cart item's quantity (ticket 02, stories 11, 12, 16; NFR 6). */
@IntegrationTest
@AutoConfigureMockMvc
class CartQuantityIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartQuantityIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 11: sets the quantity")
    void setsQuantity() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        mvc.perform(setQuantity(buyer, firstItem(mvc, buyer), 3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(3));
    }

    @Test
    @DisplayName("Story 11: a raise above what is available is refused")
    void raiseAboveAvailableIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        mvc.perform(setQuantity(buyer, firstItem(mvc, buyer), 4))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_QUANTITY_EXCEEDS_STOCK"));
    }

    @Test
    @DisplayName("Story 12: lowering to the available quantity clears EXCEEDS_STOCK")
    void loweringClearsExceedsStock() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 3);
        CartSupport.setOnHand(mvc, listed, 0, 2);
        mvc.perform(setQuantity(buyer, firstItem(mvc, buyer), 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items[0].purchasable").value(true));
    }

    @Test
    @DisplayName("NFR 6: a quantity below 1 is a validation error")
    void quantityBelowOneIs400() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        mvc.perform(setQuantity(buyer, firstItem(mvc, buyer), 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("Story 16: another User's item answers like an unknown one")
    void otherUsersItemIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens owner = buyer();
        addOk(mvc, owner, listed.variant(), 1);
        UUID itemId = firstItem(mvc, owner);
        Tokens other = buyer();
        String foreign = mvc.perform(setQuantity(other, itemId, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CART_ITEM_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(setQuantity(other, UUID.randomUUID(), 1))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(strip(foreign)).isEqualTo(strip(unknown));
    }

    private static String strip(String body) {
        return body.replaceAll("\"(traceId|timestamp|path|instance)\":\"[^\"]*\",?", "");
    }
}
