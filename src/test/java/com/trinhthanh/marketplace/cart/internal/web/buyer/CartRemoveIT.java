package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.CartSupport.remove;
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

/** Removing a Cart item (ticket 02, stories 13, 16; NFR 13). */
@IntegrationTest
@AutoConfigureMockMvc
class CartRemoveIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final JdbcTemplate jdbc;

    CartRemoveIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 13: removing an item deletes its row")
    void removesItem() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        UUID itemId = firstItem(mvc, buyer);
        mvc.perform(remove(buyer, itemId)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from cart_items where id = ?", Long.class, itemId))
                .isZero();
        mvc.perform(getCart(buyer)).andExpect(jsonPath("$.shops.length()").value(0));
    }

    @Test
    @DisplayName("Story 16: another User's item answers like an unknown one")
    void otherUsersItemIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens owner = buyer();
        addOk(mvc, owner, listed.variant(), 1);
        UUID itemId = firstItem(mvc, owner);
        Tokens other = buyer();
        String foreign = mvc.perform(remove(other, itemId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CART_ITEM_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(remove(other, UUID.randomUUID()))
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
