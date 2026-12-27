package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerCancel;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.idOf;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopCreate;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.wallet;
import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Cancellation gives the vouchers back (vouchers ticket 07, stories 37-39; NFR 8). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherReleaseIT {

    private static final Duration DAY = Duration.ofDays(1);
    private static final String SELLER_REASON = """
            {"reason":"OUT_OF_STOCK"}""";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    VoucherReleaseIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private UUID shopVoucher(Tokens seller) throws Exception {
        Instant now = clock.instant();
        return idOf(mvc, shopCreate(seller, shopBody(newCode(), now.minus(DAY), now.plus(DAY))));
    }

    private UUID platformVoucher(String code) throws Exception {
        Instant now = clock.instant();
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        return idOf(mvc, VoucherSupport.create(admin, body("GLOBAL", code, now.minus(DAY), now.plus(DAY))));
    }

    private int usedCount(UUID voucher) {
        return IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher.toString());
    }

    private int redemptions() {
        return IdentityDb.count(jdbc, "select count(*) from voucher_redemptions");
    }

    private UUID checkoutWithShopVoucher(Listed shop, UUID voucher, Shopper[] out) throws Exception {
        Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 2);
        RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);
        out[0] = shopper;
        return UUID.fromString(
                JsonPath.read(OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address()), "$.orders[0].id"));
    }

    @Test
    @DisplayName("Story 37: a Buyer's cancel frees the shop voucher, and the same Buyer redeems it again")
    void buyerCancelFreesShopVoucher() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller());
        Shopper[] shopper = new Shopper[1];
        UUID order = checkoutWithShopVoucher(shop, voucher, shopper);
        assertThat(usedCount(voucher)).isEqualTo(1);

        mvc.perform(buyerCancel(shopper[0].buyer(), order, null)).andExpect(status().isNoContent());
        mvc.perform(buyerCancel(shopper[0].buyer(), order, null)).andExpect(status().isNoContent());

        assertThat(usedCount(voucher)).isZero();
        assertThat(redemptions()).isZero();
        addOk(mvc, shopper[0].buyer(), shop.variant(), 2);
        RedemptionSupport.applyShopVoucher(mvc, shopper[0], voucher);
        OrderSupport.checkoutOk(mvc, shopper[0].buyer(), shopper[0].address());
        assertThat(usedCount(voucher)).isEqualTo(1);
    }

    @Test
    @DisplayName("Story 37: a Seller's cancel frees the shop voucher, and the same Buyer redeems it again")
    void sellerCancelFreesShopVoucher() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller());
        Shopper[] shopper = new Shopper[1];
        UUID order = checkoutWithShopVoucher(shop, voucher, shopper);

        mvc.perform(sellerCancel(shop.seller(), order, SELLER_REASON)).andExpect(status().isNoContent());

        assertThat(usedCount(voucher)).isZero();
        addOk(mvc, shopper[0].buyer(), shop.variant(), 2);
        RedemptionSupport.applyShopVoucher(mvc, shopper[0], voucher);
        OrderSupport.checkoutOk(mvc, shopper[0].buyer(), shopper[0].address());
        assertThat(usedCount(voucher)).isEqualTo(1);
    }

    /** One Checkout of two Shops with a Platform voucher; returns the two Order IDs. */
    private List<UUID> twoOrders(Listed a, Listed b, Tokens buyer, UUID voucher) throws Exception {
        addOk(mvc, buyer, a.variant(), 2);
        addOk(mvc, buyer, b.variant(), 2);
        Shopper shopper = new Shopper(buyer, OrderSupport.address(mvc, buyer));
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, voucher);
        String checkout = OrderSupport.checkoutOk(mvc, buyer, shopper.address());
        List<String> ids = JsonPath.read(checkout, "$.orders[*].id");
        return ids.stream().map(UUID::fromString).toList();
    }

    @Test
    @DisplayName("Story 38: the Platform voucher comes back when every Order of the Checkout is cancelled")
    void allOrdersCancelledFreesPlatformVoucher() throws Exception {
        Listed a = CartSupport.listed(mvc, db, images);
        Listed b = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        String code = newCode();
        UUID voucher = platformVoucher(code);
        List<UUID> orders = twoOrders(a, b, buyer, voucher);

        mvc.perform(buyerCancel(buyer, orders.get(0), null)).andExpect(status().isNoContent());
        assertThat(usedCount(voucher)).isEqualTo(1);
        mvc.perform(buyerCancel(buyer, orders.get(1), null)).andExpect(status().isNoContent());

        assertThat(usedCount(voucher)).isZero();
        assertThat(redemptions()).isZero();
        List<String> codes = JsonPath.read(
                mvc.perform(wallet(buyer)).andReturn().getResponse().getContentAsString(), "$[*].code");
        assertThat(codes).contains(code);
    }

    @Test
    @DisplayName("Story 39: a partly cancelled Checkout keeps the Platform voucher used; the share is not handed back")
    void partialCancelKeepsPlatformVoucherUsed() throws Exception {
        Listed a = CartSupport.listed(mvc, db, images);
        Listed b = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID voucher = platformVoucher(newCode());
        List<UUID> orders = twoOrders(a, b, buyer, voucher);

        mvc.perform(buyerCancel(buyer, orders.get(0), null)).andExpect(status().isNoContent());

        assertThat(usedCount(voucher)).isEqualTo(1);
        assertThat(redemptions()).isEqualTo(1);
        // the voided amount is the Order's payable total, still net of its Platform share
        String detail = mvc.perform(OrderSupport.orderDetail(buyer, orders.get(0)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String payable = JsonPath.read(detail, "$.payableTotal.amount");
        assertThat(jdbc.queryForObject(
                        "select amount from payment_lines where order_id = ?::uuid and status = 'VOIDED'",
                        java.math.BigDecimal.class,
                        orders.get(0).toString()))
                .isEqualByComparingTo(payable);
    }

    @Test
    @DisplayName("NFR 8: the release commits with the cancellation, and a refused cancel releases nothing")
    void releaseCommitsWithCancellation() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller());
        Shopper[] shopper = new Shopper[1];
        UUID order = checkoutWithShopVoucher(shop, voucher, shopper);
        mvc.perform(OrderSupport.sellerConfirm(shop.seller(), order)).andExpect(status().isNoContent());

        mvc.perform(buyerCancel(shopper[0].buyer(), order, null)).andExpect(status().isConflict());
        assertThat(usedCount(voucher)).isEqualTo(1);
        assertThat(redemptions()).isEqualTo(1);

        mvc.perform(sellerCancel(shop.seller(), order, SELLER_REASON)).andExpect(status().isNoContent());
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from orders where id = ?::uuid and status = 'CANCELLED'",
                        order.toString()))
                .isEqualTo(1);
        assertThat(usedCount(voucher)).isZero();
        assertThat(redemptions()).isZero();
    }
}
