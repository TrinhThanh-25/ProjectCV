package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.CartSupport.select;
import static com.trinhthanh.marketplace.testsupport.CartSupport.setQuantity;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.checkout;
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
import com.trinhthanh.marketplace.testsupport.RedemptionSupport.Shopper;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checkout redeems the Cart's vouchers (vouchers ticket 06, stories 30-36; NFR 6, 8, 10). An item costs 100000 VND and
 * shipping 30000 VND per Order.
 */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutVoucherIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    CheckoutVoucherIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    /** A Shop voucher: 10 percent (at most 50000) off, minimum spend 100000, with this body change. */
    private UUID shopVoucher(Tokens seller) throws Exception {
        Instant now = clock.instant();
        return idOf(mvc, shopCreate(seller, shopBody(newCode(), now.minus(DAY), now.plus(DAY))));
    }

    private UUID shopVoucher(Tokens seller, String body) throws Exception {
        return idOf(mvc, shopCreate(seller, body));
    }

    private String shopBodyNow() {
        Instant now = clock.instant();
        return shopBody(newCode(), now.minus(DAY), now.plus(DAY));
    }

    private String platformBodyNow() {
        Instant now = clock.instant();
        return body("GLOBAL", newCode(), now.minus(DAY), now.plus(DAY));
    }

    private UUID platformVoucher(String body) throws Exception {
        return idOf(mvc, VoucherSupport.create(admin(), body));
    }

    private int usedCount(UUID voucher) {
        return IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher.toString());
    }

    private int count(String table) {
        return IdentityDb.count(jdbc, "select count(*) from " + table);
    }

    @Test
    @DisplayName("Story 30: the Orders carry the shop discount, the Platform share and the voucher codes")
    void ordersCarryDiscounts() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        String shopBody = shopBodyNow();
        UUID shopVoucher = shopVoucher(shop.seller(), shopBody);
        String platformBody = platformBodyNow();
        UUID platformVoucher = platformVoucher(platformBody);
        RedemptionSupport.applyShopVoucher(mvc, shopper, shopVoucher);
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, platformVoucher);

        String checkout = OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());

        // 200000 less 10% (20000), then 10% of the remaining 180000 (18000)
        assertThat(JsonPath.<String>read(checkout, "$.orders[0].shopDiscount.amount"))
                .isEqualTo("20000");
        assertThat(JsonPath.<String>read(checkout, "$.orders[0].platformDiscount.amount"))
                .isEqualTo("18000");
        assertThat(JsonPath.<String>read(checkout, "$.orders[0].shopVoucherCode"))
                .isEqualTo(JsonPath.<String>read(shopBody, "$.code"));
        assertThat(JsonPath.<String>read(checkout, "$.platformVoucherCode"))
                .isEqualTo(JsonPath.<String>read(platformBody, "$.code"));
        assertThat(JsonPath.<String>read(checkout, "$.platformDiscountTotal.amount"))
                .isEqualTo("18000");
        assertThat(usedCount(shopVoucher)).isEqualTo(1);
        assertThat(usedCount(platformVoucher)).isEqualTo(1);
        assertThat(count("voucher_redemptions")).isEqualTo(2);
    }

    @Test
    @DisplayName("Story 31, NFR 6: payable is merchandise less discounts plus shipping, and the shares add up")
    void payableIsNetOfDiscountsPlusShipping() throws Exception {
        Listed a = CartSupport.listed(mvc, db, images);
        Listed b = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, a.variant(), 2);
        addOk(mvc, buyer, b.variant(), 1);
        Shopper shopper = new Shopper(buyer, OrderSupport.address(mvc, buyer));
        // 10001 does not divide in proportion to 200000 : 100000, so the remainder is handed out
        UUID platformVoucher = platformVoucher(withFixed(platformBodyNow(), 10001));
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, platformVoucher);

        String checkout = OrderSupport.checkoutOk(mvc, buyer, shopper.address());

        List<String> shares = JsonPath.read(checkout, "$.orders[*].platformDiscount.amount");
        assertThat(shares.stream().mapToLong(Long::parseLong).sum()).isEqualTo(10001);
        long payables = 0;
        for (int i = 0; i < 2; i++) {
            String path = "$.orders[" + i + "]";
            long merchandise = Long.parseLong(JsonPath.read(checkout, path + ".merchandiseTotal.amount"));
            long share = Long.parseLong(JsonPath.read(checkout, path + ".platformDiscount.amount"));
            long payable = Long.parseLong(JsonPath.read(checkout, path + ".payableTotal.amount"));
            assertThat(payable).isEqualTo(merchandise - share + 30000);
            assertThat(share).isLessThanOrEqualTo(merchandise);
            payables += payable;
        }
        assertThat(Long.parseLong(JsonPath.read(checkout, "$.payment.amount.amount")))
                .isEqualTo(payables);
        assertThat(JsonPath.<String>read(checkout, "$.platformDiscountTotal.amount"))
                .isEqualTo("10001");
    }

    @Test
    @DisplayName("Story 32, NFR 8: an applied voucher that no longer qualifies is 422 and leaves nothing behind")
    void ineligibleVoucherRefusesAndLeavesNothing() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        UUID voucher = shopVoucher(shop.seller(), withMinSpend(shopBodyNow(), "150000"));
        RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);
        // the Buyer drops to one item: 100000 is below the 150000 minimum, and the voucher stays applied
        mvc.perform(setQuantity(shopper.buyer(), CartSupport.firstItem(mvc, shopper.buyer()), 1))
                .andExpect(status().isOk());

        mvc.perform(checkout(shopper.buyer(), shopper.address()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_VOUCHER_INELIGIBLE"))
                .andExpect(jsonPath("$.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.reason").value("PROMOTION_MIN_SPEND_NOT_MET"));

        assertThat(count("checkouts")).isZero();
        assertThat(count("orders")).isZero();
        assertThat(count("payments")).isZero();
        assertThat(count("voucher_redemptions")).isZero();
        assertThat(usedCount(voucher)).isZero();
        mvc.perform(getCart(shopper.buyer()))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(voucher.toString()));
    }

    @Test
    @DisplayName("Story 33: a voucher whose last use another Buyer took first is 422, and the Cart is unchanged")
    void lastUseTakenIs422() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller(), shopBodyNow().replace("\"usageLimit\":100", "\"usageLimit\":1"));
        Shopper first = RedemptionSupport.shopper(mvc, db, shop, 1);
        Shopper second = RedemptionSupport.shopper(mvc, db, shop, 1);
        RedemptionSupport.applyShopVoucher(mvc, first, voucher);
        RedemptionSupport.applyShopVoucher(mvc, second, voucher);
        OrderSupport.checkoutOk(mvc, first.buyer(), first.address());

        mvc.perform(checkout(second.buyer(), second.address()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_VOUCHER_INELIGIBLE"))
                .andExpect(jsonPath("$.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.reason").value("PROMOTION_USAGE_EXHAUSTED"));

        assertThat(usedCount(voucher)).isEqualTo(1);
        assertThat(count("orders")).isEqualTo(1);
        mvc.perform(getCart(second.buyer()))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1));
    }

    @Test
    @DisplayName("Story 34: the used vouchers leave the Cart")
    void usedVouchersLeaveCart() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        RedemptionSupport.applyShopVoucher(mvc, shopper, shopVoucher(shop.seller()));
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, platformVoucher(platformBodyNow()));
        OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());

        mvc.perform(getCart(shopper.buyer()))
                .andExpect(jsonPath("$.shops.length()").value(0))
                .andExpect(jsonPath("$.platformVoucher").value((Object) null));
        assertThat(count("cart_shop_vouchers")).isZero();
        assertThat(IdentityDb.count(jdbc, "select count(*) from carts where platform_voucher_id is not null"))
                .isZero();
    }

    @Test
    @DisplayName("Story 35: a Shop the Buyer did not check out keeps its voucher and its use")
    void deselectedShopKeepsVoucher() throws Exception {
        Listed a = CartSupport.listed(mvc, db, images);
        Listed b = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, a.variant(), 2);
        addOk(mvc, buyer, b.variant(), 2);
        UUID voucherA = shopVoucher(a.seller());
        UUID voucherB = shopVoucher(b.seller());
        mvc.perform(CartSupport.applyShop(buyer, shopIdOf(buyer, a), voucherA)).andExpect(status().isOk());
        mvc.perform(CartSupport.applyShop(buyer, shopIdOf(buyer, b), voucherB)).andExpect(status().isOk());
        mvc.perform(select(buyer, itemIdOf(buyer, b), false)).andExpect(status().isOk());

        OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));

        assertThat(usedCount(voucherA)).isEqualTo(1);
        assertThat(usedCount(voucherB)).isZero();
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.shops.length()").value(1))
                .andExpect(jsonPath("$.shops[0].voucher.voucherId").value(voucherB.toString()));
    }

    @Test
    @DisplayName("Story 36: Buyer and Seller see the discounts and codes on the Order's detail")
    void orderDetailShowsDiscounts() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        String shopBody = shopBodyNow();
        String platformBody = platformBodyNow();
        RedemptionSupport.applyShopVoucher(mvc, shopper, shopVoucher(shop.seller(), shopBody));
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, platformVoucher(platformBody));
        UUID order = UUID.fromString(
                JsonPath.read(OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address()), "$.orders[0].id"));

        for (var request : List.of(
                OrderSupport.orderDetail(shopper.buyer(), order),
                OrderSupport.sellerOrderDetail(shop.seller(), order))) {
            String detail = mvc.perform(request)
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(JsonPath.<String>read(detail, "$.shopDiscount.amount")).isEqualTo("20000");
            assertThat(JsonPath.<String>read(detail, "$.platformDiscount.amount"))
                    .isEqualTo("18000");
            assertThat(JsonPath.<String>read(detail, "$.shopVoucherCode"))
                    .isEqualTo(JsonPath.<String>read(shopBody, "$.code"));
            assertThat(JsonPath.<String>read(detail, "$.platformVoucherCode"))
                    .isEqualTo(JsonPath.<String>read(platformBody, "$.code"));
            assertThat(JsonPath.<String>read(detail, "$.payableTotal.amount")).isEqualTo("192000");
        }
    }

    @Test
    @DisplayName("Story 36: the Order lists show the payable after the discounts")
    void orderListsShowPayableAfterDiscount() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        RedemptionSupport.applyShopVoucher(mvc, shopper, shopVoucher(shop.seller()));
        OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());

        String buyerList = mvc.perform(OrderSupport.listOrders(shopper.buyer(), ""))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sellerList = mvc.perform(OrderSupport.sellerOrders(shop.seller(), ""))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 200000 less 20000 plus 30000 shipping
        assertThat(JsonPath.<String>read(buyerList, "$.content[0].payableTotal.amount"))
                .isEqualTo("210000");
        assertThat(JsonPath.<String>read(sellerList, "$.content[0].payableTotal.amount"))
                .isEqualTo("210000");
    }

    @Test
    @DisplayName("NFR 10: checkout adds a fixed number of statements per voucher applied")
    void statementsGrowOnlyPerVoucher() throws Exception {
        // what the vouchers add, with 1, 2 and 3 Shops each applying one: the same step each time
        int one = statementsOfCheckout(1, true) - statementsOfCheckout(1, false);
        int two = statementsOfCheckout(2, true) - statementsOfCheckout(2, false);
        int three = statementsOfCheckout(3, true) - statementsOfCheckout(3, false);

        assertThat(three - two).isEqualTo(two - one);
    }

    private String shopIdOf(Tokens buyer, Listed shop) throws Exception {
        List<String> ids = JsonPath.read(
                cartJson(mvc, buyer), "$.shops[?(@.items[0].variantId=='" + shop.variant() + "')].shopId");
        return ids.get(0);
    }

    private String itemIdOf(Tokens buyer, Listed shop) throws Exception {
        List<String> ids = JsonPath.read(
                cartJson(mvc, buyer), "$.shops[*].items[?(@.variantId=='" + shop.variant() + "')].itemId");
        return ids.get(0);
    }

    private int statementsOfCheckout(int shops, boolean withVouchers) throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        for (int i = 0; i < shops; i++) {
            Listed shop = CartSupport.listed(mvc, db, images);
            addOk(mvc, buyer, shop.variant(), 2);
            if (withVouchers) {
                UUID voucher = shopVoucher(shop.seller());
                mvc.perform(CartSupport.applyShop(buyer, shopIdOf(buyer, shop), voucher))
                        .andExpect(status().isOk());
            }
            clock.advance(Duration.ofSeconds(1));
        }
        UUID address = OrderSupport.address(mvc, buyer);
        return QueryCounter.count(() -> mvc.perform(checkout(buyer, address)).andExpect(status().isCreated()));
    }
}
