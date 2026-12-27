package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static com.trinhthanh.marketplace.testsupport.CartSupport.select;
import static com.trinhthanh.marketplace.testsupport.CartSupport.selectAll;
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

/** Selecting Cart items (ticket 02, stories 14, 15, 16). */
@IntegrationTest
@AutoConfigureMockMvc
class CartSelectionIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartSelectionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 14: deselecting one item drops it from the totals")
    void deselectingOneDropsItFromTotals() throws Exception {
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, first.variant(), 1);
        addOk(mvc, buyer, second.variant(), 1);
        mvc.perform(select(buyer, firstItem(mvc, buyer), false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(1))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("100000"));
    }

    @Test
    @DisplayName("Story 15: select all and deselect all")
    void selectAllAndDeselectAll() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 2);
        mvc.perform(selectAll(buyer, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(0));
        mvc.perform(selectAll(buyer, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(1))
                .andExpect(jsonPath("$.selectedQuantity").value(2));
    }

    @Test
    @DisplayName("Story 15: select all on an empty Cart is 200")
    void selectAllOnEmptyCart() throws Exception {
        mvc.perform(selectAll(buyer(), true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(0));
    }

    @Test
    @DisplayName("Story 16: another User's item answers like an unknown one")
    void otherUsersItemIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens owner = buyer();
        addOk(mvc, owner, listed.variant(), 1);
        UUID itemId = firstItem(mvc, owner);
        Tokens other = buyer();
        String foreign = mvc.perform(select(other, itemId, false))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CART_ITEM_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(select(other, UUID.randomUUID(), false))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(strip(foreign)).isEqualTo(strip(unknown));
    }

    private static String strip(String body) {
        return body.replaceAll("\"(traceId|timestamp|path|instance)\":\"[^\"]*\",?", "");
    }

    @Test
    @DisplayName("Story 22: an item that cannot be bought can be selected and stays out of the totals")
    void unpurchasableItemCanBeSelected() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        UUID itemId = firstItem(mvc, buyer);
        mvc.perform(select(buyer, itemId, false)).andExpect(status().isOk());
        CartSupport.deactivateShop(mvc, listed.seller());
        mvc.perform(select(buyer, itemId, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items[0].selected").value(true))
                .andExpect(jsonPath("$.shops[0].items[0].purchasable").value(false))
                .andExpect(jsonPath("$.selectedCount").value(0))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("0"));
    }
}
