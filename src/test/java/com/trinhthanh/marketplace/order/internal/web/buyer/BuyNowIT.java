package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNow;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.checkoutWith;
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
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport.Shopper;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Buy-now checkout (buy-now ticket 01, stories 1-6; NFR 1, 3, 6). A Variant costs 100000 VND, shipping 30000. */
@IntegrationTest
@AutoConfigureMockMvc
class BuyNowIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    BuyNowIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private int count(String table) {
        return IdentityDb.count(jdbc, "select count(*) from " + table);
    }

    private void assertNothingPlaced() {
        assertThat(count("checkouts")).isZero();
        assertThat(count("orders")).isZero();
        assertThat(count("reservations")).isZero();
        assertThat(count("payments")).isZero();
        assertThat(count("voucher_redemptions")).isZero();
    }

    @Test
    @DisplayName("Story 1: one Order of the Variant and quantity is placed, and the Buyer's Orders show it")
    void placesOneOrderOfTheVariant() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        String body = mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders.length()").value(1))
                .andExpect(jsonPath("$.orders[0].merchandiseTotal.amount").value("200000"))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("230000"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID order = UUID.fromString(JsonPath.read(body, "$.orders[0].id"));
        mvc.perform(OrderSupport.orderDetail(buyer, order))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.items[0].variantId").value(listed.variant().toString()))
                .andExpect(jsonPath("$.items[0].quantity").value(2));
        assertThat(count("reservations")).isEqualTo(1);
    }

    @Test
    @DisplayName("Story 2: the Cart keeps the same Variant selected and its Shop voucher after a buy now")
    void cartIsUntouched() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, listed, 1);
        Instant now = clock.instant();
        UUID voucher = VoucherSupport.idOf(
                mvc,
                VoucherSupport.shopCreate(
                        listed.seller(),
                        VoucherSupport.shopBody(
                                VoucherSupport.newCode(),
                                now.minus(Duration.ofDays(1)),
                                now.plus(Duration.ofDays(1)))));
        RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);

        mvc.perform(buyNow(shopper.buyer(), shopper.address(), listed.variant(), 2))
                .andExpect(status().isCreated());

        mvc.perform(getCart(shopper.buyer()))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].quantity").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].selected").value(true))
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(voucher.toString()));
        assertThat(count("voucher_redemptions")).isZero();
    }

    private void refusedUnavailable(Tokens buyer, UUID variant, int quantity, String reason) throws Exception {
        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), variant, quantity))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].variantId").value(variant.toString()))
                .andExpect(jsonPath("$.items[0].reason").value(reason));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("Story 3: an unknown Variant is 422 PRODUCT_UNAVAILABLE with nothing placed")
    void unknownVariantIsRefused() throws Exception {
        refusedUnavailable(OrderSupport.verifiedBuyer(mvc, db), UUID.randomUUID(), 1, "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 3: a hidden Product is 422 PRODUCT_UNAVAILABLE")
    void hiddenProductIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, listed, "hide");
        refusedUnavailable(OrderSupport.verifiedBuyer(mvc, db), listed.variant(), 1, "PRODUCT_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 3: a deactivated Shop is 422 SHOP_UNAVAILABLE")
    void deactivatedShopIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.deactivateShop(mvc, listed.seller());
        refusedUnavailable(OrderSupport.verifiedBuyer(mvc, db), listed.variant(), 1, "SHOP_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 3: a Variant with no Stock is 422 OUT_OF_STOCK")
    void outOfStockIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 0);
        refusedUnavailable(OrderSupport.verifiedBuyer(mvc, db), listed.variant(), 1, "OUT_OF_STOCK");
    }

    @Test
    @DisplayName("Story 3, NFR 3: a quantity above the Stock is 422 EXCEEDS_STOCK, never capped")
    void quantityAboveStockIsRefused() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        refusedUnavailable(OrderSupport.verifiedBuyer(mvc, db), listed.variant(), 4, "EXCEEDS_STOCK");
    }

    @Test
    @DisplayName("Story 4: the Shop's owner buying its own Variant is 422 ORDER_OWN_PRODUCT")
    void ownShopIs422() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);

        mvc.perform(buyNow(listed.seller(), OrderSupport.address(mvc, listed.seller()), listed.variant(), 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_OWN_PRODUCT"));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("Spec refusal order: email, own Shop, visibility, voucher scope, then Stock")
    void refusalOrder() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID stranger = UUID.randomUUID();
        Tokens unverified = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        UUID unverifiedAddress = OrderSupport.address(mvc, unverified);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);

        // an unverified email is refused before anything else, an unknown Variant included
        mvc.perform(buyNow(unverified, unverifiedAddress, stranger, 1, stranger, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_NOT_VERIFIED"));
        // own Shop before voucher scope
        mvc.perform(buyNow(
                        listed.seller(),
                        OrderSupport.address(mvc, listed.seller()),
                        listed.variant(),
                        1,
                        stranger,
                        null))
                .andExpect(jsonPath("$.code").value("ORDER_OWN_PRODUCT"));
        // visibility before voucher scope: an unknown Variant with a Shop voucher is 422, not 404
        mvc.perform(buyNow(buyer, address, stranger, 1, stranger, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"));
        // voucher scope before Stock
        CartSupport.setOnHand(mvc, listed, 0, 0);
        mvc.perform(buyNow(buyer, address, listed.variant(), 1, stranger, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("Story 6, NFR 1: an unverified email is 403 IDENTITY_EMAIL_NOT_VERIFIED")
    void unverifiedEmailIs403() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_NOT_VERIFIED"));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("Story 6: another User's Address is 422 ORDER_ADDRESS_NOT_FOUND")
    void otherUsersAddressIs422() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID others = OrderSupport.address(mvc, OrderSupport.verifiedBuyer(mvc, db));

        mvc.perform(buyNow(buyer, others, listed.variant(), 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ADDRESS_NOT_FOUND"));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("NFR 3: a quantity below 1, or no Variant, is 400 VALIDATION_FAILED")
    void quantityBelowOneIs400() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);

        mvc.perform(buyNow(buyer, address, listed.variant(), 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(checkoutWith(buyer, """
                        {"addressId":"%s","paymentMethod":"COD","buyNow":{"quantity":1}}""".formatted(address)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        assertNothingPlaced();
    }

    @Test
    @DisplayName("NFR 6: a refused buy now leaves the Stock, the Cart and every table as it was")
    void refusalLeavesNothing() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        String cartBefore = CartSupport.cartJson(mvc, buyer);

        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 4))
                .andExpect(status().isUnprocessableContent());

        assertNothingPlaced();
        assertThat(CartSupport.cartJson(mvc, buyer)).isEqualTo(cartBefore);
    }
}
