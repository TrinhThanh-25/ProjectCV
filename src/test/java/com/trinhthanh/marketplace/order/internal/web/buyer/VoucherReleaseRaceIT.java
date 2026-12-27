package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.checkout;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.idOf;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopCreate;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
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

/** Release against concurrent cancels and checkouts (vouchers ticket 07, NFR 7; contended write path). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherReleaseRaceIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    VoucherReleaseRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private UUID shopVoucher(Tokens seller, int limit) throws Exception {
        Instant now = clock.instant();
        return idOf(
                mvc,
                shopCreate(
                        seller,
                        shopBody(newCode(), now.minus(DAY), now.plus(DAY))
                                .replace("\"usageLimit\":100", "\"usageLimit\":" + limit)));
    }

    private UUID platformVoucher(int limit) throws Exception {
        Instant now = clock.instant();
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        return idOf(
                mvc,
                VoucherSupport.create(
                        admin,
                        body("GLOBAL", newCode(), now.minus(DAY), now.plus(DAY))
                                .replace("\"usageLimit\":100", "\"usageLimit\":" + limit)));
    }

    private int usedCount(UUID voucher) {
        return IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher.toString());
    }

    private List<UUID> checkoutOf(Tokens buyer, UUID address) throws Exception {
        List<String> ids = JsonPath.read(OrderSupport.checkoutOk(mvc, buyer, address), "$.orders[*].id");
        return ids.stream().map(UUID::fromString).toList();
    }

    @Test
    @DisplayName("Two cancels of a Checkout's last two Orders release the Platform voucher exactly once")
    void twoCancelsReleaseOnce() throws Exception {
        Listed a = CartSupport.listed(mvc, db, images);
        Listed b = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID voucher = platformVoucher(100);
        // another Buyer's use must survive: a double release would take it below 1
        Listed other = CartSupport.listed(mvc, db, images);
        RedemptionSupport.usePlatformVoucher(mvc, db, other, voucher);
        addOk(mvc, buyer, a.variant(), 2);
        addOk(mvc, buyer, b.variant(), 2);
        Shopper shopper = new Shopper(buyer, OrderSupport.address(mvc, buyer));
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, voucher);
        List<UUID> orders = checkoutOf(buyer, shopper.address());
        assertThat(usedCount(voucher)).isEqualTo(2);

        RaceSupport.raceAll(List.of(
                () -> mvc.perform(buyerCancel(buyer, orders.get(0), null))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(buyerCancel(buyer, orders.get(1), null))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(usedCount(voucher)).isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from voucher_redemptions where voucher_id = ?::uuid",
                        voucher.toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A release racing another Buyer's Redemption of the last use keeps used_count within 0 and the limit")
    void releaseAgainstLastUseRedemption() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        UUID voucher = shopVoucher(shop.seller(), 1);
        Shopper first = RedemptionSupport.shopper(mvc, db, shop, 1);
        Shopper second = RedemptionSupport.shopper(mvc, db, shop, 1);
        RedemptionSupport.applyShopVoucher(mvc, first, voucher);
        RedemptionSupport.applyShopVoucher(mvc, second, voucher);
        UUID order = checkoutOf(first.buyer(), first.address()).get(0);

        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(buyerCancel(first.buyer(), order, null))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(checkout(second.buyer(), second.address()))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(statuses.get(0)).isEqualTo(204);
        int used = usedCount(voucher);
        assertThat(used).isBetween(0, 1);
        // the second Buyer got the use exactly when their checkout succeeded
        assertThat(used).isEqualTo(statuses.get(1) == 201 ? 1 : 0);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from voucher_redemptions where voucher_id = ?::uuid",
                        voucher.toString()))
                .isEqualTo(used);
    }

    @Test
    @DisplayName("A cancel racing another Buyer's checkout of the same vouchers and Variant: both finish, no deadlock")
    void cancelAgainstCheckoutOfSameVouchersDoesNotDeadlock() throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, shop, 0, 10);
        UUID shopVoucher = shopVoucher(shop.seller(), 10);
        UUID platformVoucher = platformVoucher(10);
        Shopper first = RedemptionSupport.shopper(mvc, db, shop, 2);
        RedemptionSupport.applyShopVoucher(mvc, first, shopVoucher);
        RedemptionSupport.applyPlatformVoucher(mvc, first, platformVoucher);
        UUID order = checkoutOf(first.buyer(), first.address()).get(0);
        Shopper second = RedemptionSupport.shopper(mvc, db, shop, 2);
        RedemptionSupport.applyShopVoucher(mvc, second, shopVoucher);
        RedemptionSupport.applyPlatformVoucher(mvc, second, platformVoucher);

        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(buyerCancel(first.buyer(), order, null))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(checkout(second.buyer(), second.address()))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(statuses).containsExactly(204, 201);
        assertThat(usedCount(shopVoucher)).isEqualTo(1);
        assertThat(usedCount(platformVoucher)).isEqualTo(1);
    }
}
