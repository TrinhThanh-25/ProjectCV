package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;
import static com.trinhthanh.marketplace.testsupport.CartSupport.changeVariant;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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

/** Switching a Cart item to another Variant of its Product (ticket 03, stories 17-20). */
@IntegrationTest
@AutoConfigureMockMvc
class CartVariantChangeIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartVariantChangeIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Listed product(int variants) throws Exception {
        Tokens seller = com.trinhthanh.marketplace.testsupport.SellerSupport.registerSellerWithShop(
                mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), variants);
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    /** The Cart's item count and the first item's ID, variant and quantity, so "unchanged" is one comparison. */
    private String snapshot(Tokens buyer) throws Exception {
        String cart = cartJson(mvc, buyer);
        return JsonPath.read(cart, "$.shops[*].items[*].itemId").toString()
                + JsonPath.read(cart, "$.shops[*].items[*].variantId")
                + JsonPath.read(cart, "$.shops[*].items[*].quantity");
    }

    @Test
    @DisplayName("Story 17: a switch keeps the item's ID, selection and added time, and sets quantity 1")
    void switchKeepsItemAndSetsQuantityOne() throws Exception {
        Listed listed = product(2);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variants().get(0), 3);
        UUID itemId = firstItem(mvc, buyer);
        CartSupport.cartJson(mvc, buyer);
        mvc.perform(CartSupport.select(buyer, itemId, false));
        String addedAt = JsonPath.read(cartJson(mvc, buyer), "$.shops[0].items[0].addedAt");
        mvc.perform(changeVariant(buyer, itemId, listed.variants().get(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].itemId").value(itemId.toString()))
                .andExpect(jsonPath("$.shops[0].items[0].variantId")
                        .value(listed.variants().get(1).toString()))
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].selected").value(false))
                .andExpect(jsonPath("$.shops[0].items[0].addedAt").value(addedAt));
    }

    @Test
    @DisplayName("Story 18: switching to a Variant already in the Cart keeps that item and drops the switched one")
    void switchToVariantInCartKeepsThatItem() throws Exception {
        Listed listed = product(2);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variants().get(1), 3);
        UUID target = firstItem(mvc, buyer);
        addOk(mvc, buyer, listed.variants().get(0), 1);
        UUID source = firstItem(mvc, buyer);
        assertThat(source).isNotEqualTo(target);
        mvc.perform(changeVariant(buyer, source, listed.variants().get(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].itemId").value(target.toString()))
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(3));
    }

    @Test
    @DisplayName("Story 19: switching to the Variant the item is on changes nothing")
    void sameVariantChangesNothing() throws Exception {
        Listed listed = product(1);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 2);
        String before = snapshot(buyer);
        mvc.perform(changeVariant(buyer, firstItem(mvc, buyer), listed.variant()))
                .andExpect(status().isOk());
        assertThat(snapshot(buyer)).isEqualTo(before);
    }

    private void refused(Tokens buyer, UUID itemId, UUID target, String code) throws Exception {
        String before = snapshot(buyer);
        mvc.perform(changeVariant(buyer, itemId, target))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value(code));
        assertThat(snapshot(buyer)).isEqualTo(before);
    }

    @Test
    @DisplayName("Story 20: another Product's Variant is refused")
    void otherProductsVariantIsRefused() throws Exception {
        Listed listed = product(1);
        Listed other = product(1);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        refused(buyer, firstItem(mvc, buyer), other.variant(), "CART_VARIANT_OF_OTHER_PRODUCT");
    }

    @Test
    @DisplayName("Story 20: an unknown Variant is refused like another Product's")
    void unknownVariantIsRefused() throws Exception {
        Listed listed = product(1);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        refused(buyer, firstItem(mvc, buyer), UUID.randomUUID(), "CART_VARIANT_OF_OTHER_PRODUCT");
    }

    @Test
    @DisplayName("Story 20: a target with nothing available is refused")
    void outOfStockTargetIsRefused() throws Exception {
        Listed listed = product(2);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variants().get(0), 1);
        CartSupport.setOnHand(mvc, listed, 1, 0);
        refused(buyer, firstItem(mvc, buyer), listed.variants().get(1), "CART_VARIANT_OUT_OF_STOCK");
    }

    @Test
    @DisplayName("Story 20: a target of a deactivated Shop is refused")
    void inactiveShopIsRefused() throws Exception {
        Listed listed = product(2);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variants().get(0), 1);
        CartSupport.deactivateShop(mvc, listed.seller());
        refused(buyer, firstItem(mvc, buyer), listed.variants().get(1), "CART_VARIANT_UNAVAILABLE");
    }

    @Test
    @DisplayName("NFR 2: another User's item answers 404 CART_ITEM_NOT_FOUND")
    void otherUsersItemIs404() throws Exception {
        Listed listed = product(2);
        Tokens owner = buyer();
        addOk(mvc, owner, listed.variants().get(0), 1);
        mvc.perform(changeVariant(
                        buyer(), firstItem(mvc, owner), listed.variants().get(1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CART_ITEM_NOT_FOUND"));
    }
}
