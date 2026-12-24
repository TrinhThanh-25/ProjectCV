package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.applyPlatform;
import static com.trinhthanh.marketplace.testsupport.CartSupport.applyShop;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.CartSupport.removePlatform;
import static com.trinhthanh.marketplace.testsupport.CartSupport.removeShop;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.idOf;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopCreate;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.withFixed;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.withMinSpend;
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
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Vouchers in the Cart (vouchers ticket 05, stories 22-29; NFR 10). Every item costs 100000 VND. */
@IntegrationTest
@AutoConfigureMockMvc
class CartVoucherIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    CartVoucherIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private String shopOf(Tokens buyer, int index) throws Exception {
        return JsonPath.read(cartJson(mvc, buyer), "$.shops[" + index + "].shopId");
    }

    /** A Shop voucher: 10 percent (at most 50000) off, with this minimum spend. */
    private UUID shopVoucher(Tokens seller, String minSpend) throws Exception {
        Instant now = clock.instant();
        return idOf(
                mvc, shopCreate(seller, withMinSpend(shopBody(newCode(), now.minus(DAY), now.plus(DAY)), minSpend)));
    }

    /** A global Platform voucher: 10 percent (at most 50000) off, with this minimum spend. */
    private UUID global(Tokens admin, String minSpend) throws Exception {
        Instant now = clock.instant();
        return idOf(
                mvc,
                VoucherSupport.create(
                        admin, withMinSpend(body("GLOBAL", newCode(), now.minus(DAY), now.plus(DAY)), minSpend)));
    }

    @Test
    @DisplayName("Story 22: a global voucher from the wallet applies, and the Cart shows it with its savings")
    void appliesPlatformVoucherFromWallet() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        UUID voucher = global(admin(), "100000");

        mvc.perform(applyPlatform(buyer, voucher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformVoucher.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.platformVoucher.applicable").value(true))
                .andExpect(jsonPath("$.platformVoucher.reason").value((Object) null))
                .andExpect(jsonPath("$.platformVoucher.savings.amount").value("20000"));
    }

    @Test
    @DisplayName("Story 22: a code-only voucher the Buyer has not claimed is 422 PROMOTION_VOUCHER_NOT_IN_WALLET")
    void platformVoucherNotInWalletIs422() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        Instant now = clock.instant();
        UUID codeOnly =
                idOf(mvc, VoucherSupport.create(admin(), body("CODE_ONLY", newCode(), now.minus(DAY), now.plus(DAY))));

        mvc.perform(applyPlatform(buyer, codeOnly))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_IN_WALLET"));
        mvc.perform(getCart(buyer)).andExpect(jsonPath("$.platformVoucher").value((Object) null));
    }

    @Test
    @DisplayName("Story 23: a Shop's voucher applies to that Shop's group")
    void appliesShopVoucher() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        UUID voucher = shopVoucher(shop.seller(), "100000");

        mvc.perform(applyShop(buyer, shopOf(buyer, 0), voucher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.shops[0].voucher.applicable").value(true))
                .andExpect(jsonPath("$.shops[0].voucher.savings.amount").value("20000"));
    }

    @Test
    @DisplayName("Story 23: another Shop's voucher and an unknown one answer the same 404")
    void otherShopsVoucherIs404() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Listed other = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        UUID foreign = shopVoucher(other.seller(), "100000");

        String known = mvc.perform(applyShop(buyer, shopOf(buyer, 0), foreign))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(applyShop(buyer, shopOf(buyer, 0), UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(JsonPath.<String>read(known, "$.code")).isEqualTo(JsonPath.<String>read(unknown, "$.code"));
        assertThat(JsonPath.<String>read(known, "$.detail")).isEqualTo(JsonPath.<String>read(unknown, "$.detail"));
    }

    @Test
    @DisplayName("Story 23: a Shop with no item in the Cart is 422 CART_SHOP_NOT_IN_CART")
    void shopNotInCartIs422() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Listed notInCart = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 1);
        UUID voucher = shopVoucher(notInCart.seller(), "0");

        mvc.perform(applyShop(buyer, UUID.randomUUID(), voucher))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CART_SHOP_NOT_IN_CART"));
    }

    @Test
    @DisplayName("Story 24: a second apply replaces the first, and the same apply twice gives the same Cart")
    void secondApplyReplaces() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        Tokens seller = shop.seller();
        UUID first = shopVoucher(seller, "100000");
        UUID second = idOf(
                mvc,
                shopCreate(
                        seller,
                        withFixed(
                                shopBody(
                                        newCode(),
                                        clock.instant().minus(DAY),
                                        clock.instant().plus(DAY)),
                                5000)));
        String shopId = shopOf(buyer, 0);

        mvc.perform(applyShop(buyer, shopId, first)).andExpect(status().isOk());
        mvc.perform(applyShop(buyer, shopId, second))
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(second.toString()))
                .andExpect(jsonPath("$.shops[0].voucher.savings.amount").value("5000"));
        String once = cartJson(mvc, buyer);
        mvc.perform(applyShop(buyer, shopId, second)).andExpect(status().isOk());

        assertThat(cartJson(mvc, buyer)).isEqualTo(once);
    }

    @Test
    @DisplayName("Story 24: applying the same Platform voucher twice gives the same Cart")
    void repeatApplyIsSame() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        UUID voucher = global(admin(), "0");

        String first = mvc.perform(applyPlatform(buyer, voucher))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String again = mvc.perform(applyPlatform(buyer, voucher))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(again).isEqualTo(first);
    }

    @Test
    @DisplayName("Story 25: removing either voucher answers 200 with the Cart, and so does repeating it")
    void removeIsRepeatable() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        String shopId = shopOf(buyer, 0);
        mvc.perform(applyShop(buyer, shopId, shopVoucher(shop.seller(), "100000")));
        mvc.perform(applyPlatform(buyer, global(admin(), "0")));

        for (int i = 0; i < 2; i++) {
            mvc.perform(removeShop(buyer, shopId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.shops[0].voucher").value((Object) null));
            mvc.perform(removePlatform(buyer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.platformVoucher").value((Object) null))
                    .andExpect(jsonPath("$.platformDiscount.amount").value("0"));
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"PROMOTION_MIN_SPEND_NOT_MET", "PROMOTION_VOUCHER_NOT_ACTIVE"})
    @DisplayName("Story 26: an ineligible voucher is refused with its reason and the Cart is unchanged")
    void ineligibleApplyIs422(String expected) throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 1);
        Instant now = clock.instant();
        UUID voucher = expected.equals("PROMOTION_MIN_SPEND_NOT_MET")
                ? shopVoucher(shop.seller(), "200000")
                : idOf(
                        mvc,
                        shopCreate(shop.seller(), shopBody(newCode(), now.plus(DAY), now.plus(Duration.ofDays(2)))));
        String before = cartJson(mvc, buyer);

        mvc.perform(applyShop(buyer, shopOf(buyer, 0), voucher))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value(expected));

        assertThat(cartJson(mvc, buyer)).isEqualTo(before);
    }

    @Test
    @DisplayName(
            "Story 27: the Cart lists the Shop's active vouchers and the wallet with savings or a reason, on selected items")
    void listsCandidatesWithSavings() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        UUID fits = shopVoucher(shop.seller(), "100000");
        UUID tooBig = shopVoucher(shop.seller(), "500000");
        Instant now = clock.instant();
        UUID later =
                idOf(mvc, shopCreate(shop.seller(), shopBody(newCode(), now.plus(DAY), now.plus(Duration.ofDays(2)))));
        UUID platform = global(admin(), "300000");

        String cart = cartJson(mvc, buyer);

        assertThat(JsonPath.<List<String>>read(
                        cart, "$.shops[0].vouchers[?(@.voucherId=='" + fits + "')].savings.amount"))
                .containsExactly("20000");
        assertThat(JsonPath.<List<String>>read(cart, "$.shops[0].vouchers[?(@.voucherId=='" + tooBig + "')].reason"))
                .containsExactly("PROMOTION_MIN_SPEND_NOT_MET");
        assertThat(JsonPath.<List<String>>read(cart, "$.shops[0].vouchers[?(@.voucherId=='" + later + "')]"))
                .isEmpty();
        assertThat(JsonPath.<List<String>>read(cart, "$.wallet[?(@.voucherId=='" + platform + "')].reason"))
                .containsExactly("PROMOTION_MIN_SPEND_NOT_MET");

        mvc.perform(CartSupport.selectAll(buyer, false));
        String none = cartJson(mvc, buyer);
        assertThat(JsonPath.<List<String>>read(none, "$.shops[0].vouchers[?(@.voucherId=='" + fits + "')].reason"))
                .containsExactly("NO_SELECTED_ITEMS");
    }

    @Test
    @DisplayName("Story 28: an applied voucher that fell below its minimum spend stays, flagged, with savings 0")
    void appliedVoucherFlaggedWhenBelowMinSpend() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 3);
        UUID voucher = shopVoucher(shop.seller(), "200000");
        mvc.perform(applyShop(buyer, shopOf(buyer, 0), voucher)).andExpect(status().isOk());
        UUID item = CartSupport.firstItem(mvc, buyer);

        mvc.perform(CartSupport.setQuantity(buyer, item, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.shops[0].voucher.applicable").value(false))
                .andExpect(jsonPath("$.shops[0].voucher.reason").value("PROMOTION_MIN_SPEND_NOT_MET"))
                .andExpect(jsonPath("$.shops[0].voucher.savings.amount").value("0"))
                .andExpect(jsonPath("$.shopDiscountTotal.amount").value("0"));
    }

    @Test
    @DisplayName("Story 28: deselecting all of a Shop's items flags its voucher NO_SELECTED_ITEMS")
    void deselectedShopFlaggedNoSelectedItems() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 2);
        mvc.perform(applyShop(buyer, shopOf(buyer, 0), shopVoucher(shop.seller(), "100000")))
                .andExpect(status().isOk());

        mvc.perform(CartSupport.selectAll(buyer, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops[0].voucher.applicable").value(false))
                .andExpect(jsonPath("$.shops[0].voucher.reason").value("NO_SELECTED_ITEMS"));
    }

    @Test
    @DisplayName("Story 29: totals are merchandise, both discounts and the subtotal after them")
    void totalsAfterDiscount() throws Exception {
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, first.variant(), 2);
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, second.variant(), 2);
        // The newest Shop is first. Its voucher takes 20000 off 200000, and the Platform voucher is 10% of 380000.
        mvc.perform(applyShop(buyer, shopOf(buyer, 0), shopVoucher(second.seller(), "100000")))
                .andExpect(status().isOk());
        mvc.perform(applyPlatform(buyer, global(admin(), "0"))).andExpect(status().isOk());

        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("400000"))
                .andExpect(jsonPath("$.shopDiscountTotal.amount").value("20000"))
                .andExpect(jsonPath("$.platformDiscount.amount").value("38000"))
                .andExpect(jsonPath("$.subtotal.amount").value("342000"));
    }

    @Test
    @DisplayName("NFR 10: the Cart takes the same number of queries for one Shop as for four, with vouchers applied")
    void fixedQueryCountAcrossShops() throws Exception {
        Tokens buyer = buyer();
        Tokens admin = admin();
        global(admin, "0");
        Listed one = CartSupport.listed(mvc, db, images);
        addOk(mvc, buyer, one.variant(), 1);
        mvc.perform(applyShop(buyer, shopOf(buyer, 0), shopVoucher(one.seller(), "0")));
        mvc.perform(applyPlatform(buyer, global(admin, "0")));
        int few = QueryCounter.count(() -> mvc.perform(getCart(buyer)).andExpect(status().isOk()));
        for (int i = 0; i < 3; i++) {
            Listed more = CartSupport.listed(mvc, db, images);
            shopVoucher(more.seller(), "0");
            addOk(mvc, buyer, more.variant(), 1);
            clock.advance(Duration.ofSeconds(1));
        }

        int many = QueryCounter.count(() -> mvc.perform(getCart(buyer)).andExpect(status().isOk()));

        assertThat(many).isEqualTo(few);
    }

    @Test
    @DisplayName(
            "Story 26: a voucher whose last use is taken is 422 PROMOTION_USAGE_EXHAUSTED, and the Cart is unchanged")
    void exhaustedApplyIs422() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Instant now = clock.instant();
        UUID voucher = idOf(
                mvc,
                shopCreate(
                        shop.seller(),
                        shopBody(newCode(), now.minus(DAY), now.plus(DAY))
                                .replace("\"usageLimit\":100", "\"usageLimit\":1")));
        RedemptionSupport.useShopVoucher(mvc, db, shop, voucher);
        Tokens buyer = buyer();
        addOk(mvc, buyer, shop.variant(), 1);

        mvc.perform(applyShop(buyer, shopOf(buyer, 0), voucher))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_USAGE_EXHAUSTED"));
        mvc.perform(getCart(buyer)).andExpect(jsonPath("$.shops[0].voucher").value((Object) null));
    }

    @Test
    @DisplayName("Story 26: a voucher the Buyer has already redeemed is 422 PROMOTION_ALREADY_REDEEMED, Cart unchanged")
    void alreadyRedeemedApplyIs422() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller(), "0");
        RedemptionSupport.Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 1);
        RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);
        OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());
        addOk(mvc, shopper.buyer(), shop.variant(), 1);

        mvc.perform(applyShop(shopper.buyer(), shopOf(shopper.buyer(), 0), voucher))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_ALREADY_REDEEMED"));
        mvc.perform(getCart(shopper.buyer()))
                .andExpect(jsonPath("$.shops[0].voucher").value((Object) null));
    }
}
