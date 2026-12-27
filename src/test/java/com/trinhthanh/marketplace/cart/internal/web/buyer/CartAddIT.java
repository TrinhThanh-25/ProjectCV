package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.add;
import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Adding to the Cart (ticket 01, stories 1, 6, 7, 8; NFR 3, 5, 6). */
@IntegrationTest
@AutoConfigureMockMvc
class CartAddIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartAddIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 1: adding a Variant puts one selected item with that quantity in the Cart")
    void addsSelectedItem() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        mvc.perform(add(buyer, listed.variant(), 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].variantId")
                        .value(listed.variant().toString()))
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(2))
                .andExpect(jsonPath("$.shops[0].items[0].selected").value(true));
    }

    @Test
    @DisplayName("Story 6: adding a Variant already in the Cart adds to its quantity")
    void addingAgainIncrements() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        mvc.perform(add(buyer, listed.variant(), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(2));
    }

    private void expectUnavailable(Tokens buyer, UUID variantId) throws Exception {
        mvc.perform(add(buyer, variantId, 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_VARIANT_UNAVAILABLE"));
    }

    @Test
    @DisplayName("Story 7: a hidden Product's Variant is unavailable")
    void hiddenProductIsUnavailable() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, listed, "hide");
        expectUnavailable(buyer(), listed.variant());
    }

    @Test
    @DisplayName("Story 7: an archived Product's Variant is unavailable")
    void archivedProductIsUnavailable() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, listed, "archive");
        expectUnavailable(buyer(), listed.variant());
    }

    @Test
    @DisplayName("Story 7: a Variant of a deactivated Shop is unavailable")
    void inactiveShopIsUnavailable() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.deactivateShop(mvc, listed.seller());
        expectUnavailable(buyer(), listed.variant());
    }

    @Test
    @DisplayName("Story 7: an unknown Variant is unavailable")
    void unknownVariantIsUnavailable() throws Exception {
        expectUnavailable(buyer(), UUID.randomUUID());
    }

    @Test
    @DisplayName("NFR 3: an unknown Variant and a hidden Product's answer with the same body")
    void unknownAndHiddenAnswerAlike() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, listed, "hide");
        Tokens buyer = buyer();
        String hidden = mvc.perform(add(buyer, listed.variant(), 1))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(add(buyer, UUID.randomUUID(), 1))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<Object>read(hidden, "$.code")).isEqualTo(JsonPath.read(unknown, "$.code"));
        assertThat(JsonPath.<Object>read(hidden, "$.detail")).isEqualTo(JsonPath.read(unknown, "$.detail"));
        assertThat(JsonPath.<Object>read(hidden, "$.status")).isEqualTo(JsonPath.read(unknown, "$.status"));
    }

    @Test
    @DisplayName("Story 8: a Variant with nothing available is refused")
    void outOfStockIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 0);
        mvc.perform(add(buyer(), listed.variant(), 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_VARIANT_OUT_OF_STOCK"));
    }

    @Test
    @DisplayName("Story 8: a quantity past what is available is refused and the item keeps its quantity")
    void exceedingAvailableIsRefusedAndLeavesItem() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 2); // 3 on hand
        mvc.perform(add(buyer, listed.variant(), 2))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_QUANTITY_EXCEEDS_STOCK"));
        assertThat(JsonPath.<Integer>read(cartJson(mvc, buyer), "$.shops[0].items[0].quantity"))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("NFR 5: the 101st item is refused with 422 CART_FULL")
    void hundredAndFirstItemIsRefused() throws Exception {
        List<UUID> variants = hundredAndOneVariants();
        Tokens buyer = buyer();
        for (int i = 0; i < 100; i++) {
            addOk(mvc, buyer, variants.get(i), 1);
        }
        mvc.perform(add(buyer, variants.get(100), 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_FULL"));
    }

    @Test
    @DisplayName("NFR 5: adding more of an item already in a full Cart works")
    void addingMoreOfExistingItemAtCapWorks() throws Exception {
        List<UUID> variants = hundredAndOneVariants();
        Tokens buyer = buyer();
        for (int i = 0; i < 100; i++) {
            addOk(mvc, buyer, variants.get(i), 1);
        }
        mvc.perform(add(buyer, variants.get(0), 1)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("NFR 6: a quantity below 1 is 400 VALIDATION_FAILED")
    void quantityBelowOneIs400() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        for (int quantity : new int[] {0, -1}) {
            mvc.perform(add(buyer, listed.variant(), quantity))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    /** One Seller's 101 Variants over six ACTIVE Products. */
    private List<UUID> hundredAndOneVariants() throws Exception {
        Tokens seller = com.trinhthanh.marketplace.testsupport.SellerSupport.registerSellerWithShop(
                mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        List<UUID> variants = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            variants.addAll(CartSupport.withVariants(mvc, seller, image, 20).variants());
        }
        variants.addAll(CartSupport.withVariants(mvc, seller, image, 2).variants());
        return variants;
    }

    @Test
    @DisplayName("Story 21: a Seller adding their own Shop's Product is refused")
    void ownShopsProductIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        mvc.perform(add(listed.seller(), listed.variant(), 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_OWN_PRODUCT"));
    }
}
